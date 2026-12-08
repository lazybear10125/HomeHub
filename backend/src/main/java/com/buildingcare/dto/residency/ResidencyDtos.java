package com.buildingcare.dto.residency;

import com.buildingcare.dto.building.BuildingDtos;
import com.buildingcare.entity.enums.*;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class ResidencyDtos {
    private ResidencyDtos() {}

    @Data
    public static class CreateResidencyRequest {
        private Long apartmentId;

        @Size(max = 30, message = "Mã căn hộ tối đa 30 ký tự")
        private String apartmentCode;

        private Integer floorNumber;

        @NotNull(message = "Loại yêu cầu không được để trống")
        private ResidencyRequestType requestType;

        private boolean alsoResiding;

        private OwnershipType ownershipType;

        @DecimalMin(value = "0.01", message = "Tỷ lệ sở hữu phải lớn hơn 0%")
        @DecimalMax(value = "100.00", message = "Tỷ lệ sở hữu tối đa 100%")
        private BigDecimal ownershipPercentage;

        @Size(max = 100, message = "Số giấy chứng nhận tối đa 100 ký tự")
        private String ownershipCertificateNo;

        @Size(max = 120, message = "Tên bên cho thuê tối đa 120 ký tự")
        private String landlordName;

        @Size(max = 20, message = "Số điện thoại bên cho thuê tối đa 20 ký tự")
        private String landlordPhone;

        @Size(max = 120, message = "Tên chủ hộ bảo lãnh tối đa 120 ký tự")
        private String sponsorName;

        @NotNull(message = "Ngày bắt đầu không được để trống")
        private LocalDate startDate;

        private LocalDate endDate;

        @Size(max = 30, message = "Số CCCD/CMND tối đa 30 ký tự")
        private String idCardNumber;

        @Size(max = 500, message = "Ghi chú tối đa 500 ký tự")
        private String note;
    }

    @Data
    public static class ResubmitResidencyRequest {
        private boolean alsoResiding;
        private OwnershipType ownershipType;

        @DecimalMin(value = "0.01", message = "Tỷ lệ sở hữu phải lớn hơn 0%")
        @DecimalMax(value = "100.00", message = "Tỷ lệ sở hữu tối đa 100%")
        private BigDecimal ownershipPercentage;

        @Size(max = 100, message = "Số giấy chứng nhận tối đa 100 ký tự")
        private String ownershipCertificateNo;

        @Size(max = 120, message = "Tên bên cho thuê tối đa 120 ký tự")
        private String landlordName;

        @Size(max = 20, message = "Số điện thoại bên cho thuê tối đa 20 ký tự")
        private String landlordPhone;

        @Size(max = 120, message = "Tên chủ hộ bảo lãnh tối đa 120 ký tự")
        private String sponsorName;

        @NotNull(message = "Ngày bắt đầu không được để trống")
        private LocalDate startDate;

        private LocalDate endDate;

        @Size(max = 30, message = "Số CCCD/CMND tối đa 30 ký tự")
        private String idCardNumber;

        @Size(max = 500, message = "Ghi chú tối đa 500 ký tự")
        private String note;
    }

    @Data
    public static class RequestMoreInfoRequest {
        @NotBlank(message = "Vui lòng nhập nội dung cần bổ sung")
        @Size(max = 500, message = "Nội dung yêu cầu bổ sung tối đa 500 ký tự")
        private String reason;
    }

    @Data
    public static class OfflineResidencyRequest {
        private Long apartmentId;

        @Size(max = 30, message = "Mã căn hộ tối đa 30 ký tự")
        private String apartmentCode;

        private Long buildingId;
        private Integer floorNumber;

        @Size(max = 10, message = "Số căn hộ tối đa 10 ký tự")
        private String apartmentNumber;

        @NotBlank(message = "Họ tên cư dân không được để trống")
        @Size(max = 120, message = "Họ tên tối đa 120 ký tự")
        private String fullName;

        @Email(message = "Email không hợp lệ")
        @Size(max = 120, message = "Email tối đa 120 ký tự")
        private String email;

        @NotBlank(message = "Số điện thoại không được để trống")
        @Size(max = 20, message = "Số điện thoại tối đa 20 ký tự")
        private String phone;

        @Size(max = 30, message = "Số CCCD/CMND tối đa 30 ký tự")
        private String idCardNumber;

        @NotNull(message = "Loại quan hệ không được để trống")
        private ResidencyRequestType requestType;

        private boolean alsoResiding;
        private OwnershipType ownershipType;

        @DecimalMin(value = "0.01", message = "Tỷ lệ sở hữu phải lớn hơn 0%")
        @DecimalMax(value = "100.00", message = "Tỷ lệ sở hữu tối đa 100%")
        private BigDecimal ownershipPercentage;

        @Size(max = 100, message = "Số giấy chứng nhận tối đa 100 ký tự")
        private String ownershipCertificateNo;

        @Size(max = 120, message = "Tên bên cho thuê tối đa 120 ký tự")
        private String landlordName;

        @Size(max = 20, message = "Số điện thoại bên cho thuê tối đa 20 ký tự")
        private String landlordPhone;

        @Size(max = 120, message = "Tên chủ hộ bảo lãnh tối đa 120 ký tự")
        private String sponsorName;

        @NotNull(message = "Ngày bắt đầu không được để trống")
        private LocalDate startDate;

        private LocalDate endDate;

        @Size(max = 500, message = "Ghi chú tối đa 500 ký tự")
        private String note;
    }

    @Data
    public static class RejectResidencyRequest {
        @NotBlank(message = "Vui lòng nhập lý do từ chối")
        @Size(max = 500, message = "Lý do từ chối tối đa 500 ký tự")
        private String rejectionReason;
    }

    @Data
    public static class RenewTenancyRequest {
        @NotNull(message = "Ngày bắt đầu gia hạn không được để trống")
        private LocalDate newStartDate;

        @NotNull(message = "Ngày kết thúc gia hạn không được để trống")
        private LocalDate newEndDate;

        @Size(max = 255)
        private String note;
    }

    @Data
    public static class EndOwnershipRequest {
        @NotNull(message = "Ngày kết thúc sở hữu không được để trống")
        private LocalDate endDate;

        @Size(max = 500)
        private String note;
    }

    @Data
    public static class CreateInvitationRequest {
        private Long apartmentId;

        @Size(max = 30, message = "Mã căn hộ tối đa 30 ký tự")
        private String apartmentCode;

        @NotBlank(message = "Họ tên thành viên không được để trống")
        @Size(max = 120)
        private String inviteeName;

        @Email(message = "Email không hợp lệ")
        @Size(max = 120)
        private String inviteeEmail;

        @NotBlank(message = "Số điện thoại thành viên không được để trống")
        @Size(max = 20)
        private String inviteePhone;

        private RelationshipType relationshipType;

        private LocalDate startDate;

        @Size(max = 500)
        private String note;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ResidencyDocumentDto {
        private Long id;
        private Long requestId;
        private DocumentType documentType;
        private String fileName;
        private String downloadUrl;
        private String contentType;
        private long fileSize;
        private LocalDateTime uploadedAt;
        private DocumentVerificationStatus verificationStatus;
        private String verifiedByName;
        private LocalDateTime verifiedAt;
        private String rejectionReason;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ResidencyRelationshipLogDto {
        private Long id;
        private Long apartmentId;
        private String apartmentCode;
        private Long residentId;
        private String residentName;
        private Long requestId;
        private String relationCategory;
        private String action;
        private String fromStatus;
        private String toStatus;
        private String reason;
        private String actorName;
        private String details;
        private LocalDateTime createdAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ResidencyRequestResponse {
        private Long id;
        private Long residentId;
        private String residentName;
        private String residentPhone;
        private String residentEmail;
        private String residentIdCardNumber;
        private Long apartmentId;
        private String apartmentCode;
        private String buildingName;
        private Integer floorNumber;
        private String apartmentNumber;
        private String floorName;
        private ResidencyRequestType requestType;
        private RelationshipType relationshipType;
        private ResidencyRequestStatus status;
        private RegistrationChannel channel;
        private String createdByName;
        private boolean alsoResiding;
        private OwnershipType ownershipType;
        private BigDecimal ownershipPercentage;
        private String ownershipCertificateNo;
        private String landlordName;
        private String landlordPhone;
        private String sponsorName;
        private LocalDate startDate;
        private LocalDate endDate;
        private String idCardNumber;
        private String note;
        private LocalDateTime submittedAt;
        private String reviewedByName;
        private LocalDateTime reviewedAt;
        private String rejectionReason;
        private int resubmittedCount;
        private List<ResidencyDocumentDto> documents;
        private List<ResidencyRelationshipLogDto> logs;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ApartmentOwnerDto {
        private Long id;
        private Long apartmentId;
        private String apartmentCode;
        private String buildingName;
        private Integer floorNumber;
        private String floorName;
        private Long residentId;
        private String residentName;
        private String residentPhone;
        private OwnershipType ownershipType;
        private BigDecimal ownershipPercentage;
        private String ownershipCertificateNo;
        private LocalDate startDate;
        private LocalDate endDate;
        private String verificationStatus;
        private boolean active;
        private String note;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MyApartmentOverviewDto {
        private Long apartmentId;
        private String apartmentCode;
        private String buildingName;
        private Long floorId;
        private Integer floorNumber;
        private String floorName;
        private String apartmentNumber;
        private BigDecimal area;
        private Integer roomCount;
        private ApartmentStatus apartmentStatus;
        @JsonProperty("isOwner")
        private boolean isOwner;
        @JsonProperty("isResident")
        private boolean isResident;
        private boolean canInviteMembers;
        private List<ApartmentOwnerDto> myOwnerships;
        private List<BuildingDtos.ResidencyItemDto> myResidencies;
        private List<ApartmentOwnerDto> apartmentOwners;
        private List<BuildingDtos.ResidencyItemDto> activeResidents;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class InvitationResponse {
        private Long id;
        private Long apartmentId;
        private String apartmentCode;
        private String floorName;
        private Long invitedByUserId;
        private String invitedByName;
        private Long inviteeResidentId;
        private String inviteeName;
        private String inviteeEmail;
        private String inviteePhone;
        private RelationshipType relationshipType;
        private InvitationStatus status;
        private Long residencyRequestId;
        private LocalDate startDate;
        private LocalDateTime expiresAt;
        private LocalDateTime acceptedAt;
        private String note;
        private LocalDateTime createdAt;
        private boolean incomingForCurrentUser;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ApartmentDirectoryItemDto {
        private Long id;
        private String apartmentCode;
        private Long buildingId;
        private String buildingCode;
        private String buildingName;
        private Integer floorNumber;
        private String floorName;
        private String apartmentNumber;
        private ApartmentStatus status;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ApartmentLookupDto {
        private Long id;
        private String apartmentCode;
        private Long buildingId;
        private String buildingCode;
        private String buildingName;
        private Integer floorNumber;
        private String floorName;
        private String apartmentNumber;
        private BigDecimal area;
        private Integer roomCount;
        private ApartmentStatus status;
    }
}
