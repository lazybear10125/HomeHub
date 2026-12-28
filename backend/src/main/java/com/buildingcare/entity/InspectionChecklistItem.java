package com.buildingcare.entity;

import com.buildingcare.entity.enums.ChecklistItemResult;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "inspection_checklist_items",
        indexes = {
                @Index(name = "idx_insp_chk_req", columnList = "inspection_request_id, item_order")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InspectionChecklistItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "inspection_request_id", nullable = false)
    private InspectionRequest inspectionRequest;

    @Column(name = "item_order", nullable = false)
    private int itemOrder;

    @Column(name = "criteria_name", nullable = false, length = 250)
    private String criteriaName;

    @Column(name = "requirement_description", nullable = false, length = 1000)
    private String requirementDescription;

    @Column(nullable = false)
    @Builder.Default
    private boolean mandatory = true;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 25)
    @Builder.Default
    private ChecklistItemResult result = ChecklistItemResult.PENDING;

    @Column(length = 1000)
    private String note;

    @Column(name = "evidence_image_url", length = 500)
    private String evidenceImageUrl;

    @Column(name = "remediation_suggestion", length = 500)
    private String remediationSuggestion;

    @Column(name = "ai_generated", nullable = false)
    @Builder.Default
    private boolean aiGenerated = false;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    @PreUpdate
    protected void onSave() {
        this.updatedAt = LocalDateTime.now();
        if (this.result == null) {
            this.result = ChecklistItemResult.PENDING;
        }
    }
}
