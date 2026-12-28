package com.buildingcare.service;

import com.buildingcare.common.PageResponse;
import com.buildingcare.dto.building.BuildingDtos;
import com.buildingcare.entity.Apartment;
import com.buildingcare.entity.ApartmentResident;
import com.buildingcare.entity.Resident;
import com.buildingcare.entity.Vehicle;
import com.buildingcare.entity.enums.RoleCode;
import com.buildingcare.entity.enums.VehicleStatus;
import com.buildingcare.entity.enums.VehicleType;
import com.buildingcare.exception.BusinessException;
import com.buildingcare.exception.ConflictException;
import com.buildingcare.exception.ForbiddenException;
import com.buildingcare.exception.ResourceNotFoundException;
import com.buildingcare.repository.ApartmentRepository;
import com.buildingcare.repository.ApartmentResidentRepository;
import com.buildingcare.repository.ResidentRepository;
import com.buildingcare.repository.VehicleRepository;
import com.buildingcare.security.SecurityUtils;
import com.buildingcare.service.integrations.SyncChangeEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
public class VehicleService {

    private final VehicleRepository vehicleRepository;
    private final ApartmentRepository apartmentRepository;
    private final ResidentRepository residentRepository;
    private final ApartmentResidentRepository apartmentResidentRepository;
    private final BuildingService buildingService;
    private final ActivityLogService activityLogService;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional(readOnly = true)
    public PageResponse<BuildingDtos.VehicleResponse> searchVehicles(String keyword,
                                                                   Long apartmentId,
                                                                   VehicleType vehicleType,
                                                                   VehicleStatus status,
                                                                   Pageable pageable) {
        String kw = (keyword == null || keyword.isBlank()) ? null : keyword.trim();
        Page<Vehicle> page = vehicleRepository.searchVehicles(kw, apartmentId, vehicleType, status, pageable);
        return PageResponse.from(page, this::toDto);
    }

    @Transactional(readOnly = true)
    public List<BuildingDtos.VehicleResponse> getMyVehicles() {
        List<Long> aptIds = buildingService.getResidentActiveApartmentIds(SecurityUtils.getCurrentUserId());
        if (aptIds.isEmpty()) {
            return List.of();
        }
        return vehicleRepository.findByApartmentIds(aptIds).stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional
    public BuildingDtos.VehicleResponse registerVehicle(BuildingDtos.VehicleRequest req) {
        boolean isResidentOnly = SecurityUtils.hasRole(RoleCode.RESIDENT)
                && !SecurityUtils.hasAnyRole(RoleCode.ADMIN, RoleCode.MANAGER);

        Apartment apartment = apartmentRepository.findByIdAndDeletedAtIsNull(req.getApartmentId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy căn hộ"));

        Resident owner;
        if (isResidentOnly) {
            buildingService.requireResidentApartmentAccess(SecurityUtils.getCurrentUserId(), apartment.getId());
            owner = buildingService.getResidentByUserIdOrThrow(SecurityUtils.getCurrentUserId());
        } else {
            if (req.getResidentId() != null) {
                owner = residentRepository.findByIdAndDeletedAtIsNull(req.getResidentId())
                        .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy cư dân"));
            } else {
                List<ApartmentResident> activeLinks = apartmentResidentRepository.findByApartmentIdAndActiveTrue(apartment.getId());
                if (activeLinks.isEmpty()) {
                    throw new BusinessException("Căn hộ chưa có cư dân để gắn phương tiện");
                }
                owner = activeLinks.stream()
                        .filter(ApartmentResident::isPrimaryResident)
                        .findFirst()
                        .orElse(activeLinks.get(0))
                        .getResident();
            }
        }

        String plate = normalizeAndValidatePlate(req.getLicensePlate(), req.getVehicleType());
        if (vehicleRepository.existsActiveByCanonicalPlate(canonicalPlate(plate))) {
            throw new ConflictException("Biển số xe " + plate + " đang được đăng ký hoạt động trên hệ thống");
        }

        Vehicle vehicle = Vehicle.builder()
                .apartment(apartment)
                .resident(owner)
                .vehicleType(req.getVehicleType())
                .licensePlate(plate)
                .brand(req.getBrand())
                .model(req.getModel())
                .color(req.getColor())
                .status(VehicleStatus.ACTIVE)
                .registeredAt(req.getRegisteredAt() != null ? req.getRegisteredAt() : LocalDate.now())
                .note(req.getNote())
                .build();
        vehicle = vehicleRepository.save(vehicle);

        activityLogService.log(SecurityUtils.getCurrentUserId(), SecurityUtils.getCurrentUser().getUsername(),
                "REGISTER_VEHICLE", "VEHICLE", vehicle.getId(), "Đăng ký phương tiện " + plate);
        eventPublisher.publishEvent(new SyncChangeEvent("VEHICLES", vehicle.getId(), "UPSERT"));
        return toDto(vehicle);
    }

    @Transactional
    public BuildingDtos.VehicleResponse updateVehicle(Long id, BuildingDtos.VehicleRequest req) {
        Vehicle vehicle = vehicleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy phương tiện"));

        boolean isResidentOnly = SecurityUtils.hasRole(RoleCode.RESIDENT)
                && !SecurityUtils.hasAnyRole(RoleCode.ADMIN, RoleCode.MANAGER);
        if (isResidentOnly) {
            buildingService.requireResidentApartmentAccess(SecurityUtils.getCurrentUserId(), vehicle.getApartment().getId());
        }

        String plate = normalizeAndValidatePlate(req.getLicensePlate(), req.getVehicleType());
        if (vehicle.getStatus() == VehicleStatus.ACTIVE
                && vehicleRepository.existsActiveByCanonicalPlateAndIdNot(canonicalPlate(plate), id)) {
            throw new ConflictException("Biển số xe " + plate + " đã tồn tại ở phương tiện đang hoạt động");
        }

        vehicle.setVehicleType(req.getVehicleType());
        vehicle.setLicensePlate(plate);
        vehicle.setBrand(req.getBrand());
        vehicle.setModel(req.getModel());
        vehicle.setColor(req.getColor());
        vehicle.setNote(req.getNote());
        Vehicle saved = vehicleRepository.save(vehicle);
        eventPublisher.publishEvent(new SyncChangeEvent("VEHICLES", saved.getId(), "UPSERT"));
        return toDto(saved);
    }

    @Transactional
    public BuildingDtos.VehicleResponse deactivateVehicle(Long id) {
        Vehicle vehicle = vehicleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy phương tiện"));

        boolean isResidentOnly = SecurityUtils.hasRole(RoleCode.RESIDENT)
                && !SecurityUtils.hasAnyRole(RoleCode.ADMIN, RoleCode.MANAGER);
        if (isResidentOnly) {
            buildingService.requireResidentApartmentAccess(SecurityUtils.getCurrentUserId(), vehicle.getApartment().getId());
        }

        if (vehicle.getStatus() == VehicleStatus.INACTIVE) {
            throw new BusinessException("Phương tiện đã ngừng đăng ký trước đó");
        }

        vehicle.setStatus(VehicleStatus.INACTIVE);
        vehicle.setDeactivatedAt(LocalDate.now());
        vehicle = vehicleRepository.save(vehicle);

        activityLogService.log(SecurityUtils.getCurrentUserId(), SecurityUtils.getCurrentUser().getUsername(),
                "DEACTIVATE_VEHICLE", "VEHICLE", vehicle.getId(), "Ngừng đăng ký phương tiện " + vehicle.getLicensePlate());
        eventPublisher.publishEvent(new SyncChangeEvent("VEHICLES", vehicle.getId(), "UPSERT"));
        return toDto(vehicle);
    }

    private String normalizeAndValidatePlate(String plate, VehicleType vehicleType) {
        String normalized = plate.trim().toUpperCase().replaceAll("\\s+", "");
        if (vehicleType == VehicleType.OTHER) {
            if (!normalized.matches("^[A-Z0-9.-]{3,20}$")) {
                throw new BusinessException("Biển số / mã định danh phương tiện phải từ 3-20 ký tự chữ, số, dấu '-' hoặc '.'");
            }
            return normalized;
        }
        if (!normalized.matches("^[0-9]{2}[A-Z][A-Z0-9]{0,2}-?[0-9]{3,5}(\\.[0-9]{2})?$")) {
            throw new BusinessException("Biển số xe không đúng định dạng Việt Nam (VD: 29A-12345, 30G-123.45, 29B1-56789)");
        }
        return normalized;
    }

    private static String canonicalPlate(String plate) {
        return plate == null ? "" : plate.trim().toUpperCase(java.util.Locale.ROOT).replaceAll("[\\s.-]+", "");
    }

    private BuildingDtos.VehicleResponse toDto(Vehicle v) {
        return BuildingDtos.VehicleResponse.builder()
                .id(v.getId())
                .apartmentId(v.getApartment().getId())
                .apartmentCode(v.getApartment().getApartmentCode())
                .residentId(v.getResident().getId())
                .residentName(v.getResident().getFullName())
                .vehicleType(v.getVehicleType())
                .licensePlate(v.getLicensePlate())
                .brand(v.getBrand())
                .model(v.getModel())
                .color(v.getColor())
                .status(v.getStatus())
                .registeredAt(v.getRegisteredAt())
                .deactivatedAt(v.getDeactivatedAt())
                .note(v.getNote())
                .build();
    }
}
