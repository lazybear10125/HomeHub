package com.buildingcare.service;

import com.buildingcare.dto.building.BuildingDtos;
import com.buildingcare.dto.residency.ResidencyDtos;
import com.buildingcare.entity.*;
import com.buildingcare.entity.enums.ResidencyRequestStatus;
import com.buildingcare.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class BuildingMapper {

    private final ApartmentResidentRepository apartmentResidentRepository;
    private final ApartmentOwnerRepository apartmentOwnerRepository;
    private final ResidencyRequestRepository residencyRequestRepository;
    private final ResidencyRelationshipLogRepository residencyRelationshipLogRepository;
    private final VehicleRepository vehicleRepository;
    private final InvoiceRepository invoiceRepository;
    private final ComplaintRepository complaintRepository;

    public boolean hasApartmentUsageHistory(Long apartmentId) {
        return apartmentOwnerRepository.existsByApartmentId(apartmentId)
                || apartmentResidentRepository.existsByApartmentId(apartmentId)
                || residencyRequestRepository.existsByApartmentId(apartmentId)
                || vehicleRepository.existsByApartmentId(apartmentId)
                || invoiceRepository.existsByApartmentId(apartmentId)
                || complaintRepository.existsByApartmentId(apartmentId);
    }

    public BuildingDtos.ApartmentResponse toApartmentDto(Apartment a, boolean includeDetails) {
        List<ApartmentResident> activeLinks = apartmentResidentRepository.findHistoryByApartmentId(a.getId());
        List<BuildingDtos.ResidencyItemDto> activeOnly = activeLinks.stream()
                .filter(ApartmentResident::isActive)
                .map(this::toResidencyDto)
                .toList();
        List<ApartmentOwner> ownerLinks = apartmentOwnerRepository.findHistoryByApartmentId(a.getId());
        List<ResidencyDtos.ApartmentOwnerDto> activeOwners = ownerLinks.stream()
                .filter(ApartmentOwner::isActive)
                .map(this::toOwnerDto)
                .toList();
        Building b = a.getBuilding() != null ? a.getBuilding() : a.getFloor().getBuilding();
        List<ResidencyDtos.ResidencyRequestResponse> pendingRequests = includeDetails
                ? residencyRequestRepository.findByApartmentIdAndStatusInWithDetails(
                                a.getId(),
                                List.of(ResidencyRequestStatus.PENDING, ResidencyRequestStatus.NEED_MORE_INFO))
                        .stream()
                        .map(rr -> ResidencyDtos.ResidencyRequestResponse.builder()
                                .id(rr.getId())
                                .residentId(rr.getResident().getId())
                                .residentName(rr.getResident().getFullName())
                                .residentPhone(rr.getResident().getPhone())
                                .apartmentId(a.getId())
                                .apartmentCode(a.getApartmentCode())
                                .buildingName(b != null ? b.getName() : null)
                                .floorNumber(a.getFloorNumber())
                                .floorName(a.getFloor().getName())
                                .requestType(rr.getRequestType())
                                .relationshipType(rr.getRelationshipType())
                                .status(rr.getStatus())
                                .channel(rr.getChannel())
                                .ownershipType(rr.getOwnershipType())
                                .ownershipPercentage(rr.getOwnershipPercentage())
                                .sponsorName(rr.getSponsorName())
                                .submittedAt(rr.getSubmittedAt())
                                .note(rr.getNote())
                                .build())
                        .toList()
                : List.of();
        List<ResidencyDtos.ResidencyRelationshipLogDto> logs = includeDetails
                ? residencyRelationshipLogRepository.findByApartmentIdWithDetails(a.getId()).stream()
                        .map(l -> ResidencyDtos.ResidencyRelationshipLogDto.builder()
                                .id(l.getId())
                                .apartmentId(a.getId())
                                .apartmentCode(a.getApartmentCode())
                                .residentId(l.getResident().getId())
                                .residentName(l.getResident().getFullName())
                                .requestId(l.getRequestId())
                                .relationCategory(l.getRelationCategory())
                                .action(l.getAction())
                                .fromStatus(l.getFromStatus())
                                .toStatus(l.getToStatus())
                                .reason(l.getReason())
                                .actorName(l.getActorUser() != null ? l.getActorUser().getFullName() : "Hệ thống")
                                .details(l.getDetails())
                                .createdAt(l.getCreatedAt())
                                .build())
                        .toList()
                : List.of();

        return BuildingDtos.ApartmentResponse.builder()
                .id(a.getId())
                .buildingId(b != null ? b.getId() : null)
                .buildingCode(b != null ? b.getCode() : null)
                .buildingName(b != null ? b.getName() : null)
                .floorId(a.getFloor().getId())
                .floorNumber(a.getFloorNumber())
                .floorName(a.getFloor().getName())
                .apartmentNumber(a.getApartmentNumber())
                .apartmentCode(a.getApartmentCode())
                .area(a.getArea())
                .roomCount(a.getRoomCount())
                .status(a.getStatus())
                .note(a.getNote())
                .codeLocked(hasApartmentUsageHistory(a.getId()))
                .activeResidentCount(activeOnly.size())
                .activeOwnerCount(activeOwners.size())
                .activeResidents(includeDetails ? activeLinks.stream().map(this::toResidencyDto).toList() : activeOnly)
                .owners(includeDetails ? ownerLinks.stream().map(this::toOwnerDto).toList() : activeOwners)
                .pendingRequests(pendingRequests)
                .relationshipLogs(logs)
                .createdAt(a.getCreatedAt())
                .build();
    }

    public ResidencyDtos.ApartmentOwnerDto toOwnerDto(ApartmentOwner ao) {
        Building b = ao.getApartment().getBuilding();
        return ResidencyDtos.ApartmentOwnerDto.builder()
                .id(ao.getId())
                .apartmentId(ao.getApartment().getId())
                .apartmentCode(ao.getApartment().getApartmentCode())
                .buildingName(b != null ? b.getName() : null)
                .floorNumber(ao.getApartment().getFloorNumber())
                .floorName(ao.getApartment().getFloor().getName())
                .residentId(ao.getResident().getId())
                .residentName(ao.getResident().getFullName())
                .residentPhone(ao.getResident().getPhone())
                .ownershipType(ao.getOwnershipType())
                .ownershipPercentage(ao.getOwnershipPercentage())
                .ownershipCertificateNo(ao.getOwnershipCertificateNo())
                .startDate(ao.getStartDate())
                .endDate(ao.getEndDate())
                .verificationStatus(ao.getVerificationStatus())
                .active(ao.isActive())
                .note(ao.getNote())
                .build();
    }

    public BuildingDtos.ResidentResponse toResidentDto(Resident r, boolean includeHistory) {
        List<BuildingDtos.ResidencyItemDto> residencies = includeHistory
                ? apartmentResidentRepository.findHistoryByResidentId(r.getId()).stream()
                        .map(this::toResidencyDto)
                        .toList()
                : List.of();
        List<ResidencyDtos.ApartmentOwnerDto> ownerships = includeHistory
                ? apartmentOwnerRepository.findHistoryByResidentId(r.getId()).stream()
                        .map(ao -> ResidencyDtos.ApartmentOwnerDto.builder()
                                .id(ao.getId())
                                .apartmentId(ao.getApartment().getId())
                                .apartmentCode(ao.getApartment().getApartmentCode())
                                .residentId(r.getId())
                                .residentName(r.getFullName())
                                .ownershipType(ao.getOwnershipType())
                                .ownershipPercentage(ao.getOwnershipPercentage())
                                .ownershipCertificateNo(ao.getOwnershipCertificateNo())
                                .startDate(ao.getStartDate())
                                .endDate(ao.getEndDate())
                                .verificationStatus(ao.getVerificationStatus())
                                .active(ao.isActive())
                                .note(ao.getNote())
                                .build())
                        .toList()
                : List.of();
        return BuildingDtos.ResidentResponse.builder()
                .id(r.getId())
                .userId(r.getUser() != null ? r.getUser().getId() : null)
                .username(r.getUser() != null ? r.getUser().getUsername() : null)
                .fullName(r.getFullName())
                .idCardNumber(r.getIdCardNumber())
                .dateOfBirth(r.getDateOfBirth())
                .gender(r.getGender())
                .phone(r.getPhone())
                .email(r.getEmail())
                .hometown(r.getHometown())
                .status(r.getStatus())
                .residencies(residencies)
                .ownerships(ownerships)
                .createdAt(r.getCreatedAt())
                .build();
    }

    public BuildingDtos.ResidencyItemDto toResidencyDto(ApartmentResident ar) {
        Building b = ar.getApartment().getBuilding();
        return BuildingDtos.ResidencyItemDto.builder()
                .id(ar.getId())
                .apartmentId(ar.getApartment().getId())
                .apartmentCode(ar.getApartment().getApartmentCode())
                .buildingName(b != null ? b.getName() : null)
                .floorNumber(ar.getApartment().getFloorNumber())
                .floorName(ar.getApartment().getFloor().getName())
                .residentId(ar.getResident().getId())
                .residentName(ar.getResident().getFullName())
                .residentPhone(ar.getResident().getPhone())
                .relationshipType(ar.getRelationshipType())
                .startDate(ar.getStartDate())
                .endDate(ar.getEndDate())
                .primaryResident(ar.isPrimaryResident())
                .active(ar.isActive())
                .status(ar.getStatus())
                .landlordName(ar.getLandlordName())
                .landlordPhone(ar.getLandlordPhone())
                .note(ar.getNote())
                .build();
    }
}
