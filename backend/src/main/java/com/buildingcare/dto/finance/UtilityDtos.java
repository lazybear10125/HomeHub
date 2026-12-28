package com.buildingcare.dto.finance;

import com.buildingcare.entity.enums.TariffPricingMethod;
import com.buildingcare.entity.enums.UtilityPeriodStatus;
import com.buildingcare.entity.enums.UtilityReadingStatus;
import com.buildingcare.entity.enums.UtilityType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class UtilityDtos {
    private UtilityDtos() {}

    @Data
    public static class MeterReadingInput {
        @NotNull(message = "Căn hộ không được để trống")
        private Long apartmentId;

        @NotNull(message = "Chỉ số cũ không được để trống")
        @DecimalMin(value = "0.0", message = "Chỉ số cũ không được âm")
        private BigDecimal previousIndex;

        @NotNull(message = "Chỉ số mới không được để trống")
        @DecimalMin(value = "0.0", message = "Chỉ số mới không được âm")
        private BigDecimal currentIndex;

        @Size(max = 255)
        private String note;
    }

    @Data
    public static class BatchMeterReadingRequest {
        @NotNull(message = "Loại đồng hồ không được để trống")
        private UtilityType utilityType;

        @NotNull
        @Min(1)
        @Max(12)
        private Integer billingMonth;

        @NotNull
        @Min(2020)
        @Max(2100)
        private Integer billingYear;

        @NotEmpty(message = "Danh sách chỉ số không được trống")
        @Valid
        private List<MeterReadingInput> readings;
    }

    @Data
    public static class TechnicianReadingRequest {
        @NotNull(message = "Căn hộ không được để trống")
        private Long apartmentId;

        @NotNull(message = "Loại đồng hồ không được để trống")
        private UtilityType utilityType;

        @NotNull @Min(1) @Max(12)
        private Integer billingMonth;

        @NotNull @Min(2020) @Max(2100)
        private Integer billingYear;

        @DecimalMin(value = "0.0", message = "Chỉ số cũ không được âm")
        private BigDecimal previousIndex;

        @NotNull(message = "Chỉ số mới không được để trống")
        @DecimalMin(value = "0.0", message = "Chỉ số mới không được âm")
        private BigDecimal currentIndex;

        @Size(max = 255)
        private String note;
    }

    @Data
    public static class ConfirmReadingRequest {
        @NotNull(message = "Chỉ số xác nhận không được để trống")
        @DecimalMin(value = "0.0", message = "Chỉ số xác nhận không được âm")
        private BigDecimal confirmedIndex;

        @DecimalMin(value = "0.0", message = "Chỉ số cũ không được âm")
        private BigDecimal previousIndex;

        @Size(max = 255)
        private String note;

        private boolean resolveDecreaseAnomaly;

        @Size(max = 300)
        private String anomalyResolutionNote;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MeterReadingRowDto {
        private Long readingId;
        private Long periodId;
        private Long apartmentId;
        private String apartmentCode;
        private String buildingName;
        private Integer floorNumber;
        private UtilityType utilityType;
        private Integer billingMonth;
        private Integer billingYear;
        private BigDecimal previousIndex;
        private BigDecimal currentIndex;
        private BigDecimal consumption;
        private UtilityReadingStatus status;
        private String note;
        private String meterImageUrl;
        private BigDecimal aiDetectedIndex;
        private UtilityType aiDetectedUtilityType;
        private BigDecimal aiConfidence;
        private String aiModel;
        private String aiMethod;
        private LocalDateTime aiDetectedAt;
        private String aiImageQuality;
        private String aiRawNote;
        private boolean anomalyFlag;
        private String anomalyReason;
        private String recordedByName;
        private LocalDateTime recordedAt;
        private String confirmedByName;
        private LocalDateTime confirmedAt;
        private Long assignedTechnicianId;
        private String assignedTechnicianName;
        private Long tariffId;
        private String tariffCodeSnapshot;
        private String tariffBreakdownJson;
        private BigDecimal calculatedSubtotal;
        private BigDecimal calculatedVatAmount;
        private BigDecimal calculatedSurchargeAmount;
        private BigDecimal calculatedTotalAmount;
        private Long billedInvoiceId;
        private LocalDateTime billedAt;
        private boolean recorded;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AiMeterScanResponse {
        private Long readingId;
        private Long apartmentId;
        private String apartmentCode;
        private UtilityType expectedUtilityType;
        private UtilityType detectedUtilityType;
        private boolean aiAvailable;
        private boolean readable;
        private BigDecimal aiDetectedIndex;
        private BigDecimal previousIndex;
        private BigDecimal estimatedConsumption;
        private BigDecimal confidence;
        private String aiModel;
        private String aiMethod;
        private String imageQuality;
        private String meterImageUrl;
        private LocalDateTime detectedAt;
        private boolean anomalyFlag;
        private String anomalyReason;
        private String message;
        private UtilityReadingStatus status;
    }

    @Data
    public static class TariffTierInput {
        @NotNull
        @Min(1)
        private Integer tierOrder;

        @Size(max = 80)
        private String label;

        @NotNull
        @DecimalMin(value = "0.0")
        private BigDecimal minUnits;

        @DecimalMin(value = "0.01")
        private BigDecimal maxUnits;

        @NotNull
        @DecimalMin(value = "0.0")
        private BigDecimal unitPrice;
    }

    @Data
    public static class TariffRequest {
        @NotBlank(message = "Mã biểu giá không được để trống")
        @Size(max = 50)
        private String code;

        @NotBlank(message = "Tên biểu giá không được để trống")
        @Size(max = 150)
        private String name;

        @NotNull(message = "Loại dịch vụ không được để trống")
        private UtilityType utilityType;

        @NotNull(message = "Phương pháp tính không được để trống")
        private TariffPricingMethod pricingMethod;

        @DecimalMin(value = "0.0")
        private BigDecimal fixedUnitPrice;

        @DecimalMin(value = "0.0")
        @DecimalMax(value = "100.0")
        private BigDecimal vatPercent = BigDecimal.ZERO;

        @DecimalMin(value = "0.0")
        @DecimalMax(value = "100.0")
        private BigDecimal surchargePercent = BigDecimal.ZERO;

        @DecimalMin(value = "0.0")
        private BigDecimal surchargeFixed = BigDecimal.ZERO;

        @NotNull(message = "Ngày hiệu lực bắt đầu không được để trống")
        private LocalDate effectiveFrom;

        private LocalDate effectiveTo;

        private Boolean active;

        @Size(max = 500)
        private String description;

        @Size(max = 300)
        private String changeNote;

        @Valid
        private List<TariffTierInput> tiers;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TariffTierDto {
        private Long id;
        private Integer tierOrder;
        private String label;
        private BigDecimal minUnits;
        private BigDecimal maxUnits;
        private BigDecimal unitPrice;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TariffResponse {
        private Long id;
        private String code;
        private String name;
        private UtilityType utilityType;
        private TariffPricingMethod pricingMethod;
        private BigDecimal fixedUnitPrice;
        private BigDecimal vatPercent;
        private BigDecimal surchargePercent;
        private BigDecimal surchargeFixed;
        private LocalDate effectiveFrom;
        private LocalDate effectiveTo;
        private boolean active;
        private String description;
        private String createdByName;
        private String updatedByName;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;
        private List<TariffTierDto> tiers;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TariffHistoryDto {
        private Long id;
        private Long tariffId;
        private String tariffCode;
        private String action;
        private String snapshotJson;
        private String changedByName;
        private String note;
        private LocalDateTime createdAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TierCalculationLine {
        private Integer tierOrder;
        private String label;
        private BigDecimal fromUnits;
        private BigDecimal toUnits;
        private BigDecimal unitsUsed;
        private BigDecimal unitPrice;
        private BigDecimal amount;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CostCalculationDto {
        private Long tariffId;
        private String tariffCode;
        private String tariffName;
        private TariffPricingMethod pricingMethod;
        private BigDecimal consumption;
        private BigDecimal subtotal;
        private BigDecimal vatPercent;
        private BigDecimal vatAmount;
        private BigDecimal surchargePercent;
        private BigDecimal surchargeFixed;
        private BigDecimal surchargeAmount;
        private BigDecimal totalAmount;
        private List<TierCalculationLine> tierLines;
        private String breakdownJson;
    }

    @Data
    public static class BillingPeriodRequest {
        @NotNull
        private UtilityType utilityType;

        @NotNull @Min(1) @Max(12)
        private Integer billingMonth;

        @NotNull @Min(2020) @Max(2100)
        private Integer billingYear;

        @NotNull(message = "Ngày bắt đầu kỳ ghi không được để trống")
        private LocalDate startDate;

        @NotNull(message = "Ngày kết thúc kỳ ghi không được để trống")
        private LocalDate endDate;

        private LocalDateTime reminderAt;
        private LocalDateTime lockAt;
        private Long assignedUserId;

        @Size(max = 500)
        private String note;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class BillingPeriodResponse {
        private Long id;
        private UtilityType utilityType;
        private Integer billingMonth;
        private Integer billingYear;
        private LocalDate startDate;
        private LocalDate endDate;
        private LocalDateTime reminderAt;
        private LocalDateTime lockAt;
        private Long assignedUserId;
        private String assignedUserName;
        private UtilityPeriodStatus status;
        private Integer totalApartments;
        private boolean autoGenerated;
        private String note;
        private long recordedCount;
        private long confirmedCount;
        private long anomalyCount;
        private long billedCount;
        private LocalDateTime createdAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UtilityOverviewDto {
        private UtilityType utilityType;
        private Integer billingYear;
        private Integer billingMonth;
        private BillingPeriodResponse period;
        private long totalApartments;
        private long notRecordedCount;
        private long recordedCount;
        private long pendingConfirmationCount;
        private long confirmedCount;
        private long anomalyCount;
        private long billedCount;
        private BigDecimal totalConsumption;
        private BigDecimal totalEstimatedAmount;
        private TariffResponse activeTariff;
    }

    @Data
    public static class GenerateUtilityInvoicesRequest {
        @NotNull @Min(1) @Max(12)
        private Integer billingMonth;

        @NotNull @Min(2020) @Max(2100)
        private Integer billingYear;

        private LocalDate dueDate;

        @Size(max = 500)
        private String note;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FloorConsumptionDto {
        private Integer floorNumber;
        private long apartmentCount;
        private BigDecimal totalConsumption;
        private BigDecimal totalAmount;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MonthlyConsumptionDto {
        private String period;
        private int billingYear;
        private int billingMonth;
        private BigDecimal electricityConsumption;
        private BigDecimal waterConsumption;
        private BigDecimal electricityAmount;
        private BigDecimal waterAmount;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UtilityReportDto {
        private UtilityType utilityType;
        private Integer billingYear;
        private Integer billingMonth;
        private BigDecimal totalElectricityConsumption;
        private BigDecimal totalWaterConsumption;
        private BigDecimal totalElectricityAmount;
        private BigDecimal totalWaterAmount;
        private List<MeterReadingRowDto> apartmentRows;
        private List<FloorConsumptionDto> floorSummaries;
        private List<MonthlyConsumptionDto> monthlyComparison;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AiAnomalyAnalysisResponse {
        private Long readingId;
        private String apartmentCode;
        private UtilityType utilityType;
        private String billingPeriod;
        private BigDecimal currentConsumption;
        private BigDecimal averageConsumption;
        private BigDecimal spikeRatio;
        private String severity;
        private String summary;
        private List<String> possibleCauses;
        private String recommendation;
        private String sourceEngine;
        private String anomalyReason;
    }
}
