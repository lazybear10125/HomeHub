package com.buildingcare.repository;

import com.buildingcare.entity.HvacSensorData;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface HvacSensorDataRepository extends JpaRepository<HvacSensorData, Long> {

    Optional<HvacSensorData> findTopBySimulationIdAndEquipmentIsNullOrderByRecordedAtDesc(Long simulationId);

    Optional<HvacSensorData> findTopBySimulationIdOrderByRecordedAtDesc(Long simulationId);

    Optional<HvacSensorData> findTopByEquipmentIdOrderByRecordedAtDesc(Long equipmentId);

    List<HvacSensorData> findBySimulationIdAndEquipmentIsNullOrderByRecordedAtDesc(Long simulationId, Pageable pageable);

    List<HvacSensorData> findTop500BySimulationIdAndEquipmentIsNullOrderByRecordedAtDesc(Long simulationId);

    List<HvacSensorData> findBySimulationIdAndEquipmentIsNullAndRecordedAtBetweenOrderByRecordedAtAsc(
            Long simulationId, LocalDateTime from, LocalDateTime to);

    List<HvacSensorData> findByEquipmentIdOrderByRecordedAtDesc(Long equipmentId, Pageable pageable);

    @Modifying
    @Query("DELETE FROM HvacSensorData s WHERE s.simulation.id = :simId AND s.recordedAt < :cutoff")
    int deleteOlderThan(@Param("simId") Long simId, @Param("cutoff") LocalDateTime cutoff);

    long countByEquipmentId(Long equipmentId);
}
