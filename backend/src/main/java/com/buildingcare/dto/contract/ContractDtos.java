package com.buildingcare.dto.contract;

import com.buildingcare.entity.enums.ContractSignerRole;
import com.buildingcare.entity.enums.ContractStatus;
import com.buildingcare.entity.enums.ContractType;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class ContractDtos {
    private ContractDtos() {}

    @Data
    public static class SaveContractRequest {
        @NotBlank(message = "Mã hợp đồng không được để trống")
        @Size(max = 50)
        private String contractCode;

        @NotNull(message = "Loại hợp đồng không được để trống")
        private ContractType contractType;

        @NotNull(message = "Căn hộ không được để trống")
        private Long apartmentId;

        private Long signerResidentId;

        @NotBlank(message = "Họ tên người ký không được để trống")
        @Size(max = 120)
        private String signerName;

        @Size(max = 20)
        private String signerPhone;

        @Size(max = 120)
        private String signerEmail;

        @Size(max = 30)
        private String signerIdCard;

        @NotNull(message = "Vai trò người ký không được để trống")
        private ContractSignerRole signerRole;

        private LocalDate signedDate;

        @NotNull(message = "Ngày bắt đầu hợp đồng không được để trống")
        private LocalDate startDate;

        private LocalDate endDate;

        @DecimalMin(value = "0.0", message = "Giá trị hợp đồng không hợp lệ")
        private BigDecimal contractValue;

        private Boolean alsoResiding;

        @DecimalMin(value = "0.01", message = "Tỷ lệ sở hữu phải lớn hơn 0")
        @DecimalMax(value = "100.00", message = "Tỷ lệ sở hữu tối đa 100%")
        private BigDecimal ownershipPercentage;

        private Long residencyRequestId;

        @Size(max = 1000)
        private String note;

        private boolean submitForVerification;
    }

    @Data
    public static class VerifyContractRequest {
        @DecimalMin(value = "0.01")
        @DecimalMax(value = "100.00")
        private BigDecimal ownershipPercentage;

        private Boolean alsoResiding;

        @Size(max = 500)
        private String note;
    }

    @Data
    public static class ReasonRequest {
        @NotBlank(message = "Vui lòng nhập lý do")
        @Size(max = 500)
        private String reason;
    }

    @Data
    public static class ExtendContractRequest {
        @NotNull(message = "Ngày kết thúc mới không được để trống")
        private LocalDate newEndDate;

        @Size(max = 500)
        private String note;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ContractHistoryDto {
        private Long id;
        private String action;
        private String fromStatus;
        private String toStatus;
        private String reason;
        private String detail;
        private String actorName;
        private LocalDateTime createdAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ContractResponse {
        private Long id;
        private String contractCode;
        private ContractType contractType;
        private Long apartmentId;
        private String apartmentCode;
        private String buildingName;
        private Long signerResidentId;
        private String signerName;
        private String signerPhone;
        private String signerEmail;
        private ContractSignerRole signerRole;
        private LocalDate signedDate;
        private LocalDate startDate;
        private LocalDate endDate;
        private BigDecimal contractValue;
        private ContractStatus status;
        private boolean alsoResiding;
        private BigDecimal ownershipPercentage;
        private boolean hasDocument;
        private String documentFileName;
        private String documentContentType;
        private Long documentFileSize;
        private Long residencyRequestId;
        private Long linkedOwnerId;
        private Long linkedResidencyId;
        private String rejectionReason;
        private String terminationReason;
        private String note;
        private Long daysRemaining;
        private String warningLevel;
        private String createdByName;
        private String verifiedByName;
        private LocalDateTime verifiedAt;
        private String terminatedByName;
        private LocalDateTime terminatedAt;
        private Long version;
        private String syncSource;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;
        private List<ContractHistoryDto> histories;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ContractAlertSummaryDto {
        private long expiringWithin30Count;
        private long expiredCount;
        private long pendingVerifyCount;
        private long rejectedCount;
        private String alertThresholds;
    }
}
