package com.buildingcare.entity;

import com.buildingcare.entity.enums.TechnicianShift;
import com.buildingcare.entity.enums.TechnicianSpecialty;
import com.buildingcare.entity.enums.TechnicianWorkStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "technician_profiles",
        indexes = {
                @Index(name = "idx_tech_prof_specialty", columnList = "primary_specialty"),
                @Index(name = "idx_tech_prof_status", columnList = "work_status")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TechnicianProfile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Column(name = "employee_code", nullable = false, unique = true, length = 30)
    private String employeeCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "primary_specialty", nullable = false, length = 40)
    @Builder.Default
    private TechnicianSpecialty primarySpecialty = TechnicianSpecialty.GENERAL_MAINTENANCE;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "team_id")
    private TechnicianTeam team;

    @Column(name = "skills_csv", length = 500)
    private String skillsCsv;

    @Enumerated(EnumType.STRING)
    @Column(name = "work_status", nullable = false, length = 25)
    @Builder.Default
    private TechnicianWorkStatus workStatus = TechnicianWorkStatus.AVAILABLE;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 25)
    @Builder.Default
    private TechnicianShift shift = TechnicianShift.FULL_DAY;

    @Column(name = "max_concurrent_tasks", nullable = false)
    @Builder.Default
    private int maxConcurrentTasks = 5;

    @Column(length = 500)
    private String note;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
        if (this.primarySpecialty == null) this.primarySpecialty = TechnicianSpecialty.GENERAL_MAINTENANCE;
        if (this.workStatus == null) this.workStatus = TechnicianWorkStatus.AVAILABLE;
        if (this.shift == null) this.shift = TechnicianShift.FULL_DAY;
        if (this.maxConcurrentTasks < 1) this.maxConcurrentTasks = 5;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
