package com.buildingcare.controller;

import com.buildingcare.common.ApiResponse;
import com.buildingcare.dto.maintenance.MaintenanceDtos;
import com.buildingcare.service.MaintenanceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/maintenance")
@RequiredArgsConstructor
public class MaintenanceController {

    private final MaintenanceService maintenanceService;

    @GetMapping("/assets")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'TECHNICIAN')")
    public ApiResponse<List<MaintenanceDtos.AssetResponse>> listAssets() {
        return ApiResponse.ok(maintenanceService.listAssets());
    }

    @PostMapping("/assets")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<MaintenanceDtos.AssetResponse> createAsset(@Valid @RequestBody MaintenanceDtos.AssetRequest req) {
        return ApiResponse.ok("Thêm thiết bị tòa nhà thành công", maintenanceService.createAsset(req));
    }

    @PutMapping("/assets/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<MaintenanceDtos.AssetResponse> updateAsset(@PathVariable Long id,
                                                                  @Valid @RequestBody MaintenanceDtos.AssetRequest req) {
        return ApiResponse.ok("Cập nhật thiết bị thành công", maintenanceService.updateAsset(id, req));
    }

    @GetMapping("/schedules")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'TECHNICIAN')")
    public ApiResponse<List<MaintenanceDtos.ScheduleResponse>> listSchedules() {
        return ApiResponse.ok(maintenanceService.listSchedules());
    }

    @PostMapping("/schedules")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<MaintenanceDtos.ScheduleResponse> createSchedule(@Valid @RequestBody MaintenanceDtos.ScheduleRequest req) {
        return ApiResponse.ok("Tạo lịch bảo trì thành công", maintenanceService.saveSchedule(null, req));
    }

    @PutMapping("/schedules/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<MaintenanceDtos.ScheduleResponse> updateSchedule(@PathVariable Long id,
                                                                        @Valid @RequestBody MaintenanceDtos.ScheduleRequest req) {
        return ApiResponse.ok("Cập nhật lịch bảo trì thành công", maintenanceService.saveSchedule(id, req));
    }

    @GetMapping("/logs")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'TECHNICIAN')")
    public ApiResponse<List<MaintenanceDtos.LogResponse>> listLogs(@RequestParam(required = false) Long assetId) {
        return ApiResponse.ok(maintenanceService.listLogs(assetId));
    }

    @PostMapping("/logs")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'TECHNICIAN')")
    public ApiResponse<MaintenanceDtos.LogResponse> recordLog(@Valid @RequestBody MaintenanceDtos.LogRequest req) {
        return ApiResponse.ok("Ghi nhận lịch sử bảo trì thành công", maintenanceService.recordLog(req));
    }
}
