package com.buildingcare.entity;

import com.buildingcare.entity.enums.HvacOperatingMode;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalTime;

@Entity
@Table(name = "hvac_operating_schedules")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HvacOperatingSchedule {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "simulation_id", nullable = false)
    private HvacSimulation simulation;

    @Column(name = "schedule_name", nullable = false, length = 120)
    private String scheduleName;

    @Column(name = "day_of_week", nullable = false, length = 20)
    private String dayOfWeek; // MON, TUE, WED, THU, FRI, SAT, SUN, ALL, WEEKDAYS, WEEKENDS

    @Column(name = "start_time", nullable = false)
    private LocalTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalTime endTime;

    @Enumerated(EnumType.STRING)
    @Column(name = "operating_mode", nullable = false, length = 20)
    private HvacOperatingMode operatingMode;

    @Column(name = "target_temperature", nullable = false, precision = 5, scale = 2)
    private BigDecimal targetTemperature;

    @Column(name = "holiday_only", nullable = false)
    @Builder.Default
    private boolean holiday = false;

    @Column(nullable = false)
    @Builder.Default
    private boolean enabled = true;
}
