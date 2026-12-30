package com.buildingcare.service;

import com.buildingcare.dto.building.BuildingDtos;
import com.buildingcare.dto.residency.ResidencyDtos;
import com.buildingcare.entity.*;
import com.buildingcare.repository.ResidencyDocumentRepository;
import com.buildingcare.repository.ResidencyRelationshipLogRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Maps residency entities (requests, documents, logs, ownerships, residencies, invitations) to DTOs.
 */
@Component
@RequiredArgsConstructor
public class ResidencyMapper {

    private final ResidencyDocumentRepository documentRepository;
    private final ResidencyRelationshipLogRepository logRepository;

    public ResidencyDtos.ResidencyRequestResponse toRequestResponse(ResidencyRequest req, boolean includeLogsAndDocs) {
        List<ResidencyDtos.ResidencyDocumentDto> docs = includeLogsAndDocs
                ? documentRepository.findByRequestIdOrderByUploadedAtAsc(req.getId()).stream()
                        .map(this::toDocumentDto).toList()
                : List.of();
        List<ResidencyDtos.ResidencyRelationshipLogDto> logs = includeLogsAndDocs
                ? logRepository.findByRequestIdWithDetails(req.getId()).stream()
                        .map(this::toLogDto).toList()
                : List.of();
        Building b = req.getApartment().getBuilding() != null
                ? req.getApartment().getBuilding()
                : req.getApartment().getFloor().getBuilding();

        return ResidencyDtos.ResidencyRequestResponse.builder()
                .id(req.getId())
                .residentId(req.getResident().getId())
                .residentName(req.getResident().getFullName())
                .residentPhone(req.getResident().getPhone())
                .residentEmail(req.getResident().getEmail())
                .residentIdCardNumber(req.getResident().getIdCardNumber())
                .apartmentId(req.getApartment().getId())
                .apartmentCode(req.getApartment().getApartmentCode())
                .buildingName(b != null ? b.getName() : null)
                .floorNumber(req.getApartment().getFloorNumber())
                .apartmentNumber(req.getApartment().getApartmentNumber())
                .floorName(req.getApartment().getFloor().getName())
                .requestType(req.getRequestType())
                .relationshipType(req.getRelationshipType())
                .status(req.getStatus())
                .channel(req.getChannel())
                .createdByName(req.getCreatedBy() != null ? req.getCreatedBy().getFullName() : null)
                .alsoResiding(req.isAlsoResiding())
                .ownershipType(req.getOwnershipType())
                .ownershipPercentage(req.getOwnershipPercentage())
                .ownershipCertificateNo(req.getOwnershipCertificateNo())
                .landlordName(req.getLandlordName())
                .landlordPhone(req.getLandlordPhone())
                .sponsorName(req.getSponsorName())
                .startDate(req.getStartDate())
                .endDate(req.getEndDate())
                .idCardNumber(req.getIdCardNumber())
                .note(req.getNote())
                .submittedAt(req.getSubmittedAt())
                .reviewedByName(req.getReviewedBy() != null ? req.getReviewedBy().getFullName() : null)
                .reviewedAt(req.getReviewedAt())
                .rejectionReason(req.getRejectionReason())
                .resubmittedCount(req.getResubmittedCount())
                .documents(docs)
                .logs(logs)
                .build();
    }

    public ResidencyDtos.ResidencyDocumentDto toDocumentDto(ResidencyDocument d) {
        return ResidencyDtos.ResidencyDocumentDto.builder()
                .id(d.getId())
                .requestId(d.getRequest().getId())
                .documentType(d.getDocumentType())
                .fileName(d.getFileName())
                .downloadUrl("/api/residency-documents/" + d.getId() + "/download")
                .contentType(d.getContentType())
                .fileSize(d.getFileSize())
                .uploadedAt(d.getUploadedAt())
                .verificationStatus(d.getVerificationStatus())
                .verifiedByName(d.getVerifiedBy() != null ? d.getVerifiedBy().getFullName() : null)
                .verifiedAt(d.getVerifiedAt())
                .rejectionReason(d.getRejectionReason())
                .build();
    }

    public ResidencyDtos.ResidencyRelationshipLogDto toLogDto(ResidencyRelationshipLog l) {
        return ResidencyDtos.ResidencyRelationshipLogDto.builder()
                .id(l.getId())
                .apartmentId(l.getApartment().getId())
                .apartmentCode(l.getApartment().getApartmentCode())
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

    public ResidencyDtos.InvitationResponse toInvitationDto(ResidentInvitation inv, Long currentUserId, Resident currentResident) {
        boolean incoming = !inv.getInvitedByUser().getId().equals(currentUserId)
                && (currentResident != null && inv.getInviteeResident() != null
                        && inv.getInviteeResident().getId().equals(currentResident.getId())
                || (currentResident != null && inv.getInviteeEmail() != null
                        && inv.getInviteeEmail().equalsIgnoreCase(currentResident.getEmail()))
                || (currentResident != null && inv.getInviteePhone() != null
                        && inv.getInviteePhone().equals(currentResident.getPhone())));

        return ResidencyDtos.InvitationResponse.builder()
                .id(inv.getId())
                .apartmentId(inv.getApartment().getId())
                .apartmentCode(inv.getApartment().getApartmentCode())
                .floorName(inv.getApartment().getFloor().getName())
                .invitedByUserId(inv.getInvitedByUser().getId())
                .invitedByName(inv.getInvitedByUser().getFullName())
                .inviteeResidentId(inv.getInviteeResident() != null ? inv.getInviteeResident().getId() : null)
                .inviteeName(inv.getInviteeName())
                .inviteeEmail(inv.getInviteeEmail())
                .inviteePhone(inv.getInviteePhone())
                .relationshipType(inv.getRelationshipType())
                .status(inv.getStatus())
                .residencyRequestId(inv.getResidencyRequestId())
                .startDate(inv.getStartDate())
                .expiresAt(inv.getExpiresAt())
                .acceptedAt(inv.getAcceptedAt())
                .note(inv.getNote())
                .createdAt(inv.getCreatedAt())
                .incomingForCurrentUser(incoming)
                .build();
    }
}
