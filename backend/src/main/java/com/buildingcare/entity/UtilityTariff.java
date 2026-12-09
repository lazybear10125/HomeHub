package com.buildingcare.entity;

import com.buildingcare.entity.enums.TariffPricingMethod;
import com.buildingcare.entity.enums.UtilityType;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(
    name = "utility_tariffs",
    indexes = {
        @Index(name = "idx_utility_tariffs_type_active_eff", columnList = "utility_type, active, effective_from")
    }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UtilityTariff {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 50)
    private String code;

    @Column(nullable = false, length = 150)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "utility_type", nullable = false, length = 20)
    private UtilityType utilityType;

    @Enumerated(EnumType.STRING)
    @Column(name = "pricing_method", nullable = false, length = 20)
    private TariffPricingMethod pricingMethod;

    @Column(name = "fixed_unit_price", precision = 15, scale = 2)
    private BigDecimal fixedUnitPrice;

    @Column(name = "vat_percent", nullable = false, precision = 5, scale = 2)
    @Builder.Default
    private BigDecimal vatPercent = BigDecimal.ZERO;

    @Column(name = "surcharge_percent", nullable = false, precision = 5, scale = 2)
    @Builder.Default
    private BigDecimal surchargePercent = BigDecimal.ZERO;

    @Column(name = "surcharge_fixed", nullable = false, precision = 15, scale = 2)
    @Builder.Default
    private BigDecimal surchargeFixed = BigDecimal.ZERO;

    @Column(name = "effective_from", nullable = false)
    private LocalDate effectiveFrom;

    @Column(name = "effective_to")
    private LocalDate effectiveTo;

    @Column(nullable = false)
    @Builder.Default
    private boolean active = true;

    @Column(length = 500)
    private String description;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by_user_id")
    private User createdBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "updated_by_user_id")
    private User updatedBy;

    @OneToMany(mappedBy = "tariff", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("tierOrder ASC")
    @Builder.Default
    private List<UtilityTariffTier> tiers = new ArrayList<>();

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
        if (this.vatPercent == null) this.vatPercent = BigDecimal.ZERO;
        if (this.surchargePercent == null) this.surchargePercent = BigDecimal.ZERO;
        if (this.surchargeFixed == null) this.surchargeFixed = BigDecimal.ZERO;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
