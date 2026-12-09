package com.buildingcare.controller;

import com.buildingcare.common.ApiResponse;
import com.buildingcare.common.PageResponse;
import com.buildingcare.dto.integrations.GoogleSheetsDtos;
import com.buildingcare.service.integrations.GoogleSheetsConflictService;
import com.buildingcare.service.integrations.GoogleSheetsSyncService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/integrations/google-sheets")
@RequiredArgsConstructor
public class GoogleSheetsSyncController {

    private final GoogleSheetsSyncService syncService;
    private final GoogleSheetsConflictService conflictService;

    @GetMapping("/overview")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'ACCOUNTANT', 'TECHNICIAN')")
    public ApiResponse<GoogleSheetsDtos.StatusOverviewDto> getOverview() {
        return ApiResponse.ok(syncService.getOverview());
    }

    @PutMapping("/config")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<GoogleSheetsDtos.StatusOverviewDto> updateConfig(
            @Valid @RequestBody GoogleSheetsDtos.UpdateConfigRequest req) {
        return ApiResponse.ok("Cập nhật cấu hình Google Sheets thành công", syncService.updateConfig(req));
    }

    @PostMapping("/test-connection")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<GoogleSheetsDtos.StatusOverviewDto> testConnection() {
        return ApiResponse.ok("Kiểm tra kết nối thành công", syncService.testConnection());
    }

    @GetMapping("/inspect")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'ACCOUNTANT', 'TECHNICIAN')")
    public ApiResponse<GoogleSheetsDtos.SpreadsheetInspectDto> inspectSpreadsheet() {
        return ApiResponse.ok(syncService.inspectSpreadsheet());
    }

    @PostMapping("/ensure-tabs")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<GoogleSheetsDtos.SpreadsheetInspectDto> ensureMissingTabs() {
        return ApiResponse.ok("Đã kiểm tra và bổ sung các tab còn thiếu (dữ liệu cũ được giữ nguyên)",
                syncService.ensureMissingTabs());
    }

    @PostMapping("/sync")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'ACCOUNTANT', 'TECHNICIAN')")
    public ApiResponse<List<GoogleSheetsDtos.ExportResultDto>> triggerSync(
            @RequestBody(required = false) GoogleSheetsDtos.TriggerSyncRequest req) {
        return ApiResponse.ok("Hoàn tất đồng bộ Google Sheets", syncService.triggerSync(req));
    }

    @PostMapping("/retry-failed")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<Map<String, Integer>> retryFailed() {
        int processed = syncService.retryFailedItems();
        return ApiResponse.ok("Đã xử lý lại hàng đợi lỗi", Map.of("processedCount", processed));
    }

    @PostMapping("/import/preview")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'ACCOUNTANT', 'TECHNICIAN')")
    public ApiResponse<GoogleSheetsDtos.ImportResultDto> previewImport(
            @Valid @RequestBody GoogleSheetsDtos.ImportPreviewRequest req) {
        return ApiResponse.ok(syncService.previewImport(req.getModuleName()));
    }

    @PostMapping("/import/apply")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'ACCOUNTANT', 'TECHNICIAN')")
    public ApiResponse<GoogleSheetsDtos.ImportResultDto> applyImport(
            @Valid @RequestBody GoogleSheetsDtos.ImportPreviewRequest req) {
        return ApiResponse.ok("Hoàn tất nhập dữ liệu từ Google Sheets", syncService.applyImport(req.getModuleName()));
    }

    @GetMapping("/conflicts")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<List<GoogleSheetsDtos.ConflictDto>> openConflicts() {
        return ApiResponse.ok(conflictService.listOpenConflicts());
    }

    @PostMapping("/conflicts/{id}/resolve")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<GoogleSheetsDtos.ConflictDto> resolveConflict(
            @PathVariable Long id,
            @Valid @RequestBody GoogleSheetsDtos.ResolveConflictRequest req) {
        return ApiResponse.ok("Đã xử lý xung đột dữ liệu", conflictService.resolveConflict(id, req));
    }

    @GetMapping("/logs")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'ACCOUNTANT', 'TECHNICIAN')")
    public ApiResponse<PageResponse<GoogleSheetsDtos.SyncLogDto>> syncLogs(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(syncService.getSyncLogs(PageRequest.of(page, size)));
    }
}
