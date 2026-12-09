package com.buildingcare.entity;

import com.buildingcare.entity.enums.CalculationMethod;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

@Entity
@Table(name = "invoice_items")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InvoiceItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "invoice_id", nullable = false)
    private Invoice invoice;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "fee_type_id", nullable = false)
    private FeeType feeType;

    @Column(name = "fee_name_snapshot", nullable = false, length = 120)
    private String feeNameSnapshot;

    @Column(name = "unit_snapshot", nullable = false, length = 40)
    private String unitSnapshot;

    @Enumerated(EnumType.STRING)
    @Column(name = "calculation_method_snapshot", nullable = false, length = 30)
    private CalculationMethod calculationMethodSnapshot;

    @Column(nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal quantity = BigDecimal.ONE;

    @Column(name = "unit_price_snapshot", nullable = false, precision = 15, scale = 2)
    private BigDecimal unitPriceSnapshot;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal amount;

    @Column(length = 255)
    private String note;

    @Column(name = "calculation_detail_json", columnDefinition = "TEXT")
    private String calculationDetailJson;
}
