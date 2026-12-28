package com.buildingcare.controller;

import com.buildingcare.common.ApiResponse;
import com.buildingcare.common.PageResponse;
import com.buildingcare.dto.inspection.InspectionDtos;
import com.buildingcare.entity.enums.InspectionStatus;
import com.buildingcare.entity.enums.InspectionWorkType;
import com.buildingcare.service.InspectionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.util.List;

@RestController
@RequestMapping("/api/inspections")
@RequiredArgsConstructor
public class InspectionController {

    private final InspectionService inspectionService;

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'TECHNICIAN')")
    public ApiResponse<PageResponse<InspectionDtos.InspectionResponse>> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) InspectionStatus status,
            @RequestParam(required = false) InspectionWorkType workType,
            @RequestParam(required = false) Long floorId,
            @RequestParam(required = false) Long assetId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        Pageable pageable = PageRequest.of(page, size);
        return ApiResponse.ok(inspectionService.search(keyword, status, workType, floorId, assetId, pageable));
    }

    @GetMapping("/statistics")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'TECHNICIAN')")
    public ApiResponse<InspectionDtos.StatisticsResponse> statistics() {
        return ApiResponse.ok(inspectionService.getStatistics());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'TECHNICIAN')")
    public ApiResponse<InspectionDtos.InspectionResponse> detail(@PathVariable Long id) {
        return ApiResponse.ok(inspectionService.getDetail(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'TECHNICIAN')")
    public ApiResponse<InspectionDtos.InspectionResponse> create(
            @Valid @RequestBody InspectionDtos.CreateInspectionRequest req) {
        return ApiResponse.ok("Tạo yêu cầu nghiệm thu thành công", inspectionService.create(req));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'TECHNICIAN')")
    public ApiResponse<InspectionDtos.InspectionResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody InspectionDtos.UpdateInspectionRequest req) {
        return ApiResponse.ok("Cập nhật yêu cầu nghiệm thu thành công", inspectionService.update(id, req));
    }

    @PostMapping("/{id}/checklist")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'TECHNICIAN')")
    public ApiResponse<List<InspectionDtos.ChecklistItemResponse>> generateChecklist(
            @PathVariable Long id,
            @RequestBody(required = false) InspectionDtos.GenerateChecklistRequest req) {
        return ApiResponse.ok("Đã tạo checklist kiểm tra nghiệm thu", inspectionService.generateOrUpdateChecklist(id, req));
    }

    @PutMapping("/{id}/checklist-results")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'TECHNICIAN')")
    public ApiResponse<InspectionDtos.InspectionResponse> saveChecklistResults(
            @PathVariable Long id,
            @Valid @RequestBody InspectionDtos.ChecklistResultUpdateRequest req) {
        return ApiResponse.ok("Đã lưu kết quả kiểm tra", inspectionService.saveChecklistResults(id, req));
    }

    @PostMapping("/{id}/ai-analysis")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'TECHNICIAN')")
    public ApiResponse<InspectionDtos.AiAnalysisResponse> runAiAnalysis(@PathVariable Long id) {
        return ApiResponse.ok("AI đã hoàn tất phân tích kết quả kiểm tra", inspectionService.runAiAnalysis(id));
    }

    @GetMapping("/{id}/ai-analysis")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'TECHNICIAN')")
    public ApiResponse<List<InspectionDtos.AiAnalysisResponse>> getAiAnalyses(@PathVariable Long id) {
        return ApiResponse.ok(inspectionService.getAiAnalyses(id));
    }

    @PostMapping("/{id}/submit")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'TECHNICIAN')")
    public ApiResponse<InspectionDtos.InspectionResponse> submit(@PathVariable Long id) {
        return ApiResponse.ok("Đã gửi hồ sơ nghiệm thu lên Manager phê duyệt", inspectionService.submitForApproval(id));
    }

    @GetMapping("/{id}/acceptance-records")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'TECHNICIAN')")
    public ApiResponse<List<InspectionDtos.AcceptanceRecordResponse>> getAcceptanceRecords(@PathVariable Long id) {
        return ApiResponse.ok(inspectionService.getAcceptanceRecords(id));
    }

    @PutMapping("/{id}/acceptance-record")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<InspectionDtos.AcceptanceRecordResponse> updateAcceptanceRecord(
            @PathVariable Long id,
            @Valid @RequestBody InspectionDtos.UpdateAcceptanceRecordRequest req) {
        return ApiResponse.ok("Đã cập nhật biên bản nghiệm thu", inspectionService.updateAcceptanceRecord(id, req));
    }

    @GetMapping("/{id}/acceptance-record/pdf")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'TECHNICIAN')")
    public ResponseEntity<byte[]> exportAcceptanceRecordPdf(@PathVariable Long id) {
        byte[] pdf = inspectionService.exportAcceptanceRecordPdf(id);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDisposition(ContentDisposition.attachment()
                .filename("bien-ban-nghiem-thu-" + id + ".pdf", StandardCharsets.UTF_8)
                .build());
        return ResponseEntity.ok().headers(headers).body(pdf);
    }

    @PostMapping("/{id}/approve")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<InspectionDtos.InspectionResponse> approve(
            @PathVariable Long id,
            @RequestBody(required = false) InspectionDtos.ManagerDecisionRequest req) {
        return ApiResponse.ok("Đã phê duyệt nghiệm thu", inspectionService.approve(id, req));
    }

    @PostMapping("/{id}/reject")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<InspectionDtos.InspectionResponse> reject(
            @PathVariable Long id,
            @RequestBody(required = false) InspectionDtos.ManagerDecisionRequest req) {
        return ApiResponse.ok("Đã từ chối nghiệm thu", inspectionService.reject(id, req));
    }

    @PostMapping("/{id}/request-rework")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<InspectionDtos.InspectionResponse> requestRework(
            @PathVariable Long id,
            @Valid @RequestBody InspectionDtos.ReworkDecisionRequest req) {
        return ApiResponse.ok("Đã gửi yêu cầu khắc phục và kiểm tra lại", inspectionService.requestRework(id, req));
    }

    @GetMapping("/{id}/history")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'TECHNICIAN')")
    public ApiResponse<List<InspectionDtos.HistoryResponse>> getHistory(@PathVariable Long id) {
        return ApiResponse.ok(inspectionService.getHistory(id));
    }
}
