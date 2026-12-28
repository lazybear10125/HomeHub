package com.buildingcare.repository;

import com.buildingcare.entity.InspectionAiAnalysis;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface InspectionAiAnalysisRepository extends JpaRepository<InspectionAiAnalysis, Long> {
    List<InspectionAiAnalysis> findByInspectionRequestIdOrderByRoundNumberDescCreatedAtDesc(Long inspectionRequestId);
    Optional<InspectionAiAnalysis> findTopByInspectionRequestIdOrderByRoundNumberDescCreatedAtDesc(Long inspectionRequestId);
}
