package com.buildingcare.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "google_sheets_conflicts")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GoogleSheetsConflict {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "module_name", nullable = false, length = 40)
    private String moduleName;

    @Column(name = "entity_id", nullable = false)
    private Long entityId;

    @Column(name = "stable_key", nullable = false, length = 80)
    private String stableKey;

    @Column(name = "sheet_name", nullable = false, length = 80)
    private String sheetName;

    @Column(name = "local_snapshot_json", columnDefinition = "TEXT")
    private String localSnapshotJson;

    @Column(name = "remote_snapshot_json", columnDefinition = "TEXT")
    private String remoteSnapshotJson;

    @Column(name = "local_version")
    private Long localVersion;

    @Column(name = "remote_version")
    private Long remoteVersion;

    @Column(nullable = false, length = 35)
    @Builder.Default
    private String status = "OPEN";

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "resolved_by_user_id")
    private User resolvedBy;

    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;

    @Column(name = "resolution_note", length = 500)
    private String resolutionNote;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (this.createdAt == null) {
            this.createdAt = LocalDateTime.now();
        }
        if (this.status == null) {
            this.status = "OPEN";
        }
    }
}
