package com.buildingcare.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

@Entity
@Table(name = "utility_tariff_tiers")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UtilityTariffTier {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tariff_id", nullable = false)
    private UtilityTariff tariff;

    @Column(name = "tier_order", nullable = false)
    private Integer tierOrder;

    @Column(length = 80)
    private String label;

    @Column(name = "min_units", nullable = false, precision = 12, scale = 2)
    private BigDecimal minUnits;

    @Column(name = "max_units", precision = 12, scale = 2)
    private BigDecimal maxUnits;

    @Column(name = "unit_price", nullable = false, precision = 15, scale = 2)
    private BigDecimal unitPrice;
}
