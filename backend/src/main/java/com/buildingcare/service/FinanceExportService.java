package com.buildingcare.service;

import com.buildingcare.dto.finance.FinanceDtos;
import com.buildingcare.entity.Invoice;
import com.buildingcare.entity.Payment;
import com.buildingcare.entity.enums.PaymentStatus;
import com.buildingcare.entity.enums.RoleCode;
import com.buildingcare.exception.BusinessException;
import com.buildingcare.exception.ResourceNotFoundException;
import com.buildingcare.repository.InvoiceRepository;
import com.buildingcare.repository.PaymentRepository;
import com.buildingcare.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class FinanceExportService {

    private final InvoiceRepository invoiceRepository;
    private final PaymentRepository paymentRepository;
    private final BuildingService buildingService;
    private final SettingService settingService;
    private final PdfDocumentService pdfDocumentService;
    private final ExcelExportService excelExportService;
    private final FinanceMapper financeMapper;

    @Transactional(readOnly = true)
    public String exportInvoicesCsv(Integer year, Integer month) {
        Pageable sorted = PageRequest.of(0, 10000,
                Sort.by(Sort.Direction.DESC, "billingYear", "billingMonth")
                        .and(Sort.by(Sort.Direction.ASC, "invoiceCode")));
        List<Invoice> invoices = invoiceRepository.searchInvoices(null, null, month, year, null, sorted).getContent();
        StringBuilder sb = new StringBuilder();
        sb.append("MaHoaDon,CanHo,KyThanhToan,HanThanhToan,TongTien,DaThanhToan,ConNo,TrangThai\n");
        for (Invoice i : invoices) {
            sb.append(escapeCsv(i.getInvoiceCode())).append(',')
                    .append(escapeCsv(i.getApartment().getApartmentCode())).append(',')
                    .append(i.getBillingMonth()).append('/').append(i.getBillingYear()).append(',')
                    .append(i.getDueDate()).append(',')
                    .append(i.getTotalAmount()).append(',')
                    .append(i.getPaidAmount()).append(',')
                    .append(i.getRemainingAmount()).append(',')
                    .append(i.getStatus().name()).append('\n');
        }
        return sb.toString();
    }

    @Transactional(readOnly = true)
    public byte[] exportInvoicesXlsx(Integer year, Integer month) {
        Pageable sorted = PageRequest.of(0, 10000,
                Sort.by(Sort.Direction.DESC, "billingYear", "billingMonth")
                        .and(Sort.by(Sort.Direction.ASC, "invoiceCode")));
        List<Invoice> invoices = invoiceRepository.searchInvoices(null, null, month, year, null, sorted).getContent();
        List<String> headers = List.of(
                "Ma hoa don", "Can ho", "Ky", "Han thanh toan", "Tong tien", "Da thu", "Con no", "Trang thai"
        );
        List<List<Object>> rows = invoices.stream()
                .map(i -> List.<Object>of(
                        i.getInvoiceCode(),
                        i.getApartment().getApartmentCode(),
                        i.getBillingMonth() + "/" + i.getBillingYear(),
                        i.getDueDate() != null ? i.getDueDate().toString() : "",
                        i.getTotalAmount(),
                        i.getPaidAmount(),
                        i.getRemainingAmount(),
                        i.getStatus().name()
                ))
                .toList();
        return excelExportService.exportSheet("HoaDon", headers, rows);
    }

    @Transactional(readOnly = true)
    public byte[] exportInvoicePdf(Long invoiceId) {
        FinanceDtos.InvoiceResponse dto = loadInvoiceDtoWithAccessCheck(invoiceId);
        return pdfDocumentService.renderInvoicePdf(dto);
    }

    @Transactional(readOnly = true)
    public byte[] exportInvoicePng(Long invoiceId) {
        FinanceDtos.InvoiceResponse dto = loadInvoiceDtoWithAccessCheck(invoiceId);
        return pdfDocumentService.renderInvoicePng(dto);
    }

    @Transactional(readOnly = true)
    public byte[] exportPaymentReceiptPdf(Long paymentId) {
        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy giao dịch thanh toán"));
        if (isResidentOnly()) {
            buildingService.requireResidentApartmentAccess(SecurityUtils.getCurrentUserId(), payment.getApartment().getId());
        }
        if (payment.getStatus() != PaymentStatus.CONFIRMED) {
            throw new BusinessException("Chỉ có thể xuất phiếu thu cho giao dịch đã được xác nhận");
        }
        String buildingName = settingService.getValue("BUILDING_NAME", "HomeHub BuildingCare");
        String buildingAddr = settingService.getValue("BUILDING_ADDRESS", "");

        List<String> lines = new ArrayList<>();
        lines.add("Don vi thu : " + buildingName);
        if (!buildingAddr.isBlank()) {
            lines.add("Dia chi    : " + buildingAddr);
        }
        lines.add("------------------------------------------------------------------------");
        lines.add("Ma phieu thu   : " + payment.getPaymentCode());
        lines.add("Ma hoa don     : " + payment.getInvoice().getInvoiceCode());
        lines.add("Can ho         : " + payment.getApartment().getApartmentCode());
        lines.add("So tien da thu : " + payment.getAmount().toPlainString() + " VND");
        lines.add("Phuong thuc    : " + payment.getPaymentMethod().name());
        if (payment.getTransactionReference() != null) {
            lines.add("Ma tham chieu  : " + payment.getTransactionReference());
        }
        lines.add("Thoi gian nop  : " + payment.getPaidAt());
        if (payment.getConfirmedBy() != null) {
            lines.add("Ke toan xac nhan: " + payment.getConfirmedBy().getFullName() + " (" + payment.getConfirmedAt() + ")");
        }
        if (payment.getNote() != null && !payment.getNote().isBlank()) {
            lines.add("Ghi chu        : " + payment.getNote());
        }
        return pdfDocumentService.renderTextDocument("PHIEU THU THANH TOAN - " + payment.getPaymentCode(), lines);
    }

    private FinanceDtos.InvoiceResponse loadInvoiceDtoWithAccessCheck(Long id) {
        Invoice invoice = invoiceRepository.findByIdWithDetails(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hóa đơn"));
        if (isResidentOnly()) {
            buildingService.requireResidentApartmentAccess(SecurityUtils.getCurrentUserId(), invoice.getApartment().getId());
        }
        return financeMapper.toInvoiceDto(invoice, true);
    }

    private boolean isResidentOnly() {
        return SecurityUtils.hasRole(RoleCode.RESIDENT)
                && !SecurityUtils.hasAnyRole(RoleCode.ADMIN, RoleCode.MANAGER, RoleCode.ACCOUNTANT);
    }

    private String escapeCsv(String v) {
        if (v == null) return "";
        String safe = ExcelExportService.neutralizeSpreadsheetFormula(v);
        if (safe.contains(",") || safe.contains("\"") || safe.contains("\n")) {
            return "\"" + safe.replace("\"", "\"\"") + "\"";
        }
        return safe;
    }
}
