package com.buildingcare.entity;

import com.buildingcare.entity.enums.HvacAnomalySeverity;
import com.buildingcare.entity.enums.HvacAnomalyStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "hvac_anomalies",
        indexes = {
                @Index(name = "idx_hvac_anom_sim_status", columnList = "simulation_id, status, detected_at")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HvacAnomaly {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "equipment_id")
    private HvacEquipment equipment;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "simulation_id", nullable = false)
    private HvacSimulation simulation;

    @Column(name = "anomaly_type", nullable = false, length = 50)
    private String anomalyType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private HvacAnomalySeverity severity;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String description;

    @Column(columnDefinition = "TEXT")
    private String recommendation;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private HvacAnomalyStatus status = HvacAnomalyStatus.OPEN;

    @Column(name = "detected_at", nullable = false)
    private LocalDateTime detectedAt;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    @PrePersist
    protected void onCreate() {
        if (this.detectedAt == null) {
            this.detectedAt = LocalDateTime.now();
        }
        if (this.status == null) {
            this.status = HvacAnomalyStatus.OPEN;
        }
    }
}
