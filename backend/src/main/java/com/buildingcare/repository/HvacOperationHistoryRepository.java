package com.buildingcare.repository;

import com.buildingcare.entity.HvacOperationHistory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface HvacOperationHistoryRepository extends JpaRepository<HvacOperationHistory, Long> {
    Page<HvacOperationHistory> findBySimulationIdOrderByCreatedAtDesc(Long simulationId, Pageable pageable);

    List<HvacOperationHistory> findTop20BySimulationIdOrderByCreatedAtDesc(Long simulationId);
}
