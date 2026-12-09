package com.buildingcare.dto.integrations;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public final class GoogleSheetsDtos {
    private GoogleSheetsDtos() {}

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ModuleInfoDto {
        private String moduleName;
        private String sheetName;
        private String displayName;
        private boolean readOnlyFromSheet;
        private List<String> allowedExportFields;
        private List<String> editableImportFields;
        private boolean enabled;
        private boolean accessibleForCurrentUser;
        private long mappedRowCount;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class StatusOverviewDto {
        private boolean enabled;
        private boolean paused;
        private boolean credentialsConfigured;
        private boolean connected;
        private String accessStatus; // NO_CREDENTIALS, READY_UNVERIFIED, EDITOR_VERIFIED, PERMISSION_DENIED, NOT_FOUND, ERROR
        private String accessMessage;
        private String connectionMessage;
        private String spreadsheetId;
        private String spreadsheetUrl;
        private String spreadsheetIdSource; // ENV, DB_OVERRIDE, UNCONFIGURED
        private String serviceAccountEmail;
        private String spreadsheetName;
        private String syncMode;
        private int syncIntervalSeconds;
        private List<String> enabledModules;
        private int sheetCount;
        private LocalDateTime lastSyncAt;
        private long totalSyncedRecords;
        private long pendingQueueCount;
        private long failedQueueCount;
        private long errorLogCount;
        private long openConflictCount;
        private List<ModuleInfoDto> modules;
    }

    @Data
    public static class UpdateConfigRequest {
        private boolean enabled;
        private boolean paused;

        @Size(max = 180)
        private String spreadsheetId;

        @Size(max = 200)
        private String spreadsheetName;

        @NotBlank
        private String syncMode; // MANUAL, AUTO, SCHEDULED

        @Min(30)
        @Max(86400)
        private int syncIntervalSeconds = 300;

        private List<String> enabledModules;
    }

    @Data
    public static class TriggerSyncRequest {
        private String moduleName; // null/blank = all accessible modules
        private boolean fullSync = true;
        private String direction = "EXPORT"; // EXPORT, IMPORT, BIDIRECTIONAL
    }

    @Data
    public static class ImportPreviewRequest {
        @NotBlank
        private String moduleName;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ImportDiffRowDto {
        private String stableKey;
        private Long entityId;
        private int sheetRowNumber;
        private String action; // UPDATE, CONFLICT, REJECTED, UNCHANGED
        private String reason;
        private Map<String, Object> beforeValues;
        private Map<String, Object> afterValues;
        private List<String> rejectedFields;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ImportResultDto {
        private String moduleName;
        private String sheetName;
        private int scannedRows;
        private int appliedCount;
        private int conflictCount;
        private int rejectedCount;
        private int unchangedCount;
        private List<ImportDiffRowDto> rows;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ExportResultDto {
        private String moduleName;
        private String sheetName;
        private int syncedCount;
        private int failedCount;
        private int importedCount;
        private int conflictCount;
        private int rejectedCount;
        private String status;
        private String message;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ModuleSheetInspectDto {
        private String moduleName;
        private String sheetName;
        private String displayName;
        private boolean readOnlyFromSheet;
        private boolean existsInSpreadsheet;
        private boolean hasHeaderRow;
        private boolean hasStableKeyColumn;
        private int existingRowCount;
        private int unmappedExistingRowCount;
        private List<String> existingHeaders;
        private List<String> missingHeaders;
        private List<String> extraHeaders;
        private boolean accessibleForCurrentUser;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SpreadsheetInspectDto {
        private String spreadsheetId;
        private String spreadsheetTitle;
        private String spreadsheetUrl;
        private boolean connected;
        private String message;
        private int existingTabCount;
        private int requiredTabCount;
        private int missingTabCount;
        private List<String> extraTabs;
        private List<ModuleSheetInspectDto> modules;
    }

    @Data
    public static class ResolveConflictRequest {
        @NotBlank
        private String resolution; // KEEP_HOMEHUB, APPLY_SHEET, DISMISS

        @Size(max = 500)
        private String note;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ConflictDto {
        private Long id;
        private String moduleName;
        private Long entityId;
        private String stableKey;
        private String sheetName;
        private String localSnapshotJson;
        private String remoteSnapshotJson;
        private Long localVersion;
        private Long remoteVersion;
        private String status;
        private String resolvedByName;
        private LocalDateTime resolvedAt;
        private String resolutionNote;
        private LocalDateTime createdAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SyncLogDto {
        private Long id;
        private String moduleName;
        private String sheetName;
        private String direction;
        private String syncMode;
        private int successCount;
        private int failedCount;
        private String status;
        private String errorMessage;
        private String actorUsername;
        private LocalDateTime startedAt;
        private LocalDateTime finishedAt;
    }
}
