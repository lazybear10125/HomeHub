package com.buildingcare.service.integrations;

import com.buildingcare.config.GoogleSheetsProperties;
import com.buildingcare.dto.integrations.GoogleSheetsDtos;
import com.buildingcare.entity.*;
import com.buildingcare.exception.BusinessException;
import com.buildingcare.repository.*;
import com.buildingcare.security.SecurityUtils;
import com.buildingcare.service.ActivityLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class GoogleSheetsImportService {

    private final GoogleSheetsProperties properties;
    private final GoogleSheetsConfigRepository configRepository;
    private final GoogleSheetsEntityMappingRepository mappingRepository;
    private final GoogleSheetsSyncLogRepository syncLogRepository;
    private final GoogleSheetsConflictRepository conflictRepository;
    private final GoogleSheetsMappingService mappingService;
    private final GoogleSheetsClient sheetsClient;
    private final ActivityLogService activityLogService;
    private final UserRepository userRepository;

    // Domain repositories used exclusively through validation + audit logging (never bypassing rules/approvals)
    private final BuildingRepository buildingRepository;
    private final FloorRepository floorRepository;
    private final ApartmentRepository apartmentRepository;
    private final ResidentRepository residentRepository;
    private final ApartmentContractRepository contractRepository;
    private final VehicleRepository vehicleRepository;
    private final FeeTypeRepository feeTypeRepository;
    private final InvoiceRepository invoiceRepository;
    private final ComplaintAssignmentRepository assignmentRepository;
    private final AnnouncementRepository announcementRepository;
    private final MaintenanceScheduleRepository maintenanceScheduleRepository;
    private final BuildingAssetRepository buildingAssetRepository;
    private final UtilityTariffRepository utilityTariffRepository;
    private final UtilityMeterReadingRepository utilityMeterReadingRepository;

    @Transactional(readOnly = true)
    public GoogleSheetsDtos.ImportResultDto previewImport(String moduleName) {
        return processImport(moduleName, false, "MANUAL");
    }

    @Transactional
    public GoogleSheetsDtos.ImportResultDto applyImport(String moduleName) {
        return processImport(moduleName, true, "MANUAL");
    }

    @Transactional
    public GoogleSheetsDtos.ImportResultDto applyImport(String moduleName, String syncMode) {
        return processImport(moduleName, true, syncMode != null ? syncMode : "MANUAL");
    }

    @Transactional
    public void applyResolvedConflictFromSheet(String moduleName,
                                               Long entityId,
                                               Map<String, Object> remoteValues,
                                               User actor) {
        GoogleSheetsMappingService.ModuleSpec spec = mappingService.getSpecOrThrow(moduleName);
        if (spec.readOnlyFromSheet() || spec.editableImportFields().isEmpty()) {
            throw new BusinessException("Module " + moduleName + " chỉ cho phép đồng bộ 1 chiều từ HomeHub lên Google Sheets");
        }
        Map<String, Object> currentLocal = mappingService.buildExportRows(spec.moduleName()).stream()
                .filter(r -> mappingService.extractEntityId(GoogleSheetsMappingService.normalizeCell(r.get("stableKey"))) == entityId)
                .findFirst()
                .orElseThrow(() -> new BusinessException("Không tìm thấy bản ghi " + moduleName + ":" + entityId));

        List<String> disallowed = detectDisallowedModifications(spec, currentLocal, remoteValues);
        if (!disallowed.isEmpty()) {
            throw new BusinessException("Không thể áp dụng từ Sheet do chứa trường bị cấm sửa đổi: " + String.join(", ", disallowed));
        }

        applyAllowlistedChanges(spec.moduleName(), entityId, remoteValues, actor);
        String stableKey = GoogleSheetsMappingService.normalizeCell(currentLocal.get("stableKey"));
        refreshMappingAfterImport(spec, stableKey, remoteValues);
    }

    private GoogleSheetsDtos.ImportResultDto processImport(String moduleName, boolean applyChanges, String syncMode) {
        GoogleSheetsMappingService.ModuleSpec spec = mappingService.getSpecOrThrow(moduleName);
        GoogleSheetsConfig cfg = configRepository.findFirstByOrderByIdAsc().orElse(null);
        String spreadsheetId = resolveSpreadsheetId(cfg);

        LocalDateTime startedAt = LocalDateTime.now();
        List<List<String>> sheetValues = sheetsClient.readSheetValues(spreadsheetId, spec.sheetName());
        if (sheetValues == null || sheetValues.size() <= 1) {
            return GoogleSheetsDtos.ImportResultDto.builder()
                    .moduleName(spec.moduleName())
                    .sheetName(spec.sheetName())
                    .scannedRows(0)
                    .rows(List.of())
                    .build();
        }

        List<String> headers = sheetValues.get(0);
        int keyCol = headers.indexOf("stableKey");
        if (keyCol < 0) {
            throw new BusinessException("Sheet " + spec.sheetName() + " thiếu cột khóa định danh 'stableKey'");
        }

        Map<String, Map<String, Object>> localByKey = new LinkedHashMap<>();
        for (Map<String, Object> r : mappingService.buildExportRows(spec.moduleName())) {
            localByKey.put(GoogleSheetsMappingService.normalizeCell(r.get("stableKey")), r);
        }

        User actor = resolveCurrentUserOrNull();
        List<GoogleSheetsDtos.ImportDiffRowDto> diffRows = new ArrayList<>();
        int applied = 0;
        int conflicts = 0;
        int rejected = 0;
        int unchanged = 0;

        for (int r = 1; r < sheetValues.size(); r++) {
            List<String> rawRow = sheetValues.get(r);
            String stableKey = keyCol < rawRow.size() ? rawRow.get(keyCol).trim() : "";
            if (stableKey.isEmpty()) {
                continue;
            }
            long entityId = mappingService.extractEntityId(stableKey);
            Map<String, Object> remoteMap = toRowMap(headers, rawRow);
            Map<String, Object> localMap = localByKey.get(stableKey);

            if (localMap == null || entityId <= 0) {
                rejected++;
                diffRows.add(GoogleSheetsDtos.ImportDiffRowDto.builder()
                        .stableKey(stableKey)
                        .entityId(entityId)
                        .sheetRowNumber(r + 1)
                        .action("REJECTED")
                        .reason("Không tìm thấy bản ghi tương ứng trên HomeHub (không hỗ trợ tạo mới từ Sheet)")
                        .afterValues(remoteMap)
                        .build());
                continue;
            }

            String currentLocalHash = mappingService.computeRowHash(spec.headers(), localMap);
            String incomingRemoteHash = mappingService.computeRowHash(spec.headers(), remoteMap);
            if (currentLocalHash.equals(incomingRemoteHash)) {
                unchanged++;
                continue;
            }

            List<String> disallowedFields = detectDisallowedModifications(spec, localMap, remoteMap);
            if (!disallowedFields.isEmpty()) {
                rejected++;
                diffRows.add(GoogleSheetsDtos.ImportDiffRowDto.builder()
                        .stableKey(stableKey)
                        .entityId(entityId)
                        .sheetRowNumber(r + 1)
                        .action("REJECTED")
                        .reason("Từ chối cập nhật trường bị cấm từ Google Sheets: " + String.join(", ", disallowedFields))
                        .rejectedFields(disallowedFields)
                        .beforeValues(localMap)
                        .afterValues(remoteMap)
                        .build());
                continue;
            }

            GoogleSheetsEntityMapping mapping = mappingRepository.findByModuleNameAndEntityId(spec.moduleName(), entityId)
                    .orElse(null);
            long localVersion = parseLongOrOne(localMap.get("version"));
            boolean localChangedSinceSync = mapping != null && mapping.getLastSyncedVersion() != null
                    && localVersion > mapping.getLastSyncedVersion();
            boolean remoteChangedSinceSync = mapping == null || mapping.getLastRemoteHash() == null
                    || !incomingRemoteHash.equals(mapping.getLastRemoteHash());

            if (localChangedSinceSync && remoteChangedSinceSync) {
                conflicts++;
                if (applyChanges) {
                    recordConflictIfAbsent(spec, entityId, stableKey, localMap, remoteMap,
                            localVersion, parseLongOrOne(remoteMap.get("version")));
                }
                diffRows.add(GoogleSheetsDtos.ImportDiffRowDto.builder()
                        .stableKey(stableKey)
                        .entityId(entityId)
                        .sheetRowNumber(r + 1)
                        .action("CONFLICT")
                        .reason("Xung đột dữ liệu: bản ghi đã thay đổi đồng thời trên cả HomeHub và Google Sheets")
                        .beforeValues(localMap)
                        .afterValues(remoteMap)
                        .build());
                continue;
            }

            if (applyChanges) {
                applyAllowlistedChanges(spec.moduleName(), entityId, remoteMap, actor);
                Map<String, Object> refreshedLocal = mappingService.buildExportRows(spec.moduleName()).stream()
                        .filter(m -> stableKey.equals(GoogleSheetsMappingService.normalizeCell(m.get("stableKey"))))
                        .findFirst()
                        .orElse(remoteMap);
                refreshMappingAfterImport(spec, stableKey, refreshedLocal);
                applied++;
            } else {
                applied++;
            }

            diffRows.add(GoogleSheetsDtos.ImportDiffRowDto.builder()
                    .stableKey(stableKey)
                    .entityId(entityId)
                    .sheetRowNumber(r + 1)
                    .action("UPDATE")
                    .reason(applyChanges ? "Đã cập nhật về HomeHub" : "Hợp lệ — sẵn sàng cập nhật")
                    .beforeValues(localMap)
                    .afterValues(remoteMap)
                    .build());
        }

        if (applyChanges) {
            syncLogRepository.save(GoogleSheetsSyncLog.builder()
                    .moduleName(spec.moduleName())
                    .sheetName(spec.sheetName())
                    .direction("IMPORT")
                    .syncMode(syncMode != null ? syncMode : "MANUAL")
                    .successCount(applied)
                    .failedCount(rejected + conflicts)
                    .status((rejected + conflicts) == 0 ? "SUCCESS" : (applied > 0 ? "PARTIAL" : "FAILED"))
                    .errorMessage((rejected + conflicts) > 0
                            ? "Từ chối " + rejected + " dòng vi phạm quy tắc, phát hiện " + conflicts + " xung đột"
                            : null)
                    .actorUserId(actor != null ? actor.getId() : null)
                    .actorUsername(actor != null ? actor.getUsername() : "SYSTEM")
                    .startedAt(startedAt)
                    .finishedAt(LocalDateTime.now())
                    .build());
        }

        return GoogleSheetsDtos.ImportResultDto.builder()
                .moduleName(spec.moduleName())
                .sheetName(spec.sheetName())
                .scannedRows(Math.max(0, sheetValues.size() - 1))
                .appliedCount(applied)
                .conflictCount(conflicts)
                .rejectedCount(rejected)
                .unchangedCount(unchanged)
                .rows(diffRows)
                .build();
    }

    private List<String> detectDisallowedModifications(GoogleSheetsMappingService.ModuleSpec spec,
                                                       Map<String, Object> localMap,
                                                       Map<String, Object> remoteMap) {
        List<String> disallowed = new ArrayList<>();
        for (String col : spec.headers()) {
            if ("syncSource".equals(col) || "updatedAt".equals(col) || "createdAt".equals(col) || "version".equals(col)) {
                continue;
            }
            if (!remoteMap.containsKey(col)) {
                continue;
            }
            String localVal = GoogleSheetsMappingService.normalizeCell(localMap.get(col));
            String remoteVal = GoogleSheetsMappingService.normalizeCell(remoteMap.get(col));
            if (!localVal.equals(remoteVal)) {
                if (spec.readOnlyFromSheet()
                        || GoogleSheetsMappingService.RESTRICTED_SENSITIVE_FIELDS.contains(col)
                        || !spec.editableImportFields().contains(col)) {
                    disallowed.add(col);
                }
            }
        }
        return disallowed;
    }

    private void applyAllowlistedChanges(String moduleName,
                                         Long entityId,
                                         Map<String, Object> remoteMap,
                                         User actor) {
        String actorName = actor != null ? actor.getUsername() : "GOOGLE_SHEETS";
        Long actorId = actor != null ? actor.getId() : null;

        switch (moduleName) {
            case "BUILDINGS" -> {
                Building b = buildingRepository.findById(entityId).orElseThrow();
                if (remoteMap.containsKey("name")) {
                    String name = GoogleSheetsMappingService.normalizeCell(remoteMap.get("name"));
                    if (name.isBlank()) throw new BusinessException("Tên tòa nhà không được trống");
                    b.setName(abbreviate(name, 120));
                }
                if (remoteMap.containsKey("address")) {
                    b.setAddress(abbreviate(GoogleSheetsMappingService.normalizeCell(remoteMap.get("address")), 255));
                }
                if (remoteMap.containsKey("description")) {
                    b.setDescription(abbreviate(GoogleSheetsMappingService.normalizeCell(remoteMap.get("description")), 500));
                }
                buildingRepository.save(b);
            }
            case "FLOORS" -> {
                Floor f = floorRepository.findById(entityId).orElseThrow();
                if (remoteMap.containsKey("name")) {
                    String name = GoogleSheetsMappingService.normalizeCell(remoteMap.get("name"));
                    if (name.isBlank()) throw new BusinessException("Tên tầng không được trống");
                    f.setName(abbreviate(name, 100));
                }
                if (remoteMap.containsKey("description")) {
                    f.setDescription(abbreviate(GoogleSheetsMappingService.normalizeCell(remoteMap.get("description")), 255));
                }
                floorRepository.save(f);
            }
            case "APARTMENTS" -> {
                Apartment a = apartmentRepository.findById(entityId).orElseThrow();
                if (remoteMap.containsKey("note")) {
                    a.setNote(abbreviate(GoogleSheetsMappingService.normalizeCell(remoteMap.get("note")), 500));
                }
                apartmentRepository.save(a);
            }
            case "RESIDENTS" -> {
                Resident r = residentRepository.findById(entityId).orElseThrow();
                if (remoteMap.containsKey("fullName")) {
                    String fullName = GoogleSheetsMappingService.normalizeCell(remoteMap.get("fullName"));
                    if (fullName.isBlank()) throw new BusinessException("Họ tên cư dân không được trống");
                    r.setFullName(abbreviate(fullName, 120));
                }
                if (remoteMap.containsKey("hometown")) {
                    r.setHometown(abbreviate(GoogleSheetsMappingService.normalizeCell(remoteMap.get("hometown")), 200));
                }
                residentRepository.save(r);
            }
            case "CONTRACTS" -> {
                ApartmentContract c = contractRepository.findByIdAndDeletedAtIsNull(entityId).orElseThrow();
                if (remoteMap.containsKey("note")) {
                    c.setNote(abbreviate(GoogleSheetsMappingService.normalizeCell(remoteMap.get("note")), 1000));
                }
                c.setSyncSource("GOOGLE_SHEETS");
                contractRepository.save(c);
            }
            case "VEHICLES" -> {
                Vehicle v = vehicleRepository.findById(entityId).orElseThrow();
                if (remoteMap.containsKey("note")) {
                    v.setNote(abbreviate(GoogleSheetsMappingService.normalizeCell(remoteMap.get("note")), 255));
                }
                vehicleRepository.save(v);
            }
            case "FEE_TYPES" -> {
                FeeType fee = feeTypeRepository.findById(entityId).orElseThrow();
                if (remoteMap.containsKey("description")) {
                    fee.setDescription(abbreviate(GoogleSheetsMappingService.normalizeCell(remoteMap.get("description")), 255));
                }
                feeTypeRepository.save(fee);
            }
            case "INVOICES" -> {
                Invoice inv = invoiceRepository.findById(entityId).orElseThrow();
                if (remoteMap.containsKey("note")) {
                    inv.setNote(abbreviate(GoogleSheetsMappingService.normalizeCell(remoteMap.get("note")), 500));
                }
                invoiceRepository.save(inv);
            }
            case "TECHNICIAN_TASKS" -> {
                ComplaintAssignment task = assignmentRepository.findById(entityId).orElseThrow();
                if (remoteMap.containsKey("note")) {
                    task.setNote(abbreviate(GoogleSheetsMappingService.normalizeCell(remoteMap.get("note")), 500));
                }
                assignmentRepository.save(task);
            }
            case "ANNOUNCEMENTS" -> {
                Announcement ann = announcementRepository.findById(entityId).orElseThrow();
                if (remoteMap.containsKey("title")) {
                    String title = GoogleSheetsMappingService.normalizeCell(remoteMap.get("title"));
                    if (title.isBlank()) throw new BusinessException("Tiêu đề thông báo không được trống");
                    ann.setTitle(abbreviate(title, 200));
                }
                announcementRepository.save(ann);
            }
            case "MAINTENANCE" -> {
                MaintenanceSchedule ms = maintenanceScheduleRepository.findById(entityId).orElseThrow();
                if (remoteMap.containsKey("description")) {
                    ms.setDescription(abbreviate(GoogleSheetsMappingService.normalizeCell(remoteMap.get("description")), 500));
                }
                maintenanceScheduleRepository.save(ms);
            }
            case "BUILDING_ASSETS" -> {
                BuildingAsset asset = buildingAssetRepository.findById(entityId).orElseThrow();
                if (remoteMap.containsKey("location")) {
                    asset.setLocation(abbreviate(GoogleSheetsMappingService.normalizeCell(remoteMap.get("location")), 200));
                }
                if (remoteMap.containsKey("note")) {
                    asset.setNote(abbreviate(GoogleSheetsMappingService.normalizeCell(remoteMap.get("note")), 500));
                }
                buildingAssetRepository.save(asset);
            }
            case "UTILITY_TARIFFS" -> {
                UtilityTariff tariff = utilityTariffRepository.findById(entityId).orElseThrow();
                if (remoteMap.containsKey("description")) {
                    tariff.setDescription(abbreviate(GoogleSheetsMappingService.normalizeCell(remoteMap.get("description")), 500));
                }
                utilityTariffRepository.save(tariff);
            }
            case "UTILITY_METER_READINGS" -> {
                UtilityMeterReading reading = utilityMeterReadingRepository.findById(entityId).orElseThrow();
                if (remoteMap.containsKey("note")) {
                    reading.setNote(abbreviate(GoogleSheetsMappingService.normalizeCell(remoteMap.get("note")), 255));
                }
                utilityMeterReadingRepository.save(reading);
            }
            default -> throw new BusinessException("Module " + moduleName + " chỉ đọc, không hỗ trợ cập nhật từ Google Sheets");
        }

        activityLogService.log(actorId, actorName, "GOOGLE_SHEETS_IMPORT", moduleName, entityId,
                "Cập nhật các trường được phép từ Google Sheets vào HomeHub");
    }

    private void recordConflictIfAbsent(GoogleSheetsMappingService.ModuleSpec spec,
                                        Long entityId,
                                        String stableKey,
                                        Map<String, Object> localMap,
                                        Map<String, Object> remoteMap,
                                        Long localVersion,
                                        Long remoteVersion) {
        if (conflictRepository.findFirstByStableKeyAndStatus(stableKey, "OPEN").isPresent()) {
            return;
        }
        conflictRepository.save(GoogleSheetsConflict.builder()
                .moduleName(spec.moduleName())
                .entityId(entityId)
                .stableKey(stableKey)
                .sheetName(spec.sheetName())
                .localSnapshotJson(mappingService.toJson(localMap))
                .remoteSnapshotJson(mappingService.toJson(remoteMap))
                .localVersion(localVersion)
                .remoteVersion(remoteVersion)
                .status("OPEN")
                .build());
    }

    private void refreshMappingAfterImport(GoogleSheetsMappingService.ModuleSpec spec,
                                           String stableKey,
                                           Map<String, Object> row) {
        long entityId = mappingService.extractEntityId(stableKey);
        if (entityId <= 0) return;
        GoogleSheetsEntityMapping mapping = mappingRepository.findByModuleNameAndEntityId(spec.moduleName(), entityId)
                .orElseGet(() -> GoogleSheetsEntityMapping.builder()
                        .moduleName(spec.moduleName())
                        .entityId(entityId)
                        .stableKey(stableKey)
                        .sheetName(spec.sheetName())
                        .build());
        mapping.setLastSyncedVersion(parseLongOrOne(row.get("version")));
        mapping.setLastRemoteHash(mappingService.computeRowHash(spec.headers(), row));
        mapping.setLastSyncedAt(LocalDateTime.now());
        mapping.setLastSyncSource("GOOGLE_SHEETS");
        mappingRepository.save(mapping);
    }

    private Map<String, Object> toRowMap(List<String> headers, List<String> rawRow) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i < headers.size(); i++) {
            map.put(headers.get(i), i < rawRow.size() ? rawRow.get(i) : "");
        }
        return map;
    }

    private String resolveSpreadsheetId(GoogleSheetsConfig cfg) {
        String id = (cfg != null && cfg.getSpreadsheetId() != null && !cfg.getSpreadsheetId().isBlank())
                ? cfg.getSpreadsheetId()
                : properties.getSpreadsheetId();
        if (id == null || id.isBlank()) {
            throw new BusinessException("Chưa cấu hình Google Spreadsheet ID");
        }
        return id.trim();
    }

    private User resolveCurrentUserOrNull() {
        try {
            Long id = SecurityUtils.getCurrentUserId();
            return id != null ? userRepository.findById(id).orElse(null) : null;
        } catch (Exception ex) {
            return null;
        }
    }

    private long parseLongOrOne(Object val) {
        try {
            return val == null || String.valueOf(val).isBlank() ? 1L : Long.parseLong(String.valueOf(val).trim());
        } catch (NumberFormatException ex) {
            return 1L;
        }
    }

    private String abbreviate(String s, int maxLen) {
        if (s == null || s.isBlank()) return "";
        String t = s.trim();
        return t.length() <= maxLen ? t : t.substring(0, maxLen);
    }
}
