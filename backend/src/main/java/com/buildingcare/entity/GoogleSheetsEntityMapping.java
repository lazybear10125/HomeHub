package com.buildingcare.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "google_sheets_entity_mappings", uniqueConstraints = {
        @UniqueConstraint(name = "uk_gs_mapping_mod_entity", columnNames = {"module_name", "entity_id"})
})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GoogleSheetsEntityMapping {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "module_name", nullable = false, length = 40)
    private String moduleName;

    @Column(name = "entity_id", nullable = false)
    private Long entityId;

    @Column(name = "stable_key", nullable = false, unique = true, length = 80)
    private String stableKey;

    @Column(name = "sheet_name", nullable = false, length = 80)
    private String sheetName;

    @Column(name = "last_synced_version")
    @Builder.Default
    private Long lastSyncedVersion = 0L;

    @Column(name = "last_remote_hash", length = 128)
    private String lastRemoteHash;

    @Column(name = "last_synced_at")
    private LocalDateTime lastSyncedAt;

    @Column(name = "last_sync_source", length = 30)
    @Builder.Default
    private String lastSyncSource = "HOMEHUB";
}
