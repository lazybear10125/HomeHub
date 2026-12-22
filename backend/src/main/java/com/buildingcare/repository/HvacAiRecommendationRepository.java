package com.buildingcare.repository;

import com.buildingcare.entity.HvacAiRecommendation;
import com.buildingcare.entity.enums.HvacRecommendationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface HvacAiRecommendationRepository extends JpaRepository<HvacAiRecommendation, Long> {
    Optional<HvacAiRecommendation> findTopBySimulationIdOrderByCreatedAtDesc(Long simulationId);

    List<HvacAiRecommendation> findTop20BySimulationIdOrderByCreatedAtDesc(Long simulationId);

    Page<HvacAiRecommendation> findBySimulationIdOrderByCreatedAtDesc(Long simulationId, Pageable pageable);

    List<HvacAiRecommendation> findBySimulationIdAndStatus(Long simulationId, HvacRecommendationStatus status);
}
