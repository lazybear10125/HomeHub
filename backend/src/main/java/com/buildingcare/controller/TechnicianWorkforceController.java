package com.buildingcare.controller;

import com.buildingcare.common.ApiResponse;
import com.buildingcare.dto.technician.TechnicianWorkforceDtos;
import com.buildingcare.service.TechnicianWorkforceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/technicians")
@RequiredArgsConstructor
public class TechnicianWorkforceController {

    private final TechnicianWorkforceService workforceService;

    @GetMapping("/team-overview")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<TechnicianWorkforceDtos.TeamOverviewResponse> teamOverview() {
        return ApiResponse.ok(workforceService.getTeamOverview());
    }

    @GetMapping("/teams")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'TECHNICIAN')")
    public ApiResponse<List<TechnicianWorkforceDtos.TeamDto>> listTeams() {
        return ApiResponse.ok(workforceService.listTeams());
    }

    @PutMapping("/{id}/profile")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<TechnicianWorkforceDtos.TechnicianSummaryDto> updateProfile(
            @PathVariable Long id,
            @Valid @RequestBody TechnicianWorkforceDtos.UpdateTechnicianProfileRequest req) {
        return ApiResponse.ok("Đã cập nhật hồ sơ kỹ thuật viên", workforceService.updateProfile(id, req));
    }

    @PostMapping("/recommend")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<TechnicianWorkforceDtos.RecommendationResponse> recommend(
            @RequestBody TechnicianWorkforceDtos.RecommendTechniciansRequest req) {
        return ApiResponse.ok(workforceService.recommendTechnicians(req));
    }

    @PostMapping("/assign-work-order")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<List<TechnicianWorkforceDtos.AssignmentLogDto>> assignWorkOrder(
            @Valid @RequestBody TechnicianWorkforceDtos.AssignWorkOrderRequest req) {
        return ApiResponse.ok("Đã phân công công việc thành công", workforceService.assignWorkOrder(req));
    }

    @GetMapping("/work-orders/{complaintId}/logs")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'TECHNICIAN')")
    public ApiResponse<List<TechnicianWorkforceDtos.AssignmentLogDto>> assignmentLogs(
            @PathVariable Long complaintId) {
        return ApiResponse.ok(workforceService.getAssignmentLogs(complaintId));
    }

    @GetMapping("/kanban")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'TECHNICIAN')")
    public ApiResponse<TechnicianWorkforceDtos.KanbanBoardResponse> kanban(
            @RequestParam(required = false) Long technicianId) {
        return ApiResponse.ok(workforceService.getKanbanBoard(technicianId));
    }

    @PatchMapping("/kanban/{sourceType}/{sourceId}/stage")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'TECHNICIAN')")
    public ApiResponse<TechnicianWorkforceDtos.KanbanItemDto> updateKanbanStage(
            @PathVariable String sourceType,
            @PathVariable Long sourceId,
            @Valid @RequestBody TechnicianWorkforceDtos.UpdateKanbanStageRequest req) {
        return ApiResponse.ok("Đã cập nhật trạng thái công việc", workforceService.updateKanbanStage(sourceType, sourceId, req));
    }
}
