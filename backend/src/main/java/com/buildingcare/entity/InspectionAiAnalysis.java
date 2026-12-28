package com.buildingcare.entity;

import com.buildingcare.entity.enums.InspectionRiskLevel;
import com.buildingcare.entity.enums.InspectionSuggestedDecision;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "inspection_ai_analyses",
        indexes = {
                @Index(name = "idx_insp_ai_req_round", columnList = "inspection_request_id, round_number")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InspectionAiAnalysis {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "inspection_request_id", nullable = false)
    private InspectionRequest inspectionRequest;

    @Column(name = "round_number", nullable = false)
    private int roundNumber;

    @Column(name = "overall_assessment", nullable = false, columnDefinition = "TEXT")
    private String overallAssessment;

    @Column(name = "completion_percentage", nullable = false)
    private int completionPercentage;

    @Column(name = "passed_items_json", columnDefinition = "TEXT")
    private String passedItemsJson;

    @Column(name = "failed_items_json", columnDefinition = "TEXT")
    private String failedItemsJson;

    @Column(name = "missing_evidence_json", columnDefinition = "TEXT")
    private String missingEvidenceJson;

    @Enumerated(EnumType.STRING)
    @Column(name = "risk_level", nullable = false, length = 20)
    private InspectionRiskLevel riskLevel;

    @Column(name = "issues_json", columnDefinition = "TEXT")
    private String issuesJson;

    @Column(name = "recommendations_json", columnDefinition = "TEXT")
    private String recommendationsJson;

    @Enumerated(EnumType.STRING)
    @Column(name = "suggested_decision", nullable = false, length = 30)
    private InspectionSuggestedDecision suggestedDecision;

    @Column(nullable = false, length = 1000)
    private String summary;

    @Column(name = "ai_generated", nullable = false)
    @Builder.Default
    private boolean aiGenerated = false;

    @Column(name = "model_name", length = 80)
    private String modelName;

    @Column(name = "fallback_reason", length = 500)
    private String fallbackReason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }
}
