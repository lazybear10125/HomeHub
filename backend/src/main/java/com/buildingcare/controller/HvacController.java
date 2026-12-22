package com.buildingcare.controller;

import com.buildingcare.common.ApiResponse;
import com.buildingcare.common.PageResponse;
import com.buildingcare.dto.hvac.HvacDtos;
import com.buildingcare.entity.enums.HvacAnomalyStatus;
import com.buildingcare.entity.enums.HvacMaintenanceStatus;
import com.buildingcare.service.hvac.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/hvac")
@RequiredArgsConstructor
public class HvacController {

    private final HvacDashboardService dashboardService;
    private final HvacSimulationService simulationService;
    private final HvacScheduleService scheduleService;
    private final HvacAiService aiService;
    private final HvacAnomalyService anomalyService;
    private final HvacMaintenanceService maintenanceService;

    // --- Dashboard & Monitoring ---

    @GetMapping("/dashboard")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'TECHNICIAN')")
    public ApiResponse<HvacDtos.DashboardResponse> getDashboard(
            @RequestParam(defaultValue = "24") int limit,
            @RequestParam(defaultValue = "DAY") String period) {
        return ApiResponse.ok(dashboardService.getDashboard(limit, period));
    }

    @GetMapping("/analytics/overview")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<HvacDtos.ManagerAnalyticsResponse> getManagerAnalytics(
            @RequestParam(defaultValue = "DAY") String period) {
        return ApiResponse.ok(dashboardService.getManagerAnalytics(period));
    }

    @GetMapping("/current-state")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'TECHNICIAN')")
    public ApiResponse<HvacDtos.SimulationStateResponse> getCurrentState() {
        return ApiResponse.ok(simulationService.getCurrentState());
    }

    @GetMapping("/sensor-data")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'TECHNICIAN')")
    public ApiResponse<List<HvacDtos.SensorDataResponse>> getSensorData(
            @RequestParam(defaultValue = "30") int limit,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to) {
        return ApiResponse.ok(simulationService.getSensorHistory(limit, from, to));
    }

    @GetMapping("/history")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'TECHNICIAN')")
    public ApiResponse<PageResponse<HvacDtos.OperationHistoryResponse>> getOperationHistory(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size) {
        return ApiResponse.ok(aiService.listOperationHistory(PageRequest.of(page, size)));
    }

    // --- Configuration ---

    @GetMapping("/configuration")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'TECHNICIAN')")
    public ApiResponse<HvacDtos.ConfigurationResponse> getConfiguration() {
        return ApiResponse.ok(simulationService.getCurrentState().getConfiguration());
    }

    @PutMapping("/configuration")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<HvacDtos.ConfigurationResponse> updateConfiguration(
            @Valid @RequestBody HvacDtos.ConfigurationUpdateRequest req) {
        return ApiResponse.ok("Cập nhật cấu hình HVAC thành công", simulationService.updateConfiguration(req));
    }

    // --- Operating Schedules ---

    @GetMapping("/schedules")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'TECHNICIAN')")
    public ApiResponse<List<HvacDtos.ScheduleResponse>> listSchedules() {
        return ApiResponse.ok(scheduleService.listAll());
    }

    @PostMapping("/schedules")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<HvacDtos.ScheduleResponse> createSchedule(@Valid @RequestBody HvacDtos.ScheduleRequest req) {
        return ApiResponse.ok("Tạo lịch vận hành thành công", scheduleService.create(req));
    }

    @PutMapping("/schedules/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<HvacDtos.ScheduleResponse> updateSchedule(
            @PathVariable Long id,
            @Valid @RequestBody HvacDtos.ScheduleRequest req) {
        return ApiResponse.ok("Cập nhật lịch vận hành thành công", scheduleService.update(id, req));
    }

    @DeleteMapping("/schedules/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<Void> deleteSchedule(@PathVariable Long id) {
        scheduleService.delete(id);
        return ApiResponse.ok("Đã xóa lịch vận hành", null);
    }

    // --- Simulation Controls ---

    @PostMapping("/simulation/start")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<HvacDtos.SimulationStateResponse> startSimulation() {
        return ApiResponse.ok("Đã bật mô phỏng HVAC", simulationService.startSimulation());
    }

    @PostMapping("/simulation/stop")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<HvacDtos.SimulationStateResponse> stopSimulation() {
        return ApiResponse.ok("Đã tạm dừng mô phỏng HVAC", simulationService.stopSimulation());
    }

    @PostMapping("/simulation/step")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<HvacDtos.SimulationStateResponse> stepSimulation() {
        simulationService.stepSimulationTick();
        return ApiResponse.ok("Đã tiến thêm 1 bước mô phỏng", simulationService.getCurrentState());
    }

    @PostMapping("/simulation/reset")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<HvacDtos.SimulationStateResponse> resetSimulation() {
        return ApiResponse.ok("Đã đặt lại mô phỏng HVAC", simulationService.resetSimulation());
    }

    @PutMapping("/simulation/speed")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<HvacDtos.SimulationStateResponse> updateSpeed(
            @Valid @RequestBody HvacDtos.SimulationSpeedRequest req) {
        return ApiResponse.ok("Đã cập nhật tốc độ mô phỏng", simulationService.updateSpeed(req.getSpeed()));
    }

    @PutMapping("/simulation/scenario")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<HvacDtos.SimulationStateResponse> updateScenario(
            @Valid @RequestBody HvacDtos.SimulationScenarioRequest req) {
        return ApiResponse.ok("Đã chuyển kịch bản mô phỏng", simulationService.updateScenario(req.getScenario()));
    }

    // --- AI Smart HVAC ---

    @PostMapping("/ai/analyze")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<HvacDtos.AiAnalyzeResponse> analyzeEnvironment() {
        return ApiResponse.ok(aiService.analyzeCurrentEnvironment());
    }

    @PostMapping("/ai/recommend")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<HvacDtos.AiRecommendationResponse> recommend() {
        return ApiResponse.ok("Đã tạo đề xuất tối ưu từ AI", aiService.generateRecommendation(true));
    }

    @PostMapping("/ai/apply")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<HvacDtos.AiRecommendationResponse> applyRecommendation(
            @RequestBody(required = false) HvacDtos.ApplyAiRecommendationRequest req) {
        return ApiResponse.ok("Đã áp dụng cấu hình AI cho mô phỏng HVAC",
                aiService.applyRecommendation(req != null ? req.getRecommendationId() : null));
    }

    @PutMapping("/ai/mode")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<HvacDtos.ConfigurationResponse> updateAiMode(
            @Valid @RequestBody HvacDtos.AiModeRequest req) {
        return ApiResponse.ok("Đã cập nhật chế độ AI", simulationService.updateControlMode(req.getControlMode()));
    }

    @GetMapping("/ai/history")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'TECHNICIAN')")
    public ApiResponse<PageResponse<HvacDtos.AiRecommendationResponse>> listAiHistory(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.ok(aiService.listRecommendations(PageRequest.of(page, size)));
    }

    @GetMapping("/ai/anomalies")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'TECHNICIAN')")
    public ApiResponse<PageResponse<HvacDtos.AnomalyResponse>> listAnomalies(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.ok(anomalyService.listAnomalies(PageRequest.of(page, size)));
    }

    @PatchMapping("/ai/anomalies/{id}/status")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'TECHNICIAN')")
    public ApiResponse<HvacDtos.AnomalyResponse> updateAnomalyStatus(
            @PathVariable Long id,
            @RequestBody Map<String, String> body) {
        HvacAnomalyStatus status = HvacAnomalyStatus.valueOf(body.getOrDefault("status", "ACKNOWLEDGED").toUpperCase());
        return ApiResponse.ok("Đã cập nhật trạng thái cảnh báo", anomalyService.updateStatus(id, status));
    }

    // --- HVAC Maintenance ---

    @GetMapping("/maintenance")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'TECHNICIAN', 'ACCOUNTANT')")
    public ApiResponse<PageResponse<HvacDtos.MaintenancePlanResponse>> listMaintenancePlans(
            @RequestParam(required = false) Long equipmentId,
            @RequestParam(required = false) HvacMaintenanceStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        Pageable pageable = PageRequest.of(page, size);
        return ApiResponse.ok(maintenanceService.searchPlans(equipmentId, status, fromDate, toDate, pageable));
    }

    @GetMapping("/maintenance/alerts")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'TECHNICIAN')")
    public ApiResponse<List<HvacDtos.MaintenancePlanResponse>> listMaintenanceAlerts() {
        return ApiResponse.ok(maintenanceService.listDueAlerts());
    }

    @PostMapping("/maintenance")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<HvacDtos.MaintenancePlanResponse> createMaintenancePlan(
            @Valid @RequestBody HvacDtos.MaintenancePlanRequest req) {
        return ApiResponse.ok("Đã tạo kế hoạch bảo trì HVAC", maintenanceService.createPlan(req));
    }

    @PutMapping("/maintenance/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'TECHNICIAN')")
    public ApiResponse<HvacDtos.MaintenancePlanResponse> updateMaintenancePlan(
            @PathVariable Long id,
            @Valid @RequestBody HvacDtos.MaintenancePlanRequest req) {
        return ApiResponse.ok("Đã cập nhật kế hoạch bảo trì HVAC", maintenanceService.updatePlan(id, req));
    }

    @DeleteMapping("/maintenance/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<Void> cancelMaintenancePlan(@PathVariable Long id) {
        maintenanceService.cancelPlan(id);
        return ApiResponse.ok("Đã hủy kế hoạch bảo trì", null);
    }

    @GetMapping("/maintenance/history")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'TECHNICIAN', 'ACCOUNTANT')")
    public ApiResponse<PageResponse<HvacDtos.MaintenanceHistoryResponse>> listMaintenanceHistory(
            @RequestParam(required = false) Long equipmentId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.ok(maintenanceService.listHistory(equipmentId, PageRequest.of(page, size)));
    }

    @PostMapping("/maintenance/history")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'TECHNICIAN')")
    public ApiResponse<HvacDtos.MaintenanceHistoryResponse> recordMaintenanceResult(
            @Valid @RequestBody HvacDtos.RecordMaintenanceResultRequest req) {
        return ApiResponse.ok("Đã ghi nhận kết quả bảo trì HVAC", maintenanceService.recordResult(req));
    }
}
