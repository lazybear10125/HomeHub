package com.buildingcare.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "hvac_operation_history",
        indexes = {
                @Index(name = "idx_hvac_op_sim_created", columnList = "simulation_id, created_at")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HvacOperationHistory {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "simulation_id", nullable = false)
    private HvacSimulation simulation;

    @Column(name = "configuration_snapshot", columnDefinition = "TEXT")
    private String configurationSnapshot;

    @Column(name = "decision_source", nullable = false, length = 40)
    private String decisionSource; // MANUAL, AI_ASSISTED, AI_AUTOMATIC, SCHEDULE, SAFETY_GUARD

    @Column(columnDefinition = "TEXT")
    private String explanation;

    @Column(name = "actor_username", length = 60)
    private String actorUsername;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
    }
}
