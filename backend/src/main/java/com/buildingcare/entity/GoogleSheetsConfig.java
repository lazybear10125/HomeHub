package com.buildingcare.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "google_sheets_config")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GoogleSheetsConfig {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    @Builder.Default
    private boolean enabled = false;

    @Column(nullable = false)
    @Builder.Default
    private boolean paused = false;

    @Column(name = "spreadsheet_id", length = 180)
    private String spreadsheetId;

    @Column(name = "spreadsheet_name", length = 200)
    @Builder.Default
    private String spreadsheetName = "HOMEHUB - BUILDING MANAGEMENT";

    @Column(name = "sync_mode", nullable = false, length = 20)
    @Builder.Default
    private String syncMode = "MANUAL";

    @Column(name = "sync_interval_seconds", nullable = false)
    @Builder.Default
    private int syncIntervalSeconds = 300;

    @Column(name = "enabled_modules", length = 1000)
    private String enabledModules;

    @Column(name = "last_sync_at")
    private LocalDateTime lastSyncAt;

    @Column(name = "last_cursor", length = 120)
    private String lastCursor;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "updated_by_user_id")
    private User updatedBy;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    @PreUpdate
    protected void onSave() {
        this.updatedAt = LocalDateTime.now();
    }
}
