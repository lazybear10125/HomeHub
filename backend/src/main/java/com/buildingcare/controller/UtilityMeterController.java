package com.buildingcare.controller;

import com.buildingcare.common.ApiResponse;
import com.buildingcare.dto.finance.FinanceDtos;
import com.buildingcare.dto.finance.UtilityDtos;
import com.buildingcare.entity.enums.UtilityReadingStatus;
import com.buildingcare.entity.enums.UtilityType;
import com.buildingcare.service.FinanceService;
import com.buildingcare.service.UtilityMeterService;
import com.buildingcare.service.UtilityTariffService;
import com.buildingcare.service.ai.UtilityMeterAiService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.List;

@RestController
@RequestMapping("/api/utility-readings")
@RequiredArgsConstructor
public class UtilityMeterController {

    private final UtilityMeterService utilityMeterService;
    private final UtilityMeterAiService utilityMeterAiService;
    private final UtilityTariffService utilityTariffService;
    private final FinanceService financeService;

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'ACCOUNTANT')")
    public ApiResponse<List<UtilityDtos.MeterReadingRowDto>> getPeriodReadings(
            @RequestParam int year,
            @RequestParam int month,
            @RequestParam(defaultValue = "ELECTRICITY") UtilityType utilityType,
            @RequestParam(required = false) Integer floorNumber,
            @RequestParam(required = false) UtilityReadingStatus status,
            @RequestParam(required = false) String keyword) {
        return ApiResponse.ok(utilityMeterService.getPeriodReadings(year, month, utilityType, floorNumber, status, keyword));
    }

    @GetMapping("/overview")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'ACCOUNTANT')")
    public ApiResponse<UtilityDtos.UtilityOverviewDto> getOverview(
            @RequestParam int year,
            @RequestParam int month,
            @RequestParam(defaultValue = "ELECTRICITY") UtilityType utilityType) {
        return ApiResponse.ok(utilityMeterService.getPeriodOverview(year, month, utilityType));
    }

    @PostMapping("/batch")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'ACCOUNTANT')")
    public ApiResponse<List<UtilityDtos.MeterReadingRowDto>> saveBatch(
            @Valid @RequestBody UtilityDtos.BatchMeterReadingRequest req) {
        return ApiResponse.ok("Lưu chỉ số điện/nước thành công", utilityMeterService.batchSaveReadings(req));
    }

    @PostMapping(value = "/ai-scan", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'ACCOUNTANT', 'TECHNICIAN')")
    public ApiResponse<UtilityDtos.AiMeterScanResponse> aiScanMeter(
            @RequestParam Long apartmentId,
            @RequestParam(defaultValue = "ELECTRICITY") UtilityType utilityType,
            @RequestParam int billingYear,
            @RequestParam int billingMonth,
            @RequestPart("file") MultipartFile file) {
        return ApiResponse.ok("Đã xử lý ảnh đồng hồ",
                utilityMeterAiService.scanMeterImage(apartmentId, utilityType, billingYear, billingMonth, file));
    }

    @PostMapping("/technician-submit")
    @PreAuthorize("hasRole('TECHNICIAN')")
    public ApiResponse<UtilityDtos.MeterReadingRowDto> technicianSubmit(
            @Valid @RequestBody UtilityDtos.TechnicianReadingRequest req) {
        return ApiResponse.ok("Đã gửi chỉ số chờ xác nhận", utilityMeterService.technicianSubmitReading(req));
    }

    @GetMapping("/my-tasks")
    @PreAuthorize("hasRole('TECHNICIAN')")
    public ApiResponse<List<UtilityDtos.MeterReadingRowDto>> technicianTasks(
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) Integer month,
            @RequestParam(required = false) UtilityType utilityType) {
        return ApiResponse.ok(utilityMeterService.getTechnicianTasks(year, month, utilityType));
    }

    @PostMapping("/{id}/confirm")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'ACCOUNTANT')")
    public ApiResponse<UtilityDtos.MeterReadingRowDto> confirmReading(
            @PathVariable Long id,
            @Valid @RequestBody UtilityDtos.ConfirmReadingRequest req) {
        return ApiResponse.ok("Xác nhận chỉ số thành công", utilityMeterService.confirmReading(id, req));
    }

    @PostMapping("/{id}/ai-analyze-anomaly")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'ACCOUNTANT', 'TECHNICIAN')")
    public ApiResponse<UtilityDtos.AiAnomalyAnalysisResponse> aiAnalyzeAnomaly(@PathVariable Long id) {
        return ApiResponse.ok("Đã phân tích cảnh báo tiêu thụ bất thường",
                utilityMeterAiService.analyzeConsumptionAnomaly(id));
    }

    @GetMapping("/periods")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'ACCOUNTANT')")
    public ApiResponse<List<UtilityDtos.BillingPeriodResponse>> listPeriods() {
        return ApiResponse.ok(utilityMeterService.listPeriods());
    }

    @PostMapping("/periods")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<UtilityDtos.BillingPeriodResponse> savePeriod(
            @Valid @RequestBody UtilityDtos.BillingPeriodRequest req) {
        return ApiResponse.ok("Đã tạo và đồng bộ danh sách chỉ số theo kỳ", utilityMeterService.saveAndGeneratePeriod(req));
    }

    @PatchMapping("/periods/{id}/lock")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")
    public ApiResponse<UtilityDtos.BillingPeriodResponse> lockPeriod(
            @PathVariable Long id,
            @RequestParam(defaultValue = "true") boolean lock) {
        return ApiResponse.ok(lock ? "Đã khóa kỳ ghi chỉ số" : "Đã mở khóa kỳ ghi chỉ số",
                utilityMeterService.togglePeriodLock(id, lock));
    }

    @PostMapping("/generate-invoices")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTANT')")
    public ApiResponse<FinanceDtos.BatchInvoiceResultDto> generateUtilityInvoices(
            @Valid @RequestBody UtilityDtos.GenerateUtilityInvoicesRequest req) {
        return ApiResponse.ok("Đã lập hóa đơn từ chỉ số điện/nước đã xác nhận",
                financeService.generateUtilityInvoicesForPeriod(req));
    }

    @GetMapping("/tariffs")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'ACCOUNTANT')")
    public ApiResponse<List<UtilityDtos.TariffResponse>> listTariffs() {
        return ApiResponse.ok(utilityTariffService.listTariffs());
    }

    @PostMapping("/tariffs")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTANT')")
    public ApiResponse<UtilityDtos.TariffResponse> createTariff(
            @Valid @RequestBody UtilityDtos.TariffRequest req) {
        return ApiResponse.ok("Tạo biểu giá thành công", utilityTariffService.createTariff(req));
    }

    @PutMapping("/tariffs/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTANT')")
    public ApiResponse<UtilityDtos.TariffResponse> updateTariff(
            @PathVariable Long id,
            @Valid @RequestBody UtilityDtos.TariffRequest req) {
        return ApiResponse.ok("Cập nhật biểu giá thành công", utilityTariffService.updateTariff(id, req));
    }

    @PatchMapping("/tariffs/{id}/status")
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTANT')")
    public ApiResponse<UtilityDtos.TariffResponse> toggleTariff(
            @PathVariable Long id,
            @RequestParam boolean active) {
        return ApiResponse.ok(active ? "Đã kích hoạt biểu giá" : "Đã ngừng áp dụng biểu giá",
                utilityTariffService.toggleTariffStatus(id, active));
    }

    @GetMapping("/tariffs/history")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'ACCOUNTANT')")
    public ApiResponse<List<UtilityDtos.TariffHistoryDto>> tariffHistory(
            @RequestParam(required = false) Long tariffId) {
        return ApiResponse.ok(utilityTariffService.getHistory(tariffId));
    }

    @GetMapping("/report")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'ACCOUNTANT')")
    public ApiResponse<UtilityDtos.UtilityReportDto> getReport(
            @RequestParam int year,
            @RequestParam int month,
            @RequestParam(defaultValue = "ELECTRICITY") UtilityType utilityType) {
        return ApiResponse.ok(utilityMeterService.getUtilityReport(year, month, utilityType));
    }

    @GetMapping("/export-xlsx")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'ACCOUNTANT')")
    public ResponseEntity<byte[]> exportXlsx(
            @RequestParam int year,
            @RequestParam int month,
            @RequestParam(defaultValue = "ELECTRICITY") UtilityType utilityType) {
        byte[] bytes = utilityMeterService.exportUtilityReportXlsx(year, month, utilityType);
        String filename = "chi-so-" + utilityType.name().toLowerCase() + "-" + month + "-" + year + ".xlsx";
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(filename, StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .body(bytes);
    }

    @GetMapping("/my")
    @PreAuthorize("hasRole('RESIDENT')")
    public ApiResponse<List<UtilityDtos.MeterReadingRowDto>> myReadings() {
        return ApiResponse.ok(utilityMeterService.getMyReadings());
    }
}
