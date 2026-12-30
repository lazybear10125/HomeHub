package com.buildingcare.service;

import com.buildingcare.dto.building.BuildingDtos;
import com.buildingcare.dto.residency.ResidencyDtos;
import com.buildingcare.entity.*;
import com.buildingcare.entity.enums.*;
import com.buildingcare.event.ChatMembershipSyncEvent;
import com.buildingcare.exception.BusinessException;
import com.buildingcare.exception.ResourceNotFoundException;
import com.buildingcare.repository.*;
import com.buildingcare.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ResidencyLifecycleService {

    private final ApartmentResidentRepository apartmentResidentRepository;
    private final ApartmentOwnerRepository apartmentOwnerRepository;
    private final ApartmentRepository apartmentRepository;
    private final VehicleRepository vehicleRepository;
    private final UserRepository userRepository;
    private final ResidencyRelationshipLogRepository logRepository;
    private final NotificationService notificationService;
    private final ActivityLogService activityLogService;
    private final ApplicationEventPublisher eventPublisher;
    private final ResidencyMapper residencyMapper;

    @Scheduled(cron = "0 5 0 * * *", zone = "Asia/Ho_Chi_Minh")
    @Transactional
    public int expireOverdueTenancies() {
        LocalDate today = LocalDate.now();
        List<ApartmentResident> overdue = apartmentResidentRepository.findExpiredActiveTenancies(
                RelationshipType.TENANT, today);
        if (overdue.isEmpty()) {
            return 0;
        }
        for (ApartmentResident link : overdue) {
            link.setActive(false);
            link.setStatus(ResidencyStatus.EXPIRED);
            link.setNote(appendNote(link.getNote(), "Hợp đồng thuê hết hạn ngày " + link.getEndDate()));
            apartmentResidentRepository.save(link);

            refreshApartmentOccupancy(link.getApartment());
            deactivateResidentVehiclesIfNoActiveRelation(link.getApartment(), link.getResident(),
                    "Tự động ngừng xe do hợp đồng thuê hết hạn ngày " + link.getEndDate());
            recordLog(link.getApartment(), link.getResident(), link.getSourceRequestId(), "RESIDENCY",
                    "TENANCY_EXPIRED", null,
                    "Hợp đồng thuê căn hộ " + link.getApartment().getApartmentCode() + " hết hạn");

            notificationService.notifyUser(
                    link.getResident().getUser(),
                    "Hợp đồng thuê căn hộ " + link.getApartment().getApartmentCode() + " đã hết hạn",
                    "Quan hệ thuê căn hộ " + link.getApartment().getApartmentCode()
                            + " đã chuyển sang trạng thái hết hạn. Vui lòng liên hệ Ban quản lý nếu gia hạn.",
                    NotificationType.RESIDENCY,
                    "APARTMENT_RESIDENT",
                    link.getId());
            if (link.getResident().getUser() != null) {
                eventPublisher.publishEvent(new ChatMembershipSyncEvent(link.getResident().getUser().getId()));
            }
        }
        return overdue.size();
    }

    @Transactional
    public BuildingDtos.ResidencyItemDto renewTenancy(Long residencyId, ResidencyDtos.RenewTenancyRequest dto) {
        ApartmentResident current = apartmentResidentRepository.findById(residencyId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bản ghi thuê căn hộ"));
        if (current.getRelationshipType() != RelationshipType.TENANT) {
            throw new BusinessException("Chỉ áp dụng gia hạn cho quan hệ thuê căn hộ");
        }
        if (dto.getNewEndDate().isBefore(dto.getNewStartDate())) {
            throw new BusinessException("Ngày kết thúc gia hạn phải sau ngày bắt đầu");
        }

        Long actorId = SecurityUtils.getCurrentUserId();
        User manager = userRepository.findById(actorId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng ID " + actorId));
        LocalDateTime now = LocalDateTime.now();

        if (current.isActive()) {
            current.setActive(false);
            current.setStatus(ResidencyStatus.ENDED);
            if (current.getEndDate() == null || current.getEndDate().isAfter(dto.getNewStartDate())) {
                current.setEndDate(dto.getNewStartDate());
            }
            current.setNote(appendNote(current.getNote(), "Gia hạn sang kỳ mới"));
            apartmentResidentRepository.save(current);
        }

        ApartmentResident renewed = ApartmentResident.builder()
                .apartment(current.getApartment())
                .resident(current.getResident())
                .relationshipType(RelationshipType.TENANT)
                .startDate(dto.getNewStartDate())
                .endDate(dto.getNewEndDate())
                .primaryResident(current.isPrimaryResident())
                .active(true)
                .status(ResidencyStatus.ACTIVE)
                .landlordName(current.getLandlordName())
                .landlordPhone(current.getLandlordPhone())
                .sourceRequestId(current.getSourceRequestId())
                .approvedBy(manager)
                .approvedAt(now)
                .note(trimOrNull(dto.getNote()) != null ? dto.getNote().trim() : "Gia hạn hợp đồng thuê")
                .build();
        renewed = apartmentResidentRepository.save(renewed);

        if (current.getApartment().getStatus() == ApartmentStatus.EMPTY) {
            current.getApartment().setStatus(ApartmentStatus.OCCUPIED);
            apartmentRepository.save(current.getApartment());
        }

        recordLog(current.getApartment(), current.getResident(), current.getSourceRequestId(), "RESIDENCY",
                "TENANCY_EXTENDED", manager,
                "Gia hạn hợp đồng thuê đến ngày " + dto.getNewEndDate());

        notificationService.notifyUser(
                current.getResident().getUser(),
                "Gia hạn thuê căn hộ " + current.getApartment().getApartmentCode(),
                "Hợp đồng thuê căn hộ " + current.getApartment().getApartmentCode()
                        + " đã được gia hạn đến ngày " + dto.getNewEndDate() + ".",
                NotificationType.RESIDENCY,
                "APARTMENT_RESIDENT",
                renewed.getId());

        if (current.getResident().getUser() != null) {
            eventPublisher.publishEvent(new ChatMembershipSyncEvent(current.getResident().getUser().getId()));
        }

        return residencyMapper.toResidencyDto(renewed);
    }

    @Transactional
    public ResidencyDtos.ApartmentOwnerDto endOwnership(Long ownerId, ResidencyDtos.EndOwnershipRequest dto) {
        ApartmentOwner owner = apartmentOwnerRepository.findById(ownerId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bản ghi chủ sở hữu"));
        if (!owner.isActive()) {
            throw new BusinessException("Quan hệ sở hữu này đã kết thúc trước đó");
        }
        if (dto.getEndDate().isBefore(owner.getStartDate())) {
            throw new BusinessException("Ngày kết thúc không thể trước ngày bắt đầu sở hữu");
        }
        Long actorId = SecurityUtils.getCurrentUserId();
        User manager = userRepository.findById(actorId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng ID " + actorId));
        owner.setActive(false);
        owner.setVerificationStatus("ENDED");
        owner.setEndDate(dto.getEndDate());
        if (dto.getNote() != null && !dto.getNote().isBlank()) {
            owner.setNote(dto.getNote().trim());
        }
        owner = apartmentOwnerRepository.save(owner);
        deactivateResidentVehiclesIfNoActiveRelation(owner.getApartment(), owner.getResident(),
                "Tự động ngừng xe do kết thúc quyền sở hữu căn hộ " + owner.getApartment().getApartmentCode());

        recordLog(owner.getApartment(), owner.getResident(), owner.getSourceRequestId(), "OWNERSHIP",
                "OWNERSHIP_ENDED", manager,
                "Kết thúc quyền sở hữu căn hộ " + owner.getApartment().getApartmentCode());

        if (owner.getResident().getUser() != null) {
            eventPublisher.publishEvent(new ChatMembershipSyncEvent(owner.getResident().getUser().getId()));
        }

        return residencyMapper.toOwnerDto(owner);
    }

    public void refreshApartmentOccupancy(Apartment apartment) {
        if (apartment.getStatus() == ApartmentStatus.MAINTENANCE) {
            return;
        }
        boolean hasResidents = apartmentResidentRepository.existsByApartmentIdAndActiveTrue(apartment.getId());
        apartment.setStatus(hasResidents ? ApartmentStatus.OCCUPIED : ApartmentStatus.EMPTY);
        apartmentRepository.save(apartment);
    }

    private void deactivateResidentVehiclesIfNoActiveRelation(Apartment apartment, Resident resident, String reason) {
        boolean stillResident = apartmentResidentRepository.existsByApartmentIdAndResidentIdAndActiveTrue(
                apartment.getId(), resident.getId());
        boolean stillOwner = apartmentOwnerRepository.existsByApartmentIdAndResidentIdAndActiveTrue(
                apartment.getId(), resident.getId());
        if (stillResident || stillOwner) {
            return;
        }
        List<Vehicle> activeVehicles = vehicleRepository.findByApartmentIdAndResidentIdAndStatus(
                apartment.getId(), resident.getId(), VehicleStatus.ACTIVE);
        if (activeVehicles.isEmpty()) {
            return;
        }
        LocalDate today = LocalDate.now();
        for (Vehicle vehicle : activeVehicles) {
            vehicle.setStatus(VehicleStatus.INACTIVE);
            vehicle.setDeactivatedAt(today);
            vehicle.setNote(reason);
            vehicleRepository.save(vehicle);
            activityLogService.log(null, "SYSTEM", "AUTO_DEACTIVATE_VEHICLE",
                    "VEHICLE", vehicle.getId(),
                    "Ngừng xe " + vehicle.getLicensePlate() + ": " + reason);
        }
    }

    private void recordLog(Apartment apartment, Resident resident, Long requestId,
                           String category, String action, User actor, String details) {
        logRepository.save(ResidencyRelationshipLog.builder()
                .apartment(apartment)
                .resident(resident)
                .requestId(requestId)
                .relationCategory(category)
                .action(action)
                .actorUser(actor)
                .details(details)
                .build());
    }

    private String trimOrNull(String val) {
        return (val == null || val.isBlank()) ? null : val.trim();
    }

    private String appendNote(String existing, String addition) {
        if (addition == null || addition.isBlank()) return existing;
        if (existing == null || existing.isBlank()) return addition;
        return existing + " | " + addition;
    }
}
