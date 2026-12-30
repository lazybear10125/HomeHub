package com.buildingcare.entity;

import com.buildingcare.entity.enums.InspectionSuggestedDecision;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "acceptance_records",
        indexes = {
                @Index(name = "idx_acc_rec_req_round", columnList = "inspection_request_id, round_number")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AcceptanceRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "inspection_request_id", nullable = false)
    private InspectionRequest inspectionRequest;

    @Column(name = "record_code", nullable = false, unique = true, length = 50)
    private String recordCode;

    @Column(name = "round_number", nullable = false)
    private int roundNumber;

    @Column(nullable = false, length = 250)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(name = "ai_overall_comment", columnDefinition = "TEXT")
    private String aiOverallComment;

    @Column(name = "ai_recommendations", columnDefinition = "TEXT")
    private String aiRecommendations;

    @Enumerated(EnumType.STRING)
    @Column(name = "ai_suggested_decision", length = 30)
    private InspectionSuggestedDecision aiSuggestedDecision;

    @Column(nullable = false, length = 25)
    @Builder.Default
    private String decision = "DRAFT"; // DRAFT, APPROVED, REJECTED, NEEDS_REWORK

    @Column(name = "manager_note", length = 1000)
    private String managerNote;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "prepared_by_user_id", nullable = false)
    private User preparedBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "approved_by_user_id")
    private User approvedBy;

    @Column(name = "approved_at")
    private LocalDateTime approvedAt;

    @Version
    @Builder.Default
    private Long version = 0L;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
