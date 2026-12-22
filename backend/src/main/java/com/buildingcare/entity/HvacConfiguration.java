package com.buildingcare.entity;

import com.buildingcare.entity.enums.HvacControlMode;
import com.buildingcare.entity.enums.HvacLevel;
import com.buildingcare.entity.enums.HvacOperatingMode;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "hvac_configurations")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HvacConfiguration {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "simulation_id", nullable = false)
    private HvacSimulation simulation;

    @Enumerated(EnumType.STRING)
    @Column(name = "operating_mode", nullable = false, length = 20)
    @Builder.Default
    private HvacOperatingMode operatingMode = HvacOperatingMode.COOLING;

    @Column(name = "target_temperature", nullable = false, precision = 5, scale = 2)
    @Builder.Default
    private BigDecimal targetTemperature = new BigDecimal("24.00");

    @Enumerated(EnumType.STRING)
    @Column(name = "fan_level", nullable = false, length = 20)
    @Builder.Default
    private HvacLevel fanLevel = HvacLevel.MEDIUM;

    @Enumerated(EnumType.STRING)
    @Column(name = "ventilation_level", nullable = false, length = 20)
    @Builder.Default
    private HvacLevel ventilationLevel = HvacLevel.MEDIUM;

    @Column(name = "operating_schedule", length = 200)
    @Builder.Default
    private String operatingSchedule = "07:30 - 22:00";

    @Enumerated(EnumType.STRING)
    @Column(name = "control_mode", nullable = false, length = 20)
    @Builder.Default
    private HvacControlMode controlMode = HvacControlMode.AI_ASSISTED;

    // Safety Rules configurable bounds
    @Column(name = "min_target_temp", nullable = false, precision = 5, scale = 2)
    @Builder.Default
    private BigDecimal minTargetTemp = new BigDecimal("20.00");

    @Column(name = "max_target_temp", nullable = false, precision = 5, scale = 2)
    @Builder.Default
    private BigDecimal maxTargetTemp = new BigDecimal("28.00");

    @Column(name = "max_humidity", nullable = false, precision = 5, scale = 2)
    @Builder.Default
    private BigDecimal maxHumidity = new BigDecimal("70.00");

    @Column(name = "max_co2", nullable = false)
    @Builder.Default
    private Integer maxCo2 = 1000;

    @Enumerated(EnumType.STRING)
    @Column(name = "max_fan_level", nullable = false, length = 20)
    @Builder.Default
    private HvacLevel maxFanLevel = HvacLevel.HIGH;

    @Column(name = "allowed_operating_modes", nullable = false, length = 120)
    @Builder.Default
    private String allowedOperatingModes = "COOLING,HEATING,AUTO,FAN_ONLY,OFF";

    @Column(name = "allowed_start_hour", nullable = false, length = 5)
    @Builder.Default
    private String allowedStartHour = "06:00";

    @Column(name = "allowed_end_hour", nullable = false, length = 5)
    @Builder.Default
    private String allowedEndHour = "23:00";

    @Column(name = "max_energy_consumption", nullable = false, precision = 10, scale = 2)
    @Builder.Default
    private BigDecimal maxEnergyConsumption = new BigDecimal("350.00");

    @Column(name = "ai_decision_interval_seconds", nullable = false)
    @Builder.Default
    private Integer aiDecisionIntervalSeconds = 30;

    @Column(name = "sensor_retention_hours", nullable = false)
    @Builder.Default
    private Integer sensorRetentionHours = 72;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    @PreUpdate
    protected void onSave() {
        this.updatedAt = LocalDateTime.now();
    }
}
