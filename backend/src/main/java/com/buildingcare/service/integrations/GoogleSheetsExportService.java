package com.buildingcare.service.integrations;

import com.buildingcare.config.GoogleSheetsProperties;
import com.buildingcare.dto.integrations.GoogleSheetsDtos;
import com.buildingcare.entity.GoogleSheetsConfig;
import com.buildingcare.entity.GoogleSheetsConflict;
import com.buildingcare.entity.GoogleSheetsEntityMapping;
import com.buildingcare.entity.GoogleSheetsSyncLog;
import com.buildingcare.exception.BusinessException;
import com.buildingcare.repository.GoogleSheetsConfigRepository;
import com.buildingcare.repository.GoogleSheetsConflictRepository;
import com.buildingcare.repository.GoogleSheetsEntityMappingRepository;
import com.buildingcare.repository.GoogleSheetsSyncLogRepository;
import com.buildingcare.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class GoogleSheetsExportService {

    private final GoogleSheetsProperties properties;
    private final GoogleSheetsConfigRepository configRepository;
    private final GoogleSheetsEntityMappingRepository mappingRepository;
    private final GoogleSheetsSyncLogRepository syncLogRepository;
    private final GoogleSheetsConflictRepository conflictRepository;
    private final GoogleSheetsMappingService mappingService;
    private final GoogleSheetsClient sheetsClient;

    @Transactional
    public GoogleSheetsDtos.ExportResultDto exportModule(String moduleName, String triggerMode) {
        return exportModule(moduleName, triggerMode, null);
    }

    @Transactional
    public GoogleSheetsDtos.ExportResultDto exportModule(String moduleName,
                                                         String triggerMode,
                                                         List<List<String>> preloadedExistingSheet) {
        GoogleSheetsMappingService.ModuleSpec spec = mappingService.getSpecOrThrow(moduleName);
        GoogleSheetsConfig cfg = resolveConfig();
        String spreadsheetId = resolveSpreadsheetId(cfg);

        LocalDateTime startedAt = LocalDateTime.now();
        int syncedCount = 0;
        int failedCount = 0;
        int conflictCount = 0;
        String status = "SUCCESS";
        String errorMessage = null;
        boolean forceOverwrite = "CONFLICT_RESOLVE".equals(triggerMode) || "FORCE_EXPORT".equals(triggerMode);

        try {
            List<List<String>> existingSheet;
            if (preloadedExistingSheet != null) {
                existingSheet = preloadedExistingSheet;
            } else {
                sheetsClient.ensureSheetExists(spreadsheetId, spec.sheetName());
                existingSheet = sheetsClient.readSheetValues(spreadsheetId, spec.sheetName());
            }
            List<Map<String, Object>> localRows = mappingService.buildExportRows(spec.moduleName());

            List<String> existingHeaders = (existingSheet != null && !existingSheet.isEmpty())
                    ? existingSheet.get(0)
                    : List.of();
            List<String> finalHeaders = mergeHeaders(spec.headers(), existingHeaders);

            Map<String, Map<String, Object>> existingRowMapByKey = new LinkedHashMap<>();
            List<Map<String, Object>> preservedUnmappedRows = new ArrayList<>();

            if (existingSheet != null && existingSheet.size() > 1) {
                int keyCol = existingHeaders.indexOf("stableKey");
                if (keyCol < 0) keyCol = 0;
                for (int r = 1; r < existingSheet.size(); r++) {
                    List<String> rawRow = existingSheet.get(r);
                    if (isRowBlank(rawRow)) {
                        continue;
                    }
                    Map<String, Object> rowMap = toRowMap(existingHeaders, rawRow);
                    String stableKey = keyCol < rawRow.size() && rawRow.get(keyCol) != null
                            ? rawRow.get(keyCol).trim()
                            : "";
                    if (stableKey.isEmpty()) {
                        preservedUnmappedRows.add(rowMap);
                    } else if (!existingRowMapByKey.containsKey(stableKey)) {
                        existingRowMapByKey.put(stableKey, rowMap);
                    }
                }
            }

            Map<String, Map<String, Object>> localByKey = new LinkedHashMap<>();
            for (Map<String, Object> row : localRows) {
                String key = GoogleSheetsMappingService.normalizeCell(row.get("stableKey"));
                localByKey.put(key, row);
            }

            List<List<Object>> finalGrid = new ArrayList<>();
            finalGrid.add(new ArrayList<>(finalHeaders));

            Set<String> writtenKeys = new HashSet<>();
            // Preserve existing row positions by stableKey, keep non-HomeHub legacy rows, and never overwrite conflicting Sheet edits
            for (Map.Entry<String, Map<String, Object>> entry : existingRowMapByKey.entrySet()) {
                String existingKey = entry.getKey();
                Map<String, Object> existingRowMap = entry.getValue();
                Map<String, Object> updatedLocal = localByKey.get(existingKey);

                if (updatedLocal == null) {
                    // Only drop rows that were previously mapped by HomeHub and are now deleted/inactive; preserve pre-existing non-HomeHub Sheet rows
                    if (mappingRepository.findByStableKey(existingKey).isEmpty()) {
                        finalGrid.add(toCellList(finalHeaders, existingRowMap));
                    }
                    continue;
                }

                if (!forceOverwrite && shouldPreserveRemoteRow(spec, existingKey, updatedLocal, existingRowMap)) {
                    finalGrid.add(toCellList(finalHeaders, existingRowMap));
                    writtenKeys.add(existingKey);
                    conflictCount++;
                    failedCount++;
                    continue;
                }

                Map<String, Object> mergedRow = mergeRowWithExtraColumns(spec.headers(), updatedLocal, existingRowMap);
                finalGrid.add(toCellList(finalHeaders, mergedRow));
                upsertMapping(spec, existingKey, updatedLocal);
                writtenKeys.add(existingKey);
                syncedCount++;
            }

            for (Map<String, Object> legacyRow : preservedUnmappedRows) {
                finalGrid.add(toCellList(finalHeaders, legacyRow));
            }

            for (Map.Entry<String, Map<String, Object>> entry : localByKey.entrySet()) {
                if (!writtenKeys.contains(entry.getKey())) {
                    finalGrid.add(toCellList(finalHeaders, entry.getValue()));
                    upsertMapping(spec, entry.getKey(), entry.getValue());
                    syncedCount++;
                }
            }

            if (!isGridEqual(existingSheet, finalGrid)) {
                sheetsClient.writeSheetValues(spreadsheetId, spec.sheetName(), finalGrid);
            }
            cfg.setLastSyncAt(LocalDateTime.now());
            configRepository.save(cfg);

            if (conflictCount > 0) {
                status = syncedCount > 0 ? "PARTIAL" : "FAILED";
                errorMessage = "Giữ nguyên " + conflictCount + " dòng trên Google Sheets do có thay đổi/xung đột chưa import";
            }
        } catch (Exception ex) {
            status = "FAILED";
            failedCount = Math.max(1, failedCount);
            errorMessage = abbreviate(ex.getMessage());
            log.warn("Google Sheets export failed for module {}: {}", spec.moduleName(), errorMessage);
        }

        recordSyncLog(spec, "EXPORT", triggerMode, syncedCount, failedCount, status, errorMessage, startedAt);

        return GoogleSheetsDtos.ExportResultDto.builder()
                .moduleName(spec.moduleName())
                .sheetName(spec.sheetName())
                .syncedCount(syncedCount)
                .failedCount(failedCount)
                .conflictCount(conflictCount)
                .status(status)
                .message(errorMessage != null ? errorMessage : "Đã đồng bộ " + syncedCount + " bản ghi lên sheet " + spec.sheetName())
                .build();
    }

    @Transactional
    public GoogleSheetsDtos.ExportResultDto exportIncremental(String moduleName, String triggerMode) {
        GoogleSheetsMappingService.ModuleSpec spec = mappingService.getSpecOrThrow(moduleName);
        GoogleSheetsConfig cfg = resolveConfig();
        String spreadsheetId = resolveSpreadsheetId(cfg);

        LocalDateTime startedAt = LocalDateTime.now();
        int syncedCount = 0;
        int failedCount = 0;
        String status = "SUCCESS";
        String errorMessage = null;

        try {
            sheetsClient.ensureSheetExists(spreadsheetId, spec.sheetName());
            List<Map<String, Object>> localRows = mappingService.buildExportRows(spec.moduleName());
            for (Map<String, Object> row : localRows) {
                String stableKey = GoogleSheetsMappingService.normalizeCell(row.get("stableKey"));
                long entityId = mappingService.extractEntityId(stableKey);
                if (entityId <= 0) {
                    continue;
                }
                GoogleSheetsEntityMapping mapping = mappingRepository
                        .findByModuleNameAndEntityId(spec.moduleName(), entityId)
                        .orElse(null);
                long localVersion = parseLongOrOne(row.get("version"));
                String localHash = mappingService.computeRowHash(spec.headers(), row);
                boolean needsSync = mapping == null
                        || mapping.getLastSyncedVersion() == null
                        || localVersion > mapping.getLastSyncedVersion()
                        || !localHash.equals(mapping.getLastRemoteHash());
                if (needsSync) {
                    upsertSingleEntity(spec.moduleName(), entityId);
                    syncedCount++;
                }
            }
            cfg.setLastSyncAt(LocalDateTime.now());
            configRepository.save(cfg);
        } catch (Exception ex) {
            status = "FAILED";
            failedCount = Math.max(1, failedCount);
            errorMessage = abbreviate(ex.getMessage());
        }

        recordSyncLog(spec, "EXPORT", triggerMode != null ? triggerMode + "_INCR" : "INCREMENTAL",
                syncedCount, failedCount, status, errorMessage, startedAt);

        return GoogleSheetsDtos.ExportResultDto.builder()
                .moduleName(spec.moduleName())
                .sheetName(spec.sheetName())
                .syncedCount(syncedCount)
                .failedCount(failedCount)
                .status(status)
                .message(errorMessage != null ? errorMessage : "Incremental sync: đã cập nhật " + syncedCount + " bản ghi thay đổi")
                .build();
    }

    @Transactional
    public void upsertSingleEntity(String moduleName, Long entityId) {
        GoogleSheetsMappingService.ModuleSpec spec = mappingService.getSpecOrThrow(moduleName);
        GoogleSheetsConfig cfg = resolveConfig();
        String spreadsheetId = resolveSpreadsheetId(cfg);

        List<Map<String, Object>> allRows = mappingService.buildExportRows(spec.moduleName());
        Map<String, Object> targetRow = allRows.stream()
                .filter(r -> mappingService.extractEntityId(GoogleSheetsMappingService.normalizeCell(r.get("stableKey"))) == entityId)
                .findFirst()
                .orElse(null);

        if (targetRow == null) {
            // Entity soft-deleted or inactive; rewrite deduplicated sheet to drop stale mapped record cleanly
            exportModule(spec.moduleName(), "AUTO_QUEUE");
            return;
        }

        String stableKey = GoogleSheetsMappingService.normalizeCell(targetRow.get("stableKey"));
        sheetsClient.ensureSheetExists(spreadsheetId, spec.sheetName());
        List<List<String>> existingSheet = sheetsClient.readSheetValues(spreadsheetId, spec.sheetName());

        if (existingSheet == null || existingSheet.isEmpty()) {
            sheetsClient.writeSheetValues(spreadsheetId, spec.sheetName(),
                    List.of(new ArrayList<>(spec.headers()), toCellList(spec.headers(), targetRow)));
            upsertMapping(spec, stableKey, targetRow);
            return;
        }

        List<String> existingHeaders = existingSheet.get(0);
        int keyCol = existingHeaders.indexOf("stableKey");
        if (keyCol < 0) keyCol = 0;

        int foundRowNumber = -1;
        Map<String, Object> existingRowMap = null;
        for (int r = 1; r < existingSheet.size(); r++) {
            List<String> row = existingSheet.get(r);
            if (keyCol < row.size() && stableKey.equals(row.get(keyCol).trim())) {
                foundRowNumber = r + 1; // 1-based A1 row number
                existingRowMap = toRowMap(existingHeaders, row);
                break;
            }
        }

        if (foundRowNumber > 0) {
            if (existingRowMap != null && shouldPreserveRemoteRow(spec, stableKey, targetRow, existingRowMap)) {
                return;
            }
            List<String> finalHeaders = mergeHeaders(spec.headers(), existingHeaders);
            Map<String, Object> mergedRow = existingRowMap != null
                    ? mergeRowWithExtraColumns(spec.headers(), targetRow, existingRowMap)
                    : targetRow;
            String range = "'" + spec.sheetName().replace("'", "''") + "'!A" + foundRowNumber;
            sheetsClient.updateRowRange(spreadsheetId, range, List.of(toCellList(finalHeaders, mergedRow)));
        } else {
            int nextRow = existingSheet.size() + 1;
            String range = "'" + spec.sheetName().replace("'", "''") + "'!A" + nextRow;
            sheetsClient.updateRowRange(spreadsheetId, range, List.of(toCellList(spec.headers(), targetRow)));
        }
        upsertMapping(spec, stableKey, targetRow);
    }

    private boolean shouldPreserveRemoteRow(GoogleSheetsMappingService.ModuleSpec spec,
                                            String stableKey,
                                            Map<String, Object> localRow,
                                            Map<String, Object> existingRowMap) {
        if (spec.readOnlyFromSheet() || spec.editableImportFields().isEmpty()) {
            return false;
        }
        long entityId = mappingService.extractEntityId(stableKey);
        if (entityId <= 0) {
            return false;
        }
        GoogleSheetsEntityMapping mapping = mappingRepository.findByModuleNameAndEntityId(spec.moduleName(), entityId)
                .orElse(null);
        if (mapping == null || mapping.getLastRemoteHash() == null) {
            return false;
        }
        String sheetHash = mappingService.computeRowHash(spec.headers(), existingRowMap);
        if (sheetHash.equals(mapping.getLastRemoteHash())) {
            return false;
        }
        boolean editableDiff = false;
        for (String col : spec.editableImportFields()) {
            if (!existingRowMap.containsKey(col)) continue;
            String localVal = GoogleSheetsMappingService.normalizeCell(localRow.get(col));
            String remoteVal = GoogleSheetsMappingService.normalizeCell(existingRowMap.get(col));
            if (!localVal.equals(remoteVal)) {
                editableDiff = true;
                break;
            }
        }
        if (!editableDiff) {
            return false;
        }
        long localVersion = parseLongOrOne(localRow.get("version"));
        boolean localChanged = mapping.getLastSyncedVersion() != null && localVersion > mapping.getLastSyncedVersion();
        if (localChanged && conflictRepository.findFirstByStableKeyAndStatus(stableKey, "OPEN").isEmpty()) {
            conflictRepository.save(GoogleSheetsConflict.builder()
                    .moduleName(spec.moduleName())
                    .entityId(entityId)
                    .stableKey(stableKey)
                    .sheetName(spec.sheetName())
                    .localSnapshotJson(mappingService.toJson(localRow))
                    .remoteSnapshotJson(mappingService.toJson(existingRowMap))
                    .localVersion(localVersion)
                    .remoteVersion(parseLongOrOne(existingRowMap.get("version")))
                    .status("OPEN")
                    .build());
        }
        return true;
    }

    private List<String> mergeHeaders(List<String> specHeaders, List<String> existingHeaders) {
        List<String> merged = new ArrayList<>(specHeaders);
        if (existingHeaders != null) {
            for (String h : existingHeaders) {
                if (h != null && !h.isBlank() && !merged.contains(h)) {
                    merged.add(h);
                }
            }
        }
        return merged;
    }

    private Map<String, Object> mergeRowWithExtraColumns(List<String> specHeaders,
                                                         Map<String, Object> localRow,
                                                         Map<String, Object> existingRowMap) {
        Map<String, Object> merged = new LinkedHashMap<>(existingRowMap);
        for (String h : specHeaders) {
            merged.put(h, localRow.get(h));
        }
        return merged;
    }

    private Map<String, Object> toRowMap(List<String> headers, List<String> rawRow) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i < headers.size(); i++) {
            String h = headers.get(i);
            if (h != null && !h.isBlank()) {
                map.put(h, i < rawRow.size() ? rawRow.get(i) : "");
            }
        }
        return map;
    }

    private boolean isRowBlank(List<String> row) {
        if (row == null || row.isEmpty()) return true;
        for (String c : row) {
            if (c != null && !c.isBlank()) return false;
        }
        return true;
    }

    private boolean isGridEqual(List<List<String>> existingSheet, List<List<Object>> finalGrid) {
        if (existingSheet == null || existingSheet.isEmpty() || existingSheet.size() != finalGrid.size()) {
            return false;
        }
        for (int r = 0; r < finalGrid.size(); r++) {
            List<String> oldRow = existingSheet.get(r);
            List<Object> newRow = finalGrid.get(r);
            int maxCols = Math.max(oldRow.size(), newRow.size());
            for (int c = 0; c < maxCols; c++) {
                String a = c < oldRow.size() && oldRow.get(c) != null ? oldRow.get(c) : "";
                String b = c < newRow.size() && newRow.get(c) != null ? String.valueOf(newRow.get(c)) : "";
                if (!a.equals(b)) {
                    return false;
                }
            }
        }
        return true;
    }

    private void upsertMapping(GoogleSheetsMappingService.ModuleSpec spec, String stableKey, Map<String, Object> row) {
        long entityId = mappingService.extractEntityId(stableKey);
        if (entityId <= 0) {
            return;
        }
        GoogleSheetsEntityMapping mapping = mappingRepository.findByModuleNameAndEntityId(spec.moduleName(), entityId)
                .orElseGet(() -> GoogleSheetsEntityMapping.builder()
                        .moduleName(spec.moduleName())
                        .entityId(entityId)
                        .stableKey(stableKey)
                        .sheetName(spec.sheetName())
                        .build());
        mapping.setSheetName(spec.sheetName());
        mapping.setLastSyncedVersion(parseLongOrOne(row.get("version")));
        mapping.setLastRemoteHash(mappingService.computeRowHash(spec.headers(), row));
        mapping.setLastSyncedAt(LocalDateTime.now());
        mapping.setLastSyncSource("HOMEHUB");
        mappingRepository.save(mapping);
    }

    private List<Object> toCellList(List<String> headers, Map<String, Object> row) {
        List<Object> cells = new ArrayList<>(headers.size());
        for (String h : headers) {
            Object val = row.get(h);
            cells.add(val != null ? String.valueOf(val) : "");
        }
        return cells;
    }

    private GoogleSheetsConfig resolveConfig() {
        return configRepository.findFirstByOrderByIdAsc()
                .orElseGet(() -> configRepository.save(GoogleSheetsConfig.builder()
                        .enabled(properties.isEnabled())
                        .spreadsheetId(properties.getSpreadsheetId())
                        .syncIntervalSeconds(properties.getSyncIntervalSeconds())
                        .build()));
    }

    private String resolveSpreadsheetId(GoogleSheetsConfig cfg) {
        String id = (cfg.getSpreadsheetId() != null && !cfg.getSpreadsheetId().isBlank())
                ? cfg.getSpreadsheetId()
                : properties.getSpreadsheetId();
        if (id == null || id.isBlank()) {
            throw new BusinessException("Chưa cấu hình Google Spreadsheet ID");
        }
        return id.trim();
    }

    private void recordSyncLog(GoogleSheetsMappingService.ModuleSpec spec,
                               String direction,
                               String syncMode,
                               int successCount,
                               int failedCount,
                               String status,
                               String errorMessage,
                               LocalDateTime startedAt) {
        String username = "SYSTEM";
        Long userId = null;
        try {
            if (SecurityUtils.getCurrentUser() != null) {
                username = SecurityUtils.getCurrentUser().getUsername();
                userId = SecurityUtils.getCurrentUserId();
            }
        } catch (Exception ignored) {
        }
        syncLogRepository.save(GoogleSheetsSyncLog.builder()
                .moduleName(spec.moduleName())
                .sheetName(spec.sheetName())
                .direction(direction)
                .syncMode(syncMode != null ? syncMode : "MANUAL")
                .successCount(successCount)
                .failedCount(failedCount)
                .status(status)
                .errorMessage(errorMessage)
                .actorUserId(userId)
                .actorUsername(username)
                .startedAt(startedAt)
                .finishedAt(LocalDateTime.now())
                .build());
    }

    private long parseLongOrOne(Object v) {
        try {
            return v == null ? 1L : Long.parseLong(String.valueOf(v));
        } catch (NumberFormatException ex) {
            return 1L;
        }
    }

    private String abbreviate(String s) {
        if (s == null) return "Unknown error";
        return s.length() > 900 ? s.substring(0, 900) : s;
    }
}
