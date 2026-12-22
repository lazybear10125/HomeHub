package com.buildingcare.entity;

import com.buildingcare.entity.enums.HvacScenario;
import com.buildingcare.entity.enums.HvacSimulationStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "hvac_simulations")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HvacSimulation {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    @Builder.Default
    private HvacScenario scenario = HvacScenario.NORMAL_OPERATION;

    @Enumerated(EnumType.STRING)
    @Column(name = "simulation_status", nullable = false, length = 20)
    @Builder.Default
    private HvacSimulationStatus simulationStatus = HvacSimulationStatus.STOPPED;

    @Column(name = "simulation_speed", nullable = false)
    @Builder.Default
    private Integer simulationSpeed = 1;

    @Column(name = "current_sim_time", nullable = false)
    private LocalDateTime currentTime;

    @Column(name = "deterministic_seed")
    @Builder.Default
    private Long deterministicSeed = 2026L;

    @Column(name = "tick_count", nullable = false)
    @Builder.Default
    private Long tickCount = 0L;

    @Column(name = "last_ai_decision_at")
    private LocalDateTime lastAiDecisionAt;

    @Column(name = "ai_degraded", nullable = false)
    @Builder.Default
    private boolean aiDegraded = false;

    @Column(name = "ai_status_message", length = 300)
    private String aiStatusMessage;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
        if (this.currentTime == null) {
            this.currentTime = now;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
