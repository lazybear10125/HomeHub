package com.buildingcare.controller;

import com.buildingcare.common.ApiResponse;
import com.buildingcare.dto.dashboard.DashboardDtos;
import com.buildingcare.dto.finance.FinanceDtos;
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
    public ApiResponse<DashboardDtos.AccountantDashboardDto> financialReport(
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) Integer month) {
        return ApiResponse.ok(dashboardService.getFinancialReport(year, month));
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

    @GetMapping("/reports/invoices/export-xlsx")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'ACCOUNTANT')")
    public ResponseEntity<byte[]> exportInvoicesXlsx(@RequestParam(required = false) Integer year,
                                                     @RequestParam(required = false) Integer month) {
        byte[] bytes = financeService.exportInvoicesXlsx(year, month);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=bao-cao-hoa-don.xlsx")
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(bytes);
    }

    @GetMapping("/invoices/{id}/pdf")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'ACCOUNTANT', 'RESIDENT')")
    public ResponseEntity<byte[]> downloadInvoicePdf(@PathVariable Long id) {
        FinanceDtos.InvoiceResponse dto = financeService.getInvoiceById(id);
        byte[] pdf = financeService.exportInvoicePdf(id);
        String safeCode = sanitizeFilenamePart(dto.getInvoiceCode());
        String safeApt = sanitizeFilenamePart(dto.getApartmentCode());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"HOADON_" + safeCode + "_" + safeApt + ".pdf\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }

    @GetMapping("/invoices/{id}/png")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'ACCOUNTANT', 'RESIDENT')")
    public ResponseEntity<byte[]> downloadInvoicePng(@PathVariable Long id) {
        FinanceDtos.InvoiceResponse dto = financeService.getInvoiceById(id);
        byte[] png = financeService.exportInvoicePng(id);
        String safeCode = sanitizeFilenamePart(dto.getInvoiceCode());
        String safeApt = sanitizeFilenamePart(dto.getApartmentCode());
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"HOADON_" + safeCode + "_" + safeApt + ".png\"")
                .contentType(MediaType.IMAGE_PNG)
                .body(png);
    }

    private String sanitizeFilenamePart(String val) {
        return (val != null ? val : "NA").replaceAll("[^a-zA-Z0-9._-]", "_");
    }

    @GetMapping("/payments/{id}/receipt/pdf")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'ACCOUNTANT', 'RESIDENT')")
    public ResponseEntity<byte[]> downloadPaymentReceiptPdf(@PathVariable Long id) {
        byte[] pdf = financeService.exportPaymentReceiptPdf(id);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=phieu-thu-" + id + ".pdf")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }
}
