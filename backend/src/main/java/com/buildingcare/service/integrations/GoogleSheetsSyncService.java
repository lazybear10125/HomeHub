package com.buildingcare.service.integrations;

import com.buildingcare.common.PageResponse;
import com.buildingcare.config.GoogleSheetsProperties;
import com.buildingcare.dto.integrations.GoogleSheetsDtos;
import com.buildingcare.entity.GoogleSheetsConfig;
import com.buildingcare.entity.GoogleSheetsSyncLog;
import com.buildingcare.entity.GoogleSheetsSyncQueue;
import com.buildingcare.entity.User;
import com.buildingcare.entity.enums.RoleCode;
import com.buildingcare.exception.BusinessException;
import com.buildingcare.exception.ResourceNotFoundException;
import com.buildingcare.repository.*;
import com.buildingcare.security.SecurityUtils;
import com.buildingcare.service.ActivityLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class GoogleSheetsSyncService {

    private final GoogleSheetsProperties properties;
    private final GoogleSheetsConfigRepository configRepository;
    private final GoogleSheetsEntityMappingRepository mappingRepository;
    private final GoogleSheetsSyncQueueRepository queueRepository;
    private final GoogleSheetsSyncLogRepository logRepository;
    private final GoogleSheetsConflictRepository conflictRepository;
    private final GoogleSheetsMappingService mappingService;
    private final GoogleSheetsExportService exportService;
    private final GoogleSheetsImportService importService;
    private final GoogleSheetsClient sheetsClient;
    private final UserRepository userRepository;
    private final ActivityLogService activityLogService;

    @EventListener
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onSyncChangeEvent(SyncChangeEvent event) {
        if (event == null || event.moduleName() == null || event.entityId() == null) {
            return;
        }
        try {
            enqueueChange(event.moduleName(), event.entityId(), event.action());
        } catch (Exception ex) {
            // Integration outbox must never interrupt core HomeHub CRUD operations
            log.debug("Failed to enqueue Google Sheets event {}:{} - {}", event.moduleName(), event.entityId(), ex.getMessage());
        }
    }

    @Transactional
    public void enqueueChange(String moduleName, Long entityId, String action) {
        if (entityId == null) return;
        Optional<GoogleSheetsSyncQueue> existing = queueRepository
                .findFirstByModuleNameAndEntityIdAndStatusInOrderByIdDesc(
                        moduleName, entityId, List.of("PENDING"));
        if (existing.isPresent()) {
            return;
        }
        queueRepository.save(GoogleSheetsSyncQueue.builder()
                .moduleName(moduleName)
                .entityId(entityId)
                .action(action != null ? action : "UPSERT")
                .status("PENDING")
                .retryCount(0)
                .build());
    }

    @Transactional(readOnly = true)
    public GoogleSheetsDtos.StatusOverviewDto getOverview() {
        GoogleSheetsConfig cfg = configRepository.findFirstByOrderByIdAsc()
                .orElseGet(() -> GoogleSheetsConfig.builder()
                        .enabled(properties.isEnabled())
                        .spreadsheetId(properties.getSpreadsheetId())
                        .spreadsheetName("HOMEHUB - BUILDING MANAGEMENT")
                        .syncMode("MANUAL")
                        .syncIntervalSeconds(properties.getSyncIntervalSeconds())
                        .enabledModules(mappingService.getAllSpecs().stream()
                                .map(GoogleSheetsMappingService.ModuleSpec::moduleName)
                                .collect(Collectors.joining(",")))
                        .build());

        Set<String> enabledSet = parseEnabledModules(cfg.getEnabledModules());
        boolean credsOk = sheetsClient.isCredentialsConfigured();
        String serviceAccountEmail = sheetsClient.getServiceAccountEmail();
        if ((serviceAccountEmail == null || serviceAccountEmail.isBlank())
                && properties.getServiceAccountEmail() != null && !properties.getServiceAccountEmail().isBlank()) {
            serviceAccountEmail = properties.getServiceAccountEmail().trim();
        }
        String spreadsheetId = resolveSpreadsheetIdNullable(cfg);
        String spreadsheetIdSource = (cfg.getSpreadsheetId() != null && !cfg.getSpreadsheetId().isBlank())
                ? "DB_OVERRIDE"
                : (properties.getSpreadsheetId() != null && !properties.getSpreadsheetId().isBlank() ? "ENV" : "UNCONFIGURED");
        String spreadsheetUrl = spreadsheetId != null
                ? "https://docs.google.com/spreadsheets/d/" + spreadsheetId + "/edit"
                : null;
        boolean connected = false;
        String accessStatus = !credsOk
                ? "NO_CREDENTIALS"
                : (spreadsheetId == null ? "NOT_FOUND" : "READY_UNVERIFIED");
        String accessMessage = !credsOk
                ? "Chưa cấu hình GOOGLE_APPLICATION_CREDENTIALS hoặc GOOGLE_SERVICE_ACCOUNT_JSON"
                : (spreadsheetId == null ? "Chưa cấu hình GOOGLE_SHEETS_SPREADSHEET_ID" : "Sẵn sàng kiểm tra quyền truy cập Editor");
        String connMsg = credsOk
                ? (spreadsheetId != null ? "Đã cấu hình thông số — sẵn sàng kiểm tra kết nối" : "Chưa cấu hình GOOGLE_SHEETS_SPREADSHEET_ID")
                : "Chưa cấu hình credentials Google Service Account";
        int sheetCount = 0;

        if (cfg.isEnabled() && credsOk && spreadsheetId != null) {
            try {
                GoogleSheetsClient.SpreadsheetMetadata meta = sheetsClient.fetchSpreadsheetMetadata(spreadsheetId);
                connected = true;
                accessStatus = "EDITOR_VERIFIED";
                accessMessage = "Đã xác nhận quyền truy cập Spreadsheet (" + meta.sheetTitles().size() + " tabs)";
                connMsg = "Kết nối thành công tới: " + meta.title();
                sheetCount = meta.sheetTitles().size();
            } catch (Exception ex) {
                String msg = ex.getMessage() != null ? ex.getMessage() : "";
                if (msg.contains("403") || msg.contains("từ chối quyền")) {
                    accessStatus = "PERMISSION_DENIED";
                    accessMessage = "Thiếu quyền Editor cho Service Account trên Spreadsheet";
                } else if (msg.contains("404") || msg.contains("Không tìm thấy")) {
                    accessStatus = "NOT_FOUND";
                    accessMessage = "Không tìm thấy Spreadsheet ID";
                } else {
                    accessStatus = "ERROR";
                    accessMessage = msg;
                }
                connMsg = "Chưa kết nối được Google Sheets: " + msg;
            }
        }

        List<GoogleSheetsDtos.ModuleInfoDto> moduleDtos = mappingService.getAllSpecs().stream()
                .map(s -> GoogleSheetsDtos.ModuleInfoDto.builder()
                        .moduleName(s.moduleName())
                        .sheetName(s.sheetName())
                        .displayName(s.displayName())
                        .readOnlyFromSheet(s.readOnlyFromSheet())
                        .allowedExportFields(s.headers())
                        .editableImportFields(new ArrayList<>(s.editableImportFields()))
                        .enabled(enabledSet.isEmpty() || enabledSet.contains(s.moduleName()))
                        .accessibleForCurrentUser(mappingService.isModuleAccessibleForCurrentUser(s.moduleName()))
                        .mappedRowCount(mappingRepository.countByModuleName(s.moduleName()))
                        .build())
                .toList();

        return GoogleSheetsDtos.StatusOverviewDto.builder()
                .enabled(cfg.isEnabled())
                .paused(cfg.isPaused())
                .credentialsConfigured(credsOk)
                .connected(connected)
                .accessStatus(accessStatus)
                .accessMessage(accessMessage)
                .connectionMessage(connMsg)
                .spreadsheetId(spreadsheetId)
                .spreadsheetUrl(spreadsheetUrl)
                .spreadsheetIdSource(spreadsheetIdSource)
                .serviceAccountEmail(serviceAccountEmail)
                .spreadsheetName(cfg.getSpreadsheetName())
                .syncMode(cfg.getSyncMode())
                .syncIntervalSeconds(cfg.getSyncIntervalSeconds())
                .enabledModules(new ArrayList<>(enabledSet))
                .sheetCount(sheetCount)
                .lastSyncAt(cfg.getLastSyncAt())
                .totalSyncedRecords(mappingRepository.count())
                .pendingQueueCount(queueRepository.countByStatus("PENDING"))
                .failedQueueCount(queueRepository.countByStatus("FAILED"))
                .errorLogCount(logRepository.countByStatus("FAILED"))
                .openConflictCount(conflictRepository.countByStatus("OPEN"))
                .modules(moduleDtos)
                .build();
    }

    @Transactional
    public GoogleSheetsDtos.StatusOverviewDto updateConfig(GoogleSheetsDtos.UpdateConfigRequest req) {
        String mode = req.getSyncMode().trim().toUpperCase(Locale.ROOT);
        if (!Set.of("MANUAL", "AUTO", "SCHEDULED").contains(mode)) {
            throw new BusinessException("Chế độ đồng bộ phải là MANUAL, AUTO hoặc SCHEDULED");
        }
        User actor = userRepository.findById(SecurityUtils.getCurrentUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài khoản quản trị"));

        GoogleSheetsConfig cfg = configRepository.findFirstByOrderByIdAsc()
                .orElseGet(GoogleSheetsConfig::new);
        cfg.setEnabled(req.isEnabled());
        cfg.setPaused(req.isPaused());
        if (req.getSpreadsheetId() != null) {
            cfg.setSpreadsheetId(req.getSpreadsheetId().trim());
        }
        if (req.getSpreadsheetName() != null && !req.getSpreadsheetName().isBlank()) {
            cfg.setSpreadsheetName(req.getSpreadsheetName().trim());
        }
        cfg.setSyncMode(mode);
        cfg.setSyncIntervalSeconds(req.getSyncIntervalSeconds());
        if (req.getEnabledModules() != null && !req.getEnabledModules().isEmpty()) {
            List<String> validMods = req.getEnabledModules().stream()
                    .map(m -> mappingService.getSpecOrThrow(m).moduleName())
                    .distinct()
                    .toList();
            cfg.setEnabledModules(String.join(",", validMods));
        }
        cfg.setUpdatedBy(actor);
        configRepository.save(cfg);

        activityLogService.log(actor.getId(), actor.getUsername(), "UPDATE_GOOGLE_SHEETS_CONFIG",
                "GOOGLE_SHEETS_CONFIG", cfg.getId(),
                "Cập nhật cấu hình Google Sheets (enabled=" + cfg.isEnabled() + ", paused=" + cfg.isPaused() + ")");
        return getOverview();
    }

    @Transactional(readOnly = true)
    public GoogleSheetsDtos.StatusOverviewDto testConnection() {
        GoogleSheetsConfig cfg = configRepository.findFirstByOrderByIdAsc().orElse(null);
        String sid = resolveSpreadsheetIdNullable(cfg);
        sheetsClient.invalidateMetadataCache(sid);
        GoogleSheetsClient.SpreadsheetMetadata meta = sheetsClient.fetchSpreadsheetMetadata(sid);
        GoogleSheetsClient.DriveAccessCheck driveCheck = sheetsClient.checkDriveEditorAccess(sid);

        GoogleSheetsDtos.StatusOverviewDto dto = getOverview();
        dto.setSpreadsheetName(meta.title());
        dto.setSheetCount(meta.sheetTitles().size());
        if (driveCheck.driveApiAvailable() && !driveCheck.canEdit()) {
            dto.setConnected(false);
            dto.setAccessStatus("PERMISSION_DENIED");
            dto.setAccessMessage(driveCheck.detail());
            dto.setConnectionMessage("Đã đọc được Spreadsheet '" + meta.title()
                    + "' nhưng Service Account chưa có quyền Editor.");
        } else {
            dto.setConnected(true);
            dto.setAccessStatus("EDITOR_VERIFIED");
            dto.setAccessMessage("Đã xác thực quyền Editor thành công (" + meta.sheetTitles().size() + " tabs)");
            dto.setConnectionMessage("Kết nối thành công tới Spreadsheet: " + meta.title()
                    + " (" + meta.sheetTitles().size() + " sheets)");
        }
        return dto;
    }

    @Transactional(readOnly = true)
    public GoogleSheetsDtos.SpreadsheetInspectDto inspectSpreadsheet() {
        GoogleSheetsConfig cfg = configRepository.findFirstByOrderByIdAsc().orElse(null);
        String sid = resolveSpreadsheetIdNullable(cfg);
        if (sid == null) {
            throw new BusinessException("Chưa cấu hình GOOGLE_SHEETS_SPREADSHEET_ID");
        }
        sheetsClient.invalidateMetadataCache(sid);
        GoogleSheetsClient.SpreadsheetMetadata meta = sheetsClient.fetchSpreadsheetMetadata(sid);
        Set<String> existingTitles = new LinkedHashSet<>(meta.sheetTitles());
        Set<String> managedSheetNames = mappingService.getAllSpecs().stream()
                .map(GoogleSheetsMappingService.ModuleSpec::sheetName)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        List<String> extraTabs = existingTitles.stream()
                .filter(t -> !managedSheetNames.contains(t))
                .toList();

        List<String> presentManagedSheets = mappingService.getAllSpecs().stream()
                .map(GoogleSheetsMappingService.ModuleSpec::sheetName)
                .filter(existingTitles::contains)
                .toList();
        Map<String, List<List<String>>> sheetsValuesByTitle = presentManagedSheets.isEmpty()
                ? Map.of()
                : sheetsClient.readMultipleSheetValues(sid, presentManagedSheets);

        List<GoogleSheetsDtos.ModuleSheetInspectDto> moduleInspections = new ArrayList<>();
        int missingCount = 0;
        for (GoogleSheetsMappingService.ModuleSpec spec : mappingService.getAllSpecs()) {
            boolean exists = existingTitles.contains(spec.sheetName());
            if (!exists) {
                missingCount++;
                moduleInspections.add(GoogleSheetsDtos.ModuleSheetInspectDto.builder()
                        .moduleName(spec.moduleName())
                        .sheetName(spec.sheetName())
                        .displayName(spec.displayName())
                        .readOnlyFromSheet(spec.readOnlyFromSheet())
                        .existsInSpreadsheet(false)
                        .hasHeaderRow(false)
                        .hasStableKeyColumn(false)
                        .existingRowCount(0)
                        .unmappedExistingRowCount(0)
                        .existingHeaders(List.of())
                        .missingHeaders(spec.headers())
                        .extraHeaders(List.of())
                        .accessibleForCurrentUser(mappingService.isModuleAccessibleForCurrentUser(spec.moduleName()))
                        .build());
                continue;
            }

            List<List<String>> rows = sheetsValuesByTitle.getOrDefault(spec.sheetName(), List.of());
            List<String> existingHeaders = (rows != null && !rows.isEmpty()) ? rows.get(0) : List.of();
            boolean hasHeaderRow = !existingHeaders.isEmpty() && existingHeaders.stream().anyMatch(h -> h != null && !h.isBlank());
            int keyCol = existingHeaders.indexOf("stableKey");
            boolean hasStableKey = keyCol >= 0;

            List<String> missingHeaders = spec.headers().stream()
                    .filter(h -> !existingHeaders.contains(h))
                    .toList();
            List<String> extraHeaders = existingHeaders.stream()
                    .filter(h -> h != null && !h.isBlank() && !spec.headers().contains(h))
                    .toList();

            int dataRows = 0;
            int unmappedRows = 0;
            if (rows != null && rows.size() > 1) {
                for (int r = 1; r < rows.size(); r++) {
                    List<String> row = rows.get(r);
                    boolean blank = row.stream().allMatch(c -> c == null || c.isBlank());
                    if (blank) continue;
                    dataRows++;
                    String key = (keyCol >= 0 && keyCol < row.size() && row.get(keyCol) != null)
                            ? row.get(keyCol).trim()
                            : "";
                    if (key.isEmpty() || mappingRepository.findByStableKey(key).isEmpty()) {
                        unmappedRows++;
                    }
                }
            }

            moduleInspections.add(GoogleSheetsDtos.ModuleSheetInspectDto.builder()
                    .moduleName(spec.moduleName())
                    .sheetName(spec.sheetName())
                    .displayName(spec.displayName())
                    .readOnlyFromSheet(spec.readOnlyFromSheet())
                    .existsInSpreadsheet(true)
                    .hasHeaderRow(hasHeaderRow)
                    .hasStableKeyColumn(hasStableKey)
                    .existingRowCount(dataRows)
                    .unmappedExistingRowCount(unmappedRows)
                    .existingHeaders(existingHeaders)
                    .missingHeaders(missingHeaders)
                    .extraHeaders(extraHeaders)
                    .accessibleForCurrentUser(mappingService.isModuleAccessibleForCurrentUser(spec.moduleName()))
                    .build());
        }

        return GoogleSheetsDtos.SpreadsheetInspectDto.builder()
                .spreadsheetId(sid)
                .spreadsheetTitle(meta.title())
                .spreadsheetUrl("https://docs.google.com/spreadsheets/d/" + sid + "/edit")
                .connected(true)
                .message(missingCount == 0
                        ? "Tất cả " + mappingService.getAllSpecs().size() + " tab nghiệp vụ đều đã sẵn sàng"
                        : "Phát hiện " + missingCount + " tab chưa có trong Spreadsheet (dữ liệu cũ sẽ được giữ nguyên)")
                .existingTabCount(existingTitles.size())
                .requiredTabCount(mappingService.getAllSpecs().size())
                .missingTabCount(missingCount)
                .extraTabs(extraTabs)
                .modules(moduleInspections)
                .build();
    }

    @Transactional
    public GoogleSheetsDtos.SpreadsheetInspectDto ensureMissingTabs() {
        GoogleSheetsConfig cfg = configRepository.findFirstByOrderByIdAsc().orElse(null);
        String sid = resolveSpreadsheetIdNullable(cfg);
        if (sid == null) {
            throw new BusinessException("Chưa cấu hình GOOGLE_SHEETS_SPREADSHEET_ID");
        }
        LocalDateTime startedAt = LocalDateTime.now();
        sheetsClient.invalidateMetadataCache(sid);
        GoogleSheetsClient.SpreadsheetMetadata meta = sheetsClient.fetchSpreadsheetMetadata(sid);
        Set<String> existingTitles = new LinkedHashSet<>(meta.sheetTitles());

        List<String> missingTabs = mappingService.getAllSpecs().stream()
                .map(GoogleSheetsMappingService.ModuleSpec::sheetName)
                .filter(name -> !existingTitles.contains(name))
                .toList();
        if (!missingTabs.isEmpty()) {
            sheetsClient.ensureSheetsExistBatch(sid, missingTabs);
        }

        List<String> existingManagedTabs = mappingService.getAllSpecs().stream()
                .map(GoogleSheetsMappingService.ModuleSpec::sheetName)
                .filter(existingTitles::contains)
                .toList();
        Map<String, List<List<String>>> existingValuesByTitle = existingManagedTabs.isEmpty()
                ? Map.of()
                : sheetsClient.readMultipleSheetValues(sid, existingManagedTabs);

        int createdOrInitialized = 0;
        Map<String, List<List<Object>>> headerUpdates = new LinkedHashMap<>();
        for (GoogleSheetsMappingService.ModuleSpec spec : mappingService.getAllSpecs()) {
            String safeRangeA1 = "'" + spec.sheetName().replace("'", "''") + "'!A1";
            if (!existingTitles.contains(spec.sheetName())) {
                headerUpdates.put(safeRangeA1, List.of(new ArrayList<>(spec.headers())));
                createdOrInitialized++;
                continue;
            }
            List<List<String>> rows = existingValuesByTitle.getOrDefault(spec.sheetName(), List.of());
            if (rows == null || rows.isEmpty()) {
                headerUpdates.put(safeRangeA1, List.of(new ArrayList<>(spec.headers())));
                createdOrInitialized++;
            } else {
                List<String> existingHeaders = rows.get(0);
                if (existingHeaders.contains("stableKey")) {
                    List<String> missingHeaders = spec.headers().stream()
                            .filter(h -> !existingHeaders.contains(h))
                            .toList();
                    if (!missingHeaders.isEmpty()) {
                        List<Object> updatedHeaderRow = new ArrayList<>(existingHeaders);
                        updatedHeaderRow.addAll(missingHeaders);
                        headerUpdates.put(safeRangeA1, List.of(updatedHeaderRow));
                        createdOrInitialized++;
                    }
                }
            }
        }
        if (!headerUpdates.isEmpty()) {
            sheetsClient.updateMultipleRowRanges(sid, headerUpdates);
        }

        User actor = resolveCurrentUserOrNull();
        logRepository.save(GoogleSheetsSyncLog.builder()
                .moduleName("ALL_TABS")
                .sheetName(meta.title())
                .direction("ENSURE_TABS")
                .syncMode("MANUAL")
                .successCount(createdOrInitialized)
                .failedCount(0)
                .status("SUCCESS")
                .actorUserId(actor != null ? actor.getId() : null)
                .actorUsername(actor != null ? actor.getUsername() : "SYSTEM")
                .startedAt(startedAt)
                .finishedAt(LocalDateTime.now())
                .build());

        return inspectSpreadsheet();
    }

    @Transactional
    public List<GoogleSheetsDtos.ExportResultDto> triggerSync(GoogleSheetsDtos.TriggerSyncRequest req) {
        String direction = (req != null && req.getDirection() != null && !req.getDirection().isBlank())
                ? req.getDirection().trim().toUpperCase(Locale.ROOT)
                : "EXPORT";
        if (!Set.of("EXPORT", "IMPORT", "BIDIRECTIONAL").contains(direction)) {
            throw new BusinessException("Hướng đồng bộ phải là EXPORT, IMPORT hoặc BIDIRECTIONAL");
        }
        boolean fullSync = req == null || req.isFullSync();
        String targetModule = (req != null && req.getModuleName() != null && !req.getModuleName().isBlank())
                ? req.getModuleName().trim()
                : null;
        if (targetModule != null) {
            GoogleSheetsMappingService.ModuleSpec spec = mappingService.getSpecOrThrow(targetModule);
            mappingService.requireModuleAccess(spec.moduleName());
            return List.of(executeModuleSync(spec, direction, "MANUAL", fullSync));
        }

        GoogleSheetsConfig cfg = configRepository.findFirstByOrderByIdAsc().orElse(null);
        Set<String> enabledMods = parseEnabledModules(cfg != null ? cfg.getEnabledModules() : null);
        List<GoogleSheetsMappingService.ModuleSpec> targetSpecs = mappingService.getAllSpecs().stream()
                .filter(spec -> mappingService.isModuleAccessibleForCurrentUser(spec.moduleName()))
                .filter(spec -> enabledMods.isEmpty() || enabledMods.contains(spec.moduleName()))
                .toList();

        Map<String, List<List<String>>> preloadedSheets = Map.of();
        String sid = resolveSpreadsheetIdNullable(cfg);
        if (fullSync && !"IMPORT".equals(direction) && sid != null && !targetSpecs.isEmpty()) {
            try {
                sheetsClient.invalidateMetadataCache(sid);
                List<String> sheetNames = targetSpecs.stream()
                        .map(GoogleSheetsMappingService.ModuleSpec::sheetName)
                        .toList();
                sheetsClient.ensureSheetsExistBatch(sid, sheetNames);
                if ("EXPORT".equals(direction)) {
                    preloadedSheets = sheetsClient.readMultipleSheetValues(sid, sheetNames);
                }
            } catch (Exception ex) {
                log.debug("Batch preload skipped, falling back per module: {}", ex.getMessage());
            }
        }

        List<GoogleSheetsDtos.ExportResultDto> results = new ArrayList<>();
        for (GoogleSheetsMappingService.ModuleSpec spec : targetSpecs) {
            results.add(executeModuleSync(spec, direction, "MANUAL_ALL", fullSync,
                    preloadedSheets.get(spec.sheetName())));
        }
        return results;
    }

    @Transactional
    public int runScheduledSyncIfDue() {
        GoogleSheetsConfig cfg = configRepository.findFirstByOrderByIdAsc().orElse(null);
        if (cfg == null || !cfg.isEnabled() || cfg.isPaused()
                || !"SCHEDULED".equalsIgnoreCase(cfg.getSyncMode())
                || !sheetsClient.isCredentialsConfigured()
                || resolveSpreadsheetIdNullable(cfg) == null) {
            return 0;
        }
        int interval = Math.max(30, cfg.getSyncIntervalSeconds());
        if (cfg.getLastSyncAt() != null && cfg.getLastSyncAt().plusSeconds(interval).isAfter(LocalDateTime.now())) {
            return 0;
        }

        Set<String> enabledMods = parseEnabledModules(cfg.getEnabledModules());
        int executedModules = 0;
        for (GoogleSheetsMappingService.ModuleSpec spec : mappingService.getAllSpecs()) {
            if (!enabledMods.isEmpty() && !enabledMods.contains(spec.moduleName())) {
                continue;
            }
            try {
                executeModuleSync(spec, "BIDIRECTIONAL", "SCHEDULED", true);
                executedModules++;
            } catch (Exception ex) {
                log.warn("Scheduled Google Sheets sync error for module {}: {}", spec.moduleName(), ex.getMessage());
            }
        }
        cfg.setLastSyncAt(LocalDateTime.now());
        configRepository.save(cfg);
        return executedModules;
    }

    private GoogleSheetsDtos.ExportResultDto executeModuleSync(GoogleSheetsMappingService.ModuleSpec spec,
                                                               String direction,
                                                               String syncMode,
                                                               boolean fullSync) {
        return executeModuleSync(spec, direction, syncMode, fullSync, null);
    }

    private GoogleSheetsDtos.ExportResultDto executeModuleSync(GoogleSheetsMappingService.ModuleSpec spec,
                                                               String direction,
                                                               String syncMode,
                                                               boolean fullSync,
                                                               List<List<String>> preloadedSheet) {
        int importedCount = 0;
        int conflictCount = 0;
        int rejectedCount = 0;
        String importWarning = null;

        if (("IMPORT".equals(direction) || "BIDIRECTIONAL".equals(direction)) && !spec.readOnlyFromSheet()) {
            try {
                GoogleSheetsDtos.ImportResultDto imp = importService.applyImport(spec.moduleName(), syncMode);
                importedCount = imp.getAppliedCount();
                conflictCount = imp.getConflictCount();
                rejectedCount = imp.getRejectedCount();
            } catch (Exception ex) {
                importWarning = ex.getMessage();
                log.warn("Google Sheets import phase error for {}: {}", spec.moduleName(), ex.getMessage());
            }
        }

        if ("IMPORT".equals(direction)) {
            if (spec.readOnlyFromSheet()) {
                return GoogleSheetsDtos.ExportResultDto.builder()
                        .moduleName(spec.moduleName())
                        .sheetName(spec.sheetName())
                        .syncedCount(0)
                        .failedCount(0)
                        .status("SUCCESS")
                        .message("Module " + spec.sheetName() + " chỉ đọc từ HomeHub → Sheet")
                        .build();
            }
            return GoogleSheetsDtos.ExportResultDto.builder()
                    .moduleName(spec.moduleName())
                    .sheetName(spec.sheetName())
                    .syncedCount(importedCount)
                    .importedCount(importedCount)
                    .conflictCount(conflictCount)
                    .rejectedCount(rejectedCount)
                    .failedCount(importWarning != null ? 1 : conflictCount + rejectedCount)
                    .status(importWarning != null ? "FAILED" : (conflictCount + rejectedCount > 0 ? "PARTIAL" : "SUCCESS"))
                    .message(importWarning != null
                            ? importWarning
                            : "Đã import " + importedCount + " dòng từ sheet " + spec.sheetName())
                    .build();
        }

        GoogleSheetsDtos.ExportResultDto exportRes = fullSync
                ? exportService.exportModule(spec.moduleName(), syncMode, preloadedSheet)
                : exportService.exportIncremental(spec.moduleName(), syncMode);
        exportRes.setImportedCount(importedCount);
        exportRes.setConflictCount(exportRes.getConflictCount() + conflictCount);
        exportRes.setRejectedCount(rejectedCount);
        if ("BIDIRECTIONAL".equals(direction) && importedCount > 0 && "SUCCESS".equals(exportRes.getStatus())) {
            exportRes.setMessage("Đã import " + importedCount + " và xuất " + exportRes.getSyncedCount()
                    + " bản ghi cho sheet " + spec.sheetName());
        }
        return exportRes;
    }

    @Transactional
    public int processOutboxQueue(int maxItems) {
        GoogleSheetsConfig cfg = configRepository.findFirstByOrderByIdAsc().orElse(null);
        if (cfg == null || !cfg.isEnabled() || cfg.isPaused() || !sheetsClient.isCredentialsConfigured()) {
            return 0;
        }
        if (resolveSpreadsheetIdNullable(cfg) == null) {
            return 0;
        }

        int batchLimit = Math.max(1, Math.min(maxItems, properties.getBatchSize()));
        int retryLimit = Math.max(1, properties.getRetryLimit());
        List<GoogleSheetsSyncQueue> items = queueRepository.findReadyBatch(
                LocalDateTime.now(), retryLimit, PageRequest.of(0, batchLimit));
        if (items.isEmpty()) {
            return 0;
        }

        LocalDateTime startedAt = LocalDateTime.now();
        int processed = 0;
        int failed = 0;
        String lastError = null;
        for (GoogleSheetsSyncQueue item : items) {
            try {
                exportService.upsertSingleEntity(item.getModuleName(), item.getEntityId());
                item.setStatus("DONE");
                item.setLastError(null);
                processed++;
            } catch (Exception ex) {
                failed++;
                int nextRetry = item.getRetryCount() + 1;
                item.setRetryCount(nextRetry);
                item.setStatus("FAILED");
                lastError = ex.getMessage() != null
                        ? (ex.getMessage().length() > 900 ? ex.getMessage().substring(0, 900) : ex.getMessage())
                        : "Sync error";
                item.setLastError(lastError);
                long delaySeconds = Math.min(3600L, (long) Math.pow(2, nextRetry) * 30L);
                item.setNextRetryAt(LocalDateTime.now().plusSeconds(delaySeconds));
            }
            queueRepository.save(item);
        }

        if (failed > 0) {
            logRepository.save(GoogleSheetsSyncLog.builder()
                    .moduleName("OUTBOX_QUEUE")
                    .sheetName("Multiple")
                    .direction("EXPORT")
                    .syncMode("AUTO_QUEUE")
                    .successCount(processed)
                    .failedCount(failed)
                    .status(processed > 0 ? "PARTIAL" : "FAILED")
                    .errorMessage(lastError)
                    .actorUsername("SYSTEM")
                    .startedAt(startedAt)
                    .finishedAt(LocalDateTime.now())
                    .build());
        }
        return processed;
    }

    private User resolveCurrentUserOrNull() {
        try {
            Long id = SecurityUtils.getCurrentUserId();
            return id != null ? userRepository.findById(id).orElse(null) : null;
        } catch (Exception ex) {
            return null;
        }
    }

    @Transactional
    public int retryFailedItems() {
        List<GoogleSheetsSyncQueue> failed = queueRepository.findReadyBatch(
                LocalDateTime.now().plusDays(1), properties.getRetryLimit() + 5, PageRequest.of(0, 100));
        int count = 0;
        for (GoogleSheetsSyncQueue q : failed) {
            if ("FAILED".equals(q.getStatus())) {
                q.setStatus("PENDING");
                q.setNextRetryAt(null);
                queueRepository.save(q);
                count++;
            }
        }
        return count + processOutboxQueue(100);
    }

    @Transactional(readOnly = true)
    public GoogleSheetsDtos.ImportResultDto previewImport(String moduleName) {
        GoogleSheetsMappingService.ModuleSpec spec = mappingService.getSpecOrThrow(moduleName);
        mappingService.requireModuleAccess(spec.moduleName());
        return importService.previewImport(spec.moduleName());
    }

    @Transactional
    public GoogleSheetsDtos.ImportResultDto applyImport(String moduleName) {
        GoogleSheetsMappingService.ModuleSpec spec = mappingService.getSpecOrThrow(moduleName);
        mappingService.requireModuleAccess(spec.moduleName());
        return importService.applyImport(spec.moduleName());
    }

    @Transactional(readOnly = true)
    public PageResponse<GoogleSheetsDtos.SyncLogDto> getSyncLogs(Pageable pageable) {
        Page<GoogleSheetsSyncLog> page;
        if (SecurityUtils.hasRole(RoleCode.ADMIN)) {
            page = logRepository.findAllByOrderByStartedAtDescIdDesc(pageable);
        } else {
            List<String> allowed = mappingService.getAllSpecs().stream()
                    .map(GoogleSheetsMappingService.ModuleSpec::moduleName)
                    .filter(mappingService::isModuleAccessibleForCurrentUser)
                    .toList();
            page = allowed.isEmpty()
                    ? Page.empty(pageable)
                    : logRepository.findByModuleNameInOrderByStartedAtDescIdDesc(allowed, pageable);
        }
        return PageResponse.from(page, l -> GoogleSheetsDtos.SyncLogDto.builder()
                .id(l.getId())
                .moduleName(l.getModuleName())
                .sheetName(l.getSheetName())
                .direction(l.getDirection())
                .syncMode(l.getSyncMode())
                .successCount(l.getSuccessCount())
                .failedCount(l.getFailedCount())
                .status(l.getStatus())
                .errorMessage(l.getErrorMessage())
                .actorUsername(l.getActorUsername())
                .startedAt(l.getStartedAt())
                .finishedAt(l.getFinishedAt())
                .build());
    }

    private Set<String> parseEnabledModules(String raw) {
        if (raw == null || raw.isBlank()) {
            return new LinkedHashSet<>();
        }
        Set<String> set = new LinkedHashSet<>();
        for (String p : raw.split(",")) {
            if (!p.isBlank()) set.add(p.trim().toUpperCase(Locale.ROOT));
        }
        return set;
    }

    private String resolveSpreadsheetIdNullable(GoogleSheetsConfig cfg) {
        String id = (cfg != null && cfg.getSpreadsheetId() != null && !cfg.getSpreadsheetId().isBlank())
                ? cfg.getSpreadsheetId()
                : properties.getSpreadsheetId();
        return (id != null && !id.isBlank()) ? id.trim() : null;
    }
}
