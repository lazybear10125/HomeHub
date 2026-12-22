package com.buildingcare.repository;

import com.buildingcare.entity.HvacOperatingSchedule;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface HvacOperatingScheduleRepository extends JpaRepository<HvacOperatingSchedule, Long> {
    List<HvacOperatingSchedule> findBySimulationIdOrderByStartTimeAscIdAsc(Long simulationId);

    List<HvacOperatingSchedule> findBySimulationIdAndEnabledTrueOrderByStartTimeAsc(Long simulationId);
}
