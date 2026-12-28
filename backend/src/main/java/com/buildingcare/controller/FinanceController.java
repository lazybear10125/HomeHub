package com.buildingcare.controller;

import com.buildingcare.common.ApiResponse;
import com.buildingcare.common.PageResponse;
import com.buildingcare.dto.finance.FinanceDtos;
import com.buildingcare.entity.enums.InvoiceStatus;
import com.buildingcare.entity.enums.PaymentMethod;
import com.buildingcare.entity.enums.PaymentStatus;
import com.buildingcare.service.FinanceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class FinanceController {

    private final FinanceService financeService;

    // --- Fees ---

    @GetMapping("/fees")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'ACCOUNTANT', 'RESIDENT')")
    public ApiResponse<List<FinanceDtos.FeeTypeResponse>> listFees(@RequestParam(defaultValue = "false") boolean onlyActive) {
        return ApiResponse.ok(financeService.getAllFeeTypes(onlyActive));
    }

    @PostMapping("/fees")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTANT')")
    public ApiResponse<FinanceDtos.FeeTypeResponse> createFee(@Valid @RequestBody FinanceDtos.FeeTypeRequest req) {
        return ApiResponse.ok("Thêm loại phí thành công", financeService.createFeeType(req));
    }

    @PutMapping("/fees/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTANT')")
    public ApiResponse<FinanceDtos.FeeTypeResponse> updateFee(@PathVariable Long id,
                                                              @Valid @RequestBody FinanceDtos.FeeTypeRequest req) {
        return ApiResponse.ok("Cập nhật loại phí thành công", financeService.updateFeeType(id, req));
    }

    // --- Invoices ---

    @GetMapping("/invoices")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'ACCOUNTANT')")
    public ApiResponse<PageResponse<FinanceDtos.InvoiceResponse>> listInvoices(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long apartmentId,
            @RequestParam(required = false) Integer billingMonth,
            @RequestParam(required = false) Integer billingYear,
            @RequestParam(required = false) InvoiceStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "billingYear", "billingMonth", "createdAt"));
        return ApiResponse.ok(financeService.searchInvoices(keyword, apartmentId, billingMonth, billingYear, status, pageable));
    }

    @GetMapping("/invoices/my")
    @PreAuthorize("hasRole('RESIDENT')")
    public ApiResponse<List<FinanceDtos.InvoiceResponse>> myInvoices() {
        return ApiResponse.ok(financeService.getMyInvoices());
    }

    @GetMapping("/invoices/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'ACCOUNTANT', 'RESIDENT')")
    public ApiResponse<FinanceDtos.InvoiceResponse> getInvoice(@PathVariable Long id) {
        return ApiResponse.ok(financeService.getInvoiceById(id));
    }

    @PostMapping("/invoices")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTANT')")
    public ApiResponse<FinanceDtos.InvoiceResponse> createInvoice(@Valid @RequestBody FinanceDtos.CreateInvoiceRequest req) {
        return ApiResponse.ok("Tạo hóa đơn thành công", financeService.createInvoice(req));
    }

    @PutMapping("/invoices/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTANT')")
    public ApiResponse<FinanceDtos.InvoiceResponse> updateInvoice(@PathVariable Long id,
                                                                  @Valid @RequestBody FinanceDtos.UpdateInvoiceRequest req) {
        return ApiResponse.ok("Cập nhật hóa đơn thành công", financeService.updateInvoice(id, req));
    }

    @PostMapping("/invoices/{id}/cancel")
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTANT')")
    public ApiResponse<FinanceDtos.InvoiceResponse> cancelInvoice(@PathVariable Long id,
                                                                  @Valid @RequestBody FinanceDtos.CancelInvoiceRequest req) {
        return ApiResponse.ok("Đã hủy hóa đơn", financeService.cancelInvoice(id, req));
    }

    private static final Object BATCH_LOCK = new Object();

    @PostMapping("/invoices/generate-batch")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTANT')")
    public ApiResponse<FinanceDtos.BatchInvoiceResultDto> generateBatch(
            @Valid @RequestBody FinanceDtos.GenerateBatchInvoiceRequest req) {
        synchronized (BATCH_LOCK) {
            return ApiResponse.ok("Hoàn tất tạo hóa đơn hàng loạt", financeService.generateBatchInvoices(req));
        }
    }

    @PostMapping("/invoices/mark-overdue")
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTANT')")
    public ApiResponse<Map<String, Integer>> markOverdue() {
        int updated = financeService.markOverdueInvoices();
        return ApiResponse.ok("Đã cập nhật hóa đơn quá hạn", Map.of("updatedCount", updated));
    }

    // --- Payments & Payment Accounts ---

    @GetMapping("/payments")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'ACCOUNTANT')")
    public ApiResponse<PageResponse<FinanceDtos.PaymentResponse>> listPayments(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) PaymentStatus status,
            @RequestParam(required = false) PaymentMethod method,
            @RequestParam(required = false) Long apartmentId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        return ApiResponse.ok(financeService.searchPayments(keyword, status, method, apartmentId, pageable));
    }

    @PostMapping("/payments")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTANT', 'RESIDENT')")
    public ApiResponse<FinanceDtos.PaymentResponse> createPayment(@Valid @RequestBody FinanceDtos.CreatePaymentRequest req) {
        return ApiResponse.ok("Ghi nhận yêu cầu thanh toán thành công", financeService.createPayment(req));
    }

    @PostMapping("/payments/{id}/confirm")
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTANT')")
    public ApiResponse<FinanceDtos.PaymentResponse> confirmPayment(@PathVariable Long id) {
        return ApiResponse.ok("Đã xác nhận thanh toán", financeService.confirmPayment(id));
    }

    @PostMapping("/payments/{id}/reject")
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTANT')")
    public ApiResponse<FinanceDtos.PaymentResponse> rejectPayment(
            @PathVariable Long id,
            @Valid @RequestBody FinanceDtos.RejectPaymentRequest req) {
        return ApiResponse.ok("Đã từ chối thanh toán", financeService.rejectPayment(id, req));
    }

    @GetMapping("/payment-accounts")
    @PreAuthorize("hasAnyRole('ADMIN', 'MANAGER', 'ACCOUNTANT', 'RESIDENT')")
    public ApiResponse<List<FinanceDtos.PaymentAccountDto>> getPaymentAccounts() {
        return ApiResponse.ok(financeService.getPaymentAccounts());
    }

    @PostMapping("/payment-accounts")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTANT')")
    public ApiResponse<FinanceDtos.PaymentAccountDto> createPaymentAccount(
            @Valid @RequestBody FinanceDtos.PaymentAccountRequest req) {
        return ApiResponse.ok("Thêm tài khoản ngân hàng thành công", financeService.savePaymentAccount(null, req));
    }

    @PutMapping("/payment-accounts/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'ACCOUNTANT')")
    public ApiResponse<FinanceDtos.PaymentAccountDto> updatePaymentAccount(
            @PathVariable Long id,
            @Valid @RequestBody FinanceDtos.PaymentAccountRequest req) {
        return ApiResponse.ok("Cập nhật tài khoản ngân hàng thành công", financeService.savePaymentAccount(id, req));
    }
}
