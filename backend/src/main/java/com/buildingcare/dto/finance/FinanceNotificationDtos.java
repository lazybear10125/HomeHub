package com.buildingcare.dto.finance;

import com.buildingcare.entity.enums.FinanceNotificationStatus;
import com.buildingcare.entity.enums.InvoiceStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class FinanceNotificationDtos {
    private FinanceNotificationDtos() {}

    @Data
    public static class AnalyzeFinanceRequest {
        @Min(1)
        @Max(12)
        private Integer billingMonth;

        @Min(2020)
        @Max(2100)
        private Integer billingYear;

        private Long apartmentId;
        private List<Long> invoiceIds;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AiFinanceAnalysisResponse {
        private String title;
        private String summary;
        private String description;
        private String paymentReminder;
        private String suggestedTone;
        private String recommendation;
        private boolean aiGenerated;
        private String modelName;
        private String fallbackReason;
        private int invoiceCount;
        private int apartmentCount;
        private BigDecimal totalAmount;
        private BigDecimal paidAmount;
        private BigDecimal remainingAmount;
        private List<Long> invoiceIds;
        private Integer billingMonth;
        private Integer billingYear;
    }

    @Data
    public static class SaveFinanceNotificationRequest {
        private Long draftId;

        @Min(1)
        @Max(12)
        private Integer billingMonth;

        @Min(2020)
        @Max(2100)
        private Integer billingYear;

        private Long apartmentId;
        private List<Long> invoiceIds;

        @NotBlank(message = "Tiêu đề thông báo không được để trống")
        @Size(max = 200, message = "Tiêu đề tối đa 200 ký tự")
        private String title;

        @NotBlank(message = "Nhận xét ngắn không được để trống")
        @Size(max = 1000, message = "Nhận xét ngắn tối đa 1000 ký tự")
        private String summary;

        @NotBlank(message = "Mô tả chi tiết không được để trống")
        @Size(max = 4000, message = "Mô tả chi tiết tối đa 4000 ký tự")
        private String description;

        @Size(max = 500)
        private String paymentReminder;

        @Size(max = 60)
        private String suggestedTone;

        @Size(max = 500)
        private String recommendation;

        private boolean aiGenerated;
        private String aiModel;
        private boolean markReviewed;
    }

    @Data
    public static class SendFinanceNotificationRequest {
        private Long draftId;

        @Min(1)
        @Max(12)
        private Integer billingMonth;

        @Min(2020)
        @Max(2100)
        private Integer billingYear;

        private Long apartmentId;
        private List<Long> invoiceIds;

        @NotBlank(message = "Tiêu đề thông báo không được để trống")
        @Size(max = 200)
        private String title;

        @NotBlank(message = "Nhận xét ngắn không được để trống")
        @Size(max = 1000)
        private String summary;

        @NotBlank(message = "Mô tả chi tiết không được để trống")
        @Size(max = 4000)
        private String description;

        @Size(max = 500)
        private String paymentReminder;

        @Size(max = 60)
        private String suggestedTone;

        @Size(max = 500)
        private String recommendation;

        private boolean aiGenerated;
        private String aiModel;

        /** Explicit confirmation flag required before sending. */
        private boolean confirmed;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FinanceNotificationPreviewResponse {
        private String title;
        private String summary;
        private String description;
        private String paymentReminder;
        private Integer billingMonth;
        private Integer billingYear;
        private int invoiceCount;
        private int apartmentCount;
        private int estimatedRecipientCount;
        private BigDecimal totalAmount;
        private BigDecimal remainingAmount;
        private List<InvoiceSummaryDto> invoices;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class InvoiceSummaryDto {
        private Long id;
        private String invoiceCode;
        private Long apartmentId;
        private String apartmentCode;
        private Integer billingMonth;
        private Integer billingYear;
        private LocalDate dueDate;
        private BigDecimal totalAmount;
        private BigDecimal paidAmount;
        private BigDecimal remainingAmount;
        private InvoiceStatus status;
        private String note;
        private List<String> feeNames;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FinanceNotificationResponse {
        private Long id;
        private Integer billingMonth;
        private Integer billingYear;
        private Long apartmentId;
        private List<Long> invoiceIds;
        private String title;
        private String summary;
        private String description;
        private String paymentReminder;
        private String suggestedTone;
        private String recommendation;
        private boolean aiGenerated;
        private String aiModel;
        private FinanceNotificationStatus status;
        private String failureReason;
        private String createdByName;
        private String reviewedByName;
        private LocalDateTime reviewedAt;
        private String sentByName;
        private LocalDateTime sentAt;
        private int totalRecipients;
        private int sentCount;
        private int failedCount;
        private LocalDateTime createdAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FinanceNotificationStatsDto {
        private long totalSentBatches;
        private long totalDraftBatches;
        private long totalFailedBatches;
        private long totalResidentsReceived;
        private long unreadCount;
        private long readCount;
        private long failedDeliveries;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ResidentFinanceNotificationResponse {
        private Long id;
        private Long financeNotificationId;
        private Long notificationId;
        private Long apartmentId;
        private String apartmentCode;
        private Integer billingMonth;
        private Integer billingYear;
        private String title;
        private String summary;
        private String description;
        private String paymentReminder;
        private boolean read;
        private LocalDateTime readAt;
        private LocalDateTime createdAt;
        private BigDecimal totalAmount;
        private BigDecimal paidAmount;
        private BigDecimal remainingAmount;
        private LocalDate nearestDueDate;
        private List<InvoiceSummaryDto> invoices;
    }
}
