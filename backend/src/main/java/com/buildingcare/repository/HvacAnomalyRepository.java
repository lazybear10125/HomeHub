package com.buildingcare.repository;

import com.buildingcare.entity.HvacAnomaly;
import com.buildingcare.entity.enums.HvacAnomalyStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface HvacAnomalyRepository extends JpaRepository<HvacAnomaly, Long> {
    Page<HvacAnomaly> findBySimulationIdOrderByDetectedAtDesc(Long simulationId, Pageable pageable);

    List<HvacAnomaly> findBySimulationIdAndStatusOrderByDetectedAtDesc(Long simulationId, HvacAnomalyStatus status);

    boolean existsBySimulationIdAndAnomalyTypeAndStatus(Long simulationId, String anomalyType, HvacAnomalyStatus status);

    boolean existsByEquipmentIdAndAnomalyTypeAndStatus(Long equipmentId, String anomalyType, HvacAnomalyStatus status);
}
