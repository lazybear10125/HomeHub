package com.buildingcare.entity;

import com.buildingcare.entity.enums.HvacOperatingMode;
import com.buildingcare.entity.enums.HvacOperatingStatus;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "hvac_sensor_data",
        indexes = {
                @Index(name = "idx_hvac_sensor_sim_time", columnList = "simulation_id, recorded_at"),
                @Index(name = "idx_hvac_sensor_eq_time", columnList = "equipment_id, recorded_at")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HvacSensorData {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "equipment_id")
    private HvacEquipment equipment;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "simulation_id", nullable = false)
    private HvacSimulation simulation;

    @Column(nullable = false, precision = 6, scale = 2)
    private BigDecimal temperature;

    @Column(nullable = false, precision = 6, scale = 2)
    private BigDecimal humidity;

    @Column(nullable = false)
    private Integer co2;

    @Column(nullable = false)
    private Integer occupancy;

    @Column(name = "outdoor_temperature", nullable = false, precision = 6, scale = 2)
    private BigDecimal outdoorTemperature;

    @Column(name = "outdoor_humidity", nullable = false, precision = 6, scale = 2)
    private BigDecimal outdoorHumidity;

    @Column(name = "air_quality_index", nullable = false)
    private Integer airQualityIndex;

    @Column(name = "energy_consumption", nullable = false, precision = 10, scale = 2)
    private BigDecimal energyConsumption;

    @Column(name = "cooling_load", nullable = false, precision = 10, scale = 2)
    private BigDecimal coolingLoad;

    @Column(name = "target_temperature", nullable = false, precision = 6, scale = 2)
    private BigDecimal targetTemperature;

    @Enumerated(EnumType.STRING)
    @Column(name = "operating_mode", nullable = false, length = 20)
    private HvacOperatingMode operatingMode;

    @Enumerated(EnumType.STRING)
    @Column(name = "operating_status", nullable = false, length = 20)
    private HvacOperatingStatus operatingStatus;

    @Column(name = "recorded_at", nullable = false)
    private LocalDateTime recordedAt;

    @PrePersist
    protected void onCreate() {
        if (this.recordedAt == null) {
            this.recordedAt = LocalDateTime.now();
        }
    }
}
