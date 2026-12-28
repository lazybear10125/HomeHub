package com.buildingcare.dto.finance;

import com.buildingcare.entity.enums.*;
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

public final class FinanceDtos {
    private FinanceDtos() {}

    @Data
    public static class FeeTypeRequest {
        @NotBlank(message = "Mã phí không được để trống")
        @Size(max = 40)
        private String code;

        @NotBlank(message = "Tên loại phí không được để trống")
        @Size(max = 120)
        private String name;

        @NotBlank(message = "Đơn vị tính không được để trống")
        @Size(max = 40)
        private String unit;

        @NotNull(message = "Phương pháp tính không được để trống")
        private CalculationMethod calculationMethod;

        @NotNull(message = "Đơn giá mặc định không được để trống")
        @DecimalMin(value = "0.0", message = "Đơn giá không được âm")
        private BigDecimal defaultUnitPrice;

        @NotNull(message = "Nhóm phí không được để trống")
        private FeeCategory category;

        private Boolean active;
        private String description;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class FeeTypeResponse {
        private Long id;
        private String code;
        private String name;
        private String unit;
        private CalculationMethod calculationMethod;
        private BigDecimal defaultUnitPrice;
        private FeeCategory category;
        private boolean active;
        private String description;
    }

    @Data
    public static class InvoiceItemInput {
        private Long id;

        @NotNull(message = "Loại phí không được để trống")
        private Long feeTypeId;

        @DecimalMin(value = "0.0", message = "Số lượng không hợp lệ")
        private BigDecimal quantity;

        @DecimalMin(value = "0.0", message = "Đơn giá không hợp lệ")
        private BigDecimal customUnitPrice;

        private String note;
    }

    @Data
    public static class CreateInvoiceRequest {
        @NotNull(message = "Căn hộ không được để trống")
        private Long apartmentId;

        @NotNull
        @Min(1)
        @Max(12)
        private Integer billingMonth;

        @NotNull
        @Min(2020)
        @Max(2100)
        private Integer billingYear;

        private LocalDate dueDate;
        private String note;

        @Valid
        private List<InvoiceItemInput> items;
    }

    @Data
    public static class GenerateBatchInvoiceRequest {
        @NotNull
        @Min(1)
        @Max(12)
        private Integer billingMonth;

        @NotNull
        @Min(2020)
        @Max(2100)
        private Integer billingYear;

        private LocalDate dueDate;
        private boolean includeAutoFees = true;
        private List<Long> feeTypeIds;
        private String note;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class InvoiceItemDto {
        private Long id;
        private Long feeTypeId;
        private String feeName;
        private String unit;
        private CalculationMethod calculationMethod;
        private BigDecimal quantity;
        private BigDecimal unitPrice;
        private BigDecimal amount;
        private String note;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PaymentAccountDto {
        private Long id;
        private String bankName;
        private String bankCode;
        private String accountNumber;
        private String accountHolder;
        private String qrTemplateUrl;
        private boolean active;
    }

    @Data
    public static class PaymentAccountRequest {
        private String bankName;
        private String bankCode;
        @NotBlank(message = "Số tài khoản không được để trống")
        private String accountNumber;
        private String accountHolder;
        private String qrTemplateUrl;
        private Boolean active;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class InvoiceResponse {
        private Long id;
        private String invoiceCode;
        private Long apartmentId;
        private String apartmentCode;
        private String buildingName;
        private String buildingAddress;
        private String buildingPhone;
        private String buildingLogoUrl;
        private String apartmentNumber;
        private Integer floorNumber;
        private String floorName;
        private String payerName;
        private String payerPhone;
        private Integer billingMonth;
        private Integer billingYear;
        private LocalDate dueDate;
        private BigDecimal totalAmount;
        private BigDecimal paidAmount;
        private BigDecimal remainingAmount;
        private InvoiceStatus status;
        private String note;
        private String transferContent;
        private String createdByName;
        private LocalDateTime createdAt;
        private LocalDateTime updatedAt;
        private List<InvoiceItemDto> items;
        private List<PaymentResponse> payments;
        private PaymentAccountDto paymentAccount;
    }

    @Data
    public static class UpdateInvoiceRequest {
        private LocalDate dueDate;
        @Size(max = 500)
        private String note;
        @Valid
        private List<InvoiceItemInput> items;
    }

    @Data
    public static class CancelInvoiceRequest {
        @NotBlank(message = "Vui lòng nhập lý do hủy hóa đơn")
        @Size(max = 500)
        private String reason;
    }

    @Data
    public static class CreatePaymentRequest {
        @NotNull(message = "Hóa đơn không được để trống")
        private Long invoiceId;

        @NotNull(message = "Số tiền không được để trống")
        @DecimalMin(value = "0.01", message = "Số tiền thanh toán phải lớn hơn 0")
        private BigDecimal amount;

        @NotNull(message = "Phương thức thanh toán không được để trống")
        private PaymentMethod paymentMethod;

        @Size(max = 100)
        private String transactionReference;

        @Size(max = 200)
        private String transferContent;

        private String proofImageUrl;
        private String note;
        private boolean autoConfirm;
    }

    @Data
    public static class RejectPaymentRequest {
        @NotBlank(message = "Lý do từ chối không được để trống")
        @Size(max = 500)
        private String reason;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PaymentResponse {
        private Long id;
        private String paymentCode;
        private Long invoiceId;
        private String invoiceCode;
        private Long apartmentId;
        private String apartmentCode;
        private BigDecimal amount;
        private PaymentMethod paymentMethod;
        private PaymentStatus status;
        private String transactionReference;
        private String transferContent;
        private String proofImageUrl;
        private String note;
        private String rejectionReason;
        private String recordedByName;
        private String confirmedByName;
        private LocalDateTime paidAt;
        private LocalDateTime confirmedAt;
        private LocalDateTime createdAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class BatchInvoiceResultDto {
        private int createdCount;
        private int skippedCount;
        private List<String> createdCodes;
        private List<String> skippedApartments;
    }
}
