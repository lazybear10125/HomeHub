package com.buildingcare.entity;

import com.buildingcare.entity.enums.HvacLevel;
import com.buildingcare.entity.enums.HvacOperatingMode;
import com.buildingcare.entity.enums.HvacRecommendationStatus;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "hvac_ai_recommendations",
        indexes = {
                @Index(name = "idx_hvac_rec_sim_created", columnList = "simulation_id, created_at")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HvacAiRecommendation {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "simulation_id", nullable = false)
    private HvacSimulation simulation;

    @Column(name = "recommendation_type", nullable = false, length = 40)
    @Builder.Default
    private String recommendationType = "OPTIMIZATION";

    @Column(name = "source_engine", nullable = false, length = 30)
    @Builder.Default
    private String sourceEngine = "GEMINI";

    @Column(name = "input_snapshot", columnDefinition = "TEXT")
    private String inputSnapshot;

    @Column(name = "proposed_configuration", columnDefinition = "TEXT")
    private String proposedConfiguration;

    @Enumerated(EnumType.STRING)
    @Column(name = "recommended_mode", length = 20)
    private HvacOperatingMode recommendedMode;

    @Column(name = "target_temperature", precision = 5, scale = 2)
    private BigDecimal targetTemperature;

    @Enumerated(EnumType.STRING)
    @Column(name = "fan_level", length = 20)
    private HvacLevel fanLevel;

    @Enumerated(EnumType.STRING)
    @Column(name = "ventilation_level", length = 20)
    private HvacLevel ventilationLevel;

    @Column(name = "estimated_energy_consumption", precision = 10, scale = 2)
    private BigDecimal estimatedEnergyConsumption;

    @Column(name = "optimization_objective", length = 80)
    private String optimizationObjective;

    @Column(columnDefinition = "TEXT")
    private String explanation;

    @Column(precision = 4, scale = 2)
    private BigDecimal confidence;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private HvacRecommendationStatus status = HvacRecommendationStatus.PENDING;

    @Column(name = "safety_note", length = 500)
    private String safetyNote;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "applied_at")
    private LocalDateTime appliedAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
    }
}
