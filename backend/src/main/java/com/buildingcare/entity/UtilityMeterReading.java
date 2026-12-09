package com.buildingcare.entity;

import com.buildingcare.entity.enums.UtilityReadingStatus;
import com.buildingcare.entity.enums.UtilityType;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
    name = "utility_meter_readings",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_utility_readings_apt_type_period",
            columnNames = {"apartment_id", "utility_type", "billing_year", "billing_month"}
        )
    },
    indexes = {
        @Index(name = "idx_utility_period_type", columnList = "billing_year, billing_month, utility_type"),
        @Index(name = "idx_utility_status_period", columnList = "status, billing_year, billing_month")
    }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UtilityMeterReading {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "apartment_id", nullable = false)
    private Apartment apartment;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "period_id")
    private UtilityBillingPeriod period;

    @Enumerated(EnumType.STRING)
    @Column(name = "utility_type", nullable = false, length = 20)
    private UtilityType utilityType;

    @Column(name = "billing_month", nullable = false)
    private Integer billingMonth;

    @Column(name = "billing_year", nullable = false)
    private Integer billingYear;

    @Column(name = "previous_index", nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal previousIndex = BigDecimal.ZERO;

    @Column(name = "current_index", precision = 12, scale = 2)
    private BigDecimal currentIndex;

    @Column(nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal consumption = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    @Builder.Default
    private UtilityReadingStatus status = UtilityReadingStatus.CONFIRMED;

    @Column(length = 255)
    private String note;

    @Column(name = "meter_image_url", length = 500)
    private String meterImageUrl;

    @Column(name = "ai_detected_index", precision = 12, scale = 2)
    private BigDecimal aiDetectedIndex;

    @Enumerated(EnumType.STRING)
    @Column(name = "ai_detected_utility_type", length = 20)
    private UtilityType aiDetectedUtilityType;

    @Column(name = "ai_confidence", precision = 5, scale = 4)
    private BigDecimal aiConfidence;

    @Column(name = "ai_model", length = 80)
    private String aiModel;

    @Column(name = "ai_method", length = 50)
    private String aiMethod;

    @Column(name = "ai_detected_at")
    private LocalDateTime aiDetectedAt;

    @Column(name = "ai_image_quality", length = 40)
    private String aiImageQuality;

    @Column(name = "ai_raw_note", length = 500)
    private String aiRawNote;

    @Column(name = "anomaly_flag", nullable = false)
    @Builder.Default
    private boolean anomalyFlag = false;

    @Column(name = "anomaly_reason", length = 300)
    private String anomalyReason;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recorded_by_user_id")
    private User recordedBy;

    @Column(name = "recorded_at")
    private LocalDateTime recordedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "confirmed_by_user_id")
    private User confirmedBy;

    @Column(name = "confirmed_at")
    private LocalDateTime confirmedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_technician_id")
    private User assignedTechnician;

    @Column(name = "tariff_id")
    private Long tariffId;

    @Column(name = "tariff_code_snapshot", length = 50)
    private String tariffCodeSnapshot;

    @Column(name = "tariff_breakdown_json", columnDefinition = "TEXT")
    private String tariffBreakdownJson;

    @Column(name = "calculated_subtotal", precision = 15, scale = 2)
    private BigDecimal calculatedSubtotal;

    @Column(name = "calculated_vat_amount", precision = 15, scale = 2)
    private BigDecimal calculatedVatAmount;

    @Column(name = "calculated_surcharge_amount", precision = 15, scale = 2)
    private BigDecimal calculatedSurchargeAmount;

    @Column(name = "calculated_total_amount", precision = 15, scale = 2)
    private BigDecimal calculatedTotalAmount;

    @Column(name = "billed_invoice_id")
    private Long billedInvoiceId;

    @Column(name = "billed_at")
    private LocalDateTime billedAt;

    @PrePersist
    @PreUpdate
    protected void onSave() {
        if (this.previousIndex == null) {
            this.previousIndex = BigDecimal.ZERO;
        }
        if (this.status == null) {
            this.status = this.currentIndex != null ? UtilityReadingStatus.CONFIRMED : UtilityReadingStatus.NOT_RECORDED;
        }
        if (this.currentIndex != null) {
            this.consumption = this.currentIndex.subtract(this.previousIndex);
            if (this.recordedAt == null) {
                this.recordedAt = LocalDateTime.now();
            }
        } else {
            this.consumption = BigDecimal.ZERO;
        }
    }
}
