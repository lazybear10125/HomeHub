package com.buildingcare.service;

import com.buildingcare.dto.residency.ResidencyDtos;
import com.buildingcare.entity.*;
import com.buildingcare.entity.enums.FloorZoneType;
import com.buildingcare.exception.BusinessException;
import com.buildingcare.exception.ResourceNotFoundException;
import com.buildingcare.repository.*;
import com.buildingcare.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/**
 * Read-only lookup and overview queries for residential apartments and current resident memberships.
 */
@Service
@RequiredArgsConstructor
public class ResidencyLookupService {

    private final ApartmentRepository apartmentRepository;
    private final BuildingRepository buildingRepository;
    private final ResidentRepository residentRepository;
    private final ApartmentOwnerRepository apartmentOwnerRepository;
    private final ApartmentResidentRepository apartmentResidentRepository;
    private final ResidencyMapper residencyMapper;

    @Transactional(readOnly = true)
    public List<ResidencyDtos.ApartmentDirectoryItemDto> getApartmentDirectory() {
        return apartmentRepository.findAll().stream()
                .filter(a -> a.getDeletedAt() == null)
                .filter(this::isResidentialApartment)
                .sorted(Comparator.comparing(Apartment::getApartmentCode))
                .map(a -> {
                    Building b = a.getBuilding() != null ? a.getBuilding() : a.getFloor().getBuilding();
                    return ResidencyDtos.ApartmentDirectoryItemDto.builder()
                            .id(a.getId())
                            .apartmentCode(a.getApartmentCode())
                            .buildingId(b != null ? b.getId() : null)
                            .buildingCode(b != null ? b.getCode() : null)
                            .buildingName(b != null ? b.getName() : null)
                            .floorNumber(a.getFloorNumber())
                            .floorName(a.getFloor().getName())
                            .apartmentNumber(a.getApartmentNumber())
                            .status(a.getStatus())
                            .build();
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public ResidencyDtos.ApartmentLookupDto lookupApartmentByCode(String rawCode, Integer floorNumber) {
        if (rawCode == null || rawCode.isBlank()) {
            throw new BusinessException("Vui lòng nhập mã căn hộ");
        }
        String code = rawCode.trim().toUpperCase();
        Apartment apartment = apartmentRepository.findByApartmentCodeAndDeletedAtIsNull(code)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Không tìm thấy căn hộ với mã \"" + code + "\". Vui lòng kiểm tra lại mã do Ban quản lý cung cấp"));
        if (floorNumber != null && !apartment.getFloorNumber().equals(floorNumber)) {
            throw new BusinessException("Mã căn hộ " + apartment.getApartmentCode()
                    + " không thuộc tầng " + floorNumber + ". Vui lòng kiểm tra lại");
        }
        requireResidentialApartment(apartment);
        return toLookupDto(apartment);
    }

    @Transactional(readOnly = true)
    public ResidencyDtos.ApartmentLookupDto lookupApartmentByLocation(Long buildingId,
                                                                      Integer floorNumber,
                                                                      String apartmentNumber) {
        if (buildingId == null || floorNumber == null || apartmentNumber == null || apartmentNumber.isBlank()) {
            throw new BusinessException("Vui lòng chọn đầy đủ Tòa nhà, Số tầng và Số căn hộ");
        }
        if (!buildingRepository.existsById(buildingId)) {
            throw new ResourceNotFoundException("Không tìm thấy tòa nhà đã chọn");
        }
        String normalizedNumber = BuildingService.normalizeApartmentNumber(apartmentNumber);
        Apartment apartment = apartmentRepository
                .findByBuildingIdAndFloorNumberAndApartmentNumberAndDeletedAtIsNull(
                        buildingId, floorNumber, normalizedNumber)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Không tìm thấy căn hộ số " + normalizedNumber + " tại tầng " + floorNumber + " của tòa nhà đã chọn"));
        requireResidentialApartment(apartment);
        return toLookupDto(apartment);
    }

    @Transactional(readOnly = true)
    public List<ResidencyDtos.MyApartmentOverviewDto> getMyApartmentOverviews() {
        Resident resident = residentRepository.findByUserIdAndDeletedAtIsNull(SecurityUtils.getCurrentUserId()).orElse(null);
        if (resident == null) {
            return List.of();
        }

        List<ApartmentOwner> myOwnerships = apartmentOwnerRepository.findHistoryByResidentId(resident.getId());
        List<ApartmentResident> myResidencies = apartmentResidentRepository.findHistoryByResidentId(resident.getId());

        Map<Long, Apartment> accessibleApartments = new LinkedHashMap<>();
        for (ApartmentOwner ao : myOwnerships) {
            if (ao.isActive()) {
                accessibleApartments.putIfAbsent(ao.getApartment().getId(), ao.getApartment());
            }
        }
        for (ApartmentResident ar : myResidencies) {
            if (ar.isActive()) {
                accessibleApartments.putIfAbsent(ar.getApartment().getId(), ar.getApartment());
            }
        }

        List<ResidencyDtos.MyApartmentOverviewDto> result = new ArrayList<>();
        for (Apartment apt : accessibleApartments.values()) {
            List<ApartmentOwner> aptOwners = apartmentOwnerRepository.findHistoryByApartmentId(apt.getId()).stream()
                    .filter(ApartmentOwner::isActive)
                    .toList();
            List<ApartmentResident> aptResidents = apartmentResidentRepository.findHistoryByApartmentId(apt.getId()).stream()
                    .filter(ApartmentResident::isActive)
                    .toList();

            List<ApartmentOwner> myAptOwners = myOwnerships.stream()
                    .filter(ao -> ao.getApartment().getId().equals(apt.getId()))
                    .toList();
            List<ApartmentResident> myAptResidencies = myResidencies.stream()
                    .filter(ar -> ar.getApartment().getId().equals(apt.getId()))
                    .toList();

            boolean isActiveOwner = myAptOwners.stream().anyMatch(ApartmentOwner::isActive);
            boolean isActiveResident = myAptResidencies.stream().anyMatch(ApartmentResident::isActive);
            boolean isPrimaryResident = myAptResidencies.stream()
                    .anyMatch(ar -> ar.isActive() && ar.isPrimaryResident());

            Building b = apt.getBuilding() != null ? apt.getBuilding() : apt.getFloor().getBuilding();
            result.add(ResidencyDtos.MyApartmentOverviewDto.builder()
                    .apartmentId(apt.getId())
                    .apartmentCode(apt.getApartmentCode())
                    .buildingName(b != null ? b.getName() : null)
                    .floorId(apt.getFloor().getId())
                    .floorNumber(apt.getFloorNumber())
                    .floorName(apt.getFloor().getName())
                    .apartmentNumber(apt.getApartmentNumber())
                    .area(apt.getArea())
                    .roomCount(apt.getRoomCount())
                    .apartmentStatus(apt.getStatus())
                    .isOwner(isActiveOwner)
                    .isResident(isActiveResident)
                    .canInviteMembers(isActiveOwner || isPrimaryResident)
                    .myOwnerships(myAptOwners.stream().map(residencyMapper::toOwnerDto).toList())
                    .myResidencies(myAptResidencies.stream().map(residencyMapper::toResidencyDto).toList())
                    .apartmentOwners(aptOwners.stream().map(residencyMapper::toOwnerDto).toList())
                    .activeResidents(aptResidents.stream().map(residencyMapper::toResidencyDto).toList())
                    .build());
        }
        return result;
    }

    public boolean isResidentialApartment(Apartment apartment) {
        if (apartment == null || apartment.getFloorNumber() == null) {
            return false;
        }
        FloorZoneType zone = apartment.getFloor() != null && apartment.getFloor().getZoneType() != null
                ? apartment.getFloor().getZoneType()
                : FloorZoneType.defaultZoneForFloor(apartment.getFloorNumber());
        return zone.allowsResidentialApartments()
                && apartment.getFloorNumber() >= FloorZoneType.MIN_RESIDENTIAL_FLOOR;
    }

    public void requireResidentialApartment(Apartment apartment) {
        if (!isResidentialApartment(apartment)) {
            throw new BusinessException("Tầng " + apartment.getFloorNumber()
                    + " thuộc khu thương mại và giải trí (tầng 1–4), không áp dụng cho đăng ký căn hộ cư dân");
        }
    }

    private ResidencyDtos.ApartmentLookupDto toLookupDto(Apartment apartment) {
        Building b = apartment.getBuilding() != null ? apartment.getBuilding() : apartment.getFloor().getBuilding();
        return ResidencyDtos.ApartmentLookupDto.builder()
                .id(apartment.getId())
                .apartmentCode(apartment.getApartmentCode())
                .buildingId(b != null ? b.getId() : null)
                .buildingCode(b != null ? b.getCode() : null)
                .buildingName(b != null ? b.getName() : null)
                .floorNumber(apartment.getFloorNumber())
                .floorName(apartment.getFloor().getName())
                .apartmentNumber(apartment.getApartmentNumber())
                .area(apartment.getArea())
                .roomCount(apartment.getRoomCount())
                .status(apartment.getStatus())
                .build();
    }
}
