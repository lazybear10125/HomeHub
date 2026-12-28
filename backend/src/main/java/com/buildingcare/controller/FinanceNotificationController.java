package com.buildingcare.controller;

import com.buildingcare.common.ApiResponse;
import com.buildingcare.common.PageResponse;
import com.buildingcare.dto.finance.FinanceNotificationDtos;
import com.buildingcare.entity.enums.FinanceNotificationStatus;
import com.buildingcare.service.FinanceNotificationService;
import com.buildingcare.service.ai.FinanceNotificationAiService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class FinanceNotificationController {

    private final FinanceNotificationAiService aiService;
    private final FinanceNotificationService financeNotificationService;

    @PostMapping("/finance/ai/analyze")
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTANT')")
    public ApiResponse<FinanceNotificationDtos.AiFinanceAnalysisResponse> analyzeFinance(
            @Valid @RequestBody FinanceNotificationDtos.AnalyzeFinanceRequest req) {
        return ApiResponse.ok(aiService.analyzeInvoices(req));
    }

    @PostMapping("/finance/notifications/preview")
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTANT')")
    public ApiResponse<FinanceNotificationDtos.FinanceNotificationPreviewResponse> preview(
            @Valid @RequestBody FinanceNotificationDtos.SaveFinanceNotificationRequest req) {
        return ApiResponse.ok(financeNotificationService.preview(req));
    }

    @PostMapping("/finance/notifications/draft")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTANT')")
    public ApiResponse<FinanceNotificationDtos.FinanceNotificationResponse> saveDraft(
            @Valid @RequestBody FinanceNotificationDtos.SaveFinanceNotificationRequest req) {
        return ApiResponse.ok("Đã lưu bản nháp thông báo tài chính", financeNotificationService.saveDraft(req));
    }

    @PostMapping("/finance/notifications/{id}/review")
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTANT')")
    public ApiResponse<FinanceNotificationDtos.FinanceNotificationResponse> markReviewed(@PathVariable Long id) {
        return ApiResponse.ok("Đã duyệt nội dung thông báo tài chính", financeNotificationService.markReviewed(id));
    }

    @PostMapping("/finance/notifications/send")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTANT')")
    public ApiResponse<FinanceNotificationDtos.FinanceNotificationResponse> send(
            @Valid @RequestBody FinanceNotificationDtos.SendFinanceNotificationRequest req) {
        return ApiResponse.ok("Đã gửi thông báo tài chính tới cư dân", financeNotificationService.sendNotification(req));
    }

    @GetMapping("/finance/notifications")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'ACCOUNTANT')")
    public ApiResponse<PageResponse<FinanceNotificationDtos.FinanceNotificationResponse>> list(
            @RequestParam(required = false) Integer billingMonth,
            @RequestParam(required = false) Integer billingYear,
            @RequestParam(required = false) FinanceNotificationStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        Pageable pageable = PageRequest.of(page, size);
        return ApiResponse.ok(financeNotificationService.listBatches(billingMonth, billingYear, status, pageable));
    }

    @GetMapping("/finance/notifications/stats")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'ACCOUNTANT')")
    public ApiResponse<FinanceNotificationDtos.FinanceNotificationStatsDto> stats() {
        return ApiResponse.ok(financeNotificationService.getStats());
    }

    @GetMapping("/resident/notifications")
    @PreAuthorize("hasRole('RESIDENT')")
    public ApiResponse<PageResponse<FinanceNotificationDtos.ResidentFinanceNotificationResponse>> residentList(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        Pageable pageable = PageRequest.of(page, size);
        return ApiResponse.ok(financeNotificationService.getResidentNotifications(pageable));
    }

    @GetMapping("/resident/notifications/{id}")
    @PreAuthorize("hasRole('RESIDENT')")
    public ApiResponse<FinanceNotificationDtos.ResidentFinanceNotificationResponse> residentDetail(
            @PathVariable Long id) {
        return ApiResponse.ok(financeNotificationService.getResidentNotificationDetail(id));
    }
}
