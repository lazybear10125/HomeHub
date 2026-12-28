package com.buildingcare.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "work_order_participants",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_wo_participant_complaint_tech", columnNames = {"complaint_id", "technician_id"})
        },
        indexes = {
                @Index(name = "idx_wo_part_tech_active", columnList = "technician_id, active"),
                @Index(name = "idx_wo_part_complaint", columnList = "complaint_id")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WorkOrderParticipant {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "complaint_id", nullable = false)
    private Complaint complaint;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "technician_id", nullable = false)
    private User technician;

    @Column(name = "is_primary", nullable = false)
    @Builder.Default
    private boolean primaryAssignee = false;

    @Column(nullable = false)
    @Builder.Default
    private boolean active = true;

    @Column(name = "initial_condition", length = 500)
    private String initialCondition;

    @Column(name = "repair_log", length = 1000)
    private String repairLog;

    @Column(name = "materials_used", length = 500)
    private String materialsUsed;

    @Column(name = "before_image_url", length = 500)
    private String beforeImageUrl;

    @Column(name = "after_image_url", length = 500)
    private String afterImageUrl;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "assigned_by_user_id", nullable = false)
    private User assignedBy;

    @Column(name = "assigned_at", nullable = false, updatable = false)
    private LocalDateTime assignedAt;

    @PrePersist
    protected void onCreate() {
        if (this.assignedAt == null) {
            this.assignedAt = LocalDateTime.now();
        }
    }
}
