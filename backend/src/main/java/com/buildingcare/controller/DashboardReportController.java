package com.buildingcare.controller;

import com.buildingcare.common.ApiResponse;
import com.buildingcare.dto.dashboard.DashboardDtos;
import com.buildingcare.service.DashboardService;
import com.buildingcare.service.FinanceService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class DashboardReportController {

    private final DashboardService dashboardService;
    private final FinanceService financeService;

    @GetMapping("/dashboard/admin")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<DashboardDtos.AdminDashboardDto> adminDashboard() {
        return ApiResponse.ok(dashboardService.getAdminDashboard());
    }

    @GetMapping("/dashboard/accountant")
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTANT')")
    public ApiResponse<DashboardDtos.AccountantDashboardDto> accountantDashboard() {
        return ApiResponse.ok(dashboardService.getAccountantDashboard());
    }

    @GetMapping("/dashboard/technician")
    @PreAuthorize("hasRole('TECHNICIAN')")
    public ApiResponse<DashboardDtos.TechnicianDashboardDto> technicianDashboard() {
        return ApiResponse.ok(dashboardService.getTechnicianDashboard());
    }

    @GetMapping("/dashboard/resident")
    @PreAuthorize("hasRole('RESIDENT')")
    public ApiResponse<DashboardDtos.ResidentDashboardDto> residentDashboard() {
        return ApiResponse.ok(dashboardService.getResidentDashboard());
    }

    @GetMapping("/reports/financial")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'ACCOUNTANT')")
    public ApiResponse<DashboardDtos.AccountantDashboardDto> financialReport() {
        return ApiResponse.ok(dashboardService.getAccountantDashboard());
    }

    @GetMapping("/reports/invoices/export")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'ACCOUNTANT')")
    public ResponseEntity<byte[]> exportInvoicesCsv(@RequestParam(required = false) Integer year,
                                                    @RequestParam(required = false) Integer month) {
        String csv = "\uFEFF" + financeService.exportInvoicesCsv(year, month);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=bao-cao-hoa-don.csv")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(csv.getBytes(StandardCharsets.UTF_8));
    }
}
