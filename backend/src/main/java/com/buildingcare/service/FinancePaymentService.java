package com.buildingcare.service;

import com.buildingcare.common.PageResponse;
import com.buildingcare.dto.finance.FinanceDtos;
import com.buildingcare.entity.Invoice;
import com.buildingcare.entity.Payment;
import com.buildingcare.entity.PaymentAccount;
import com.buildingcare.entity.User;
import com.buildingcare.entity.enums.*;
import com.buildingcare.exception.BusinessException;
import com.buildingcare.exception.ConflictException;
import com.buildingcare.exception.ForbiddenException;
import com.buildingcare.exception.ResourceNotFoundException;
import com.buildingcare.repository.InvoiceRepository;
import com.buildingcare.repository.PaymentAccountRepository;
import com.buildingcare.repository.PaymentRepository;
import com.buildingcare.repository.UserRepository;
import com.buildingcare.security.SecurityUtils;
import com.buildingcare.service.integrations.SyncChangeEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class FinancePaymentService {

    private final InvoiceRepository invoiceRepository;
    private final PaymentRepository paymentRepository;
    private final PaymentAccountRepository paymentAccountRepository;
    private final UserRepository userRepository;
    private final BuildingService buildingService;
    private final SettingService settingService;
    private final NotificationService notificationService;
    private final ActivityLogService activityLogService;
    private final ApplicationEventPublisher eventPublisher;
    private final FinanceMapper financeMapper;

    @Transactional(readOnly = true)
    public PageResponse<FinanceDtos.PaymentResponse> searchPayments(String keyword,
                                                                  PaymentStatus status,
                                                                  PaymentMethod method,
                                                                  Long apartmentId,
                                                                  Pageable pageable) {
        String kw = (keyword == null || keyword.isBlank()) ? null : keyword.trim();
        Page<Payment> page = paymentRepository.searchPayments(kw, status, method, apartmentId, pageable);
        return PageResponse.from(page, financeMapper::toPaymentDto);
    }

    @Transactional
    public FinanceDtos.PaymentResponse createPayment(FinanceDtos.CreatePaymentRequest req) {
        Invoice invoice = invoiceRepository.findByIdForUpdate(req.getInvoiceId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hóa đơn"));

        Long userId = SecurityUtils.getCurrentUserId();
        User actor = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng"));

        boolean isResident = isResidentOnly();
        if (isResident) {
            buildingService.requireResidentApartmentAccess(userId, invoice.getApartment().getId());
            if (req.getPaymentMethod() != PaymentMethod.BANK_TRANSFER) {
                throw new ForbiddenException("Cư dân chỉ có thể gửi chứng từ thanh toán chuyển khoản");
            }
        }

        if (invoice.getStatus() == InvoiceStatus.CANCELLED) {
            throw new BusinessException("Không thể thanh toán cho hóa đơn đã hủy");
        }
        if (invoice.getStatus() == InvoiceStatus.PAID || invoice.getRemainingAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("Hóa đơn đã được thanh toán đầy đủ");
        }

        boolean allowPartial = Boolean.parseBoolean(settingService.getValue("ALLOW_PARTIAL_PAYMENT", "true"));
        if (!allowPartial && req.getAmount().compareTo(invoice.getRemainingAmount()) != 0) {
            throw new BusinessException("Hệ thống yêu cầu thanh toán toàn bộ số tiền còn lại: " + invoice.getRemainingAmount());
        }

        if (req.getAmount().compareTo(invoice.getRemainingAmount()) > 0) {
            throw new BusinessException("Số tiền thanh toán không được vượt quá công nợ còn lại của hóa đơn");
        }

        BigDecimal minPartial = new BigDecimal("1000.00");
        if (req.getAmount().compareTo(minPartial) < 0
                && req.getAmount().compareTo(invoice.getRemainingAmount()) != 0) {
            throw new BusinessException("Số tiền thanh toán tối thiểu là 1.000đ (trừ trường hợp thanh toán hết công nợ còn lại)");
        }

        BigDecimal pendingSum = paymentRepository.sumPendingAmountByInvoiceId(invoice.getId());
        if (pendingSum == null) {
            pendingSum = BigDecimal.ZERO;
        }
        if (pendingSum.add(req.getAmount()).compareTo(invoice.getRemainingAmount()) > 0) {
            throw new BusinessException("Tổng số tiền các giao dịch đang chờ xác nhận ("
                    + pendingSum.toPlainString() + "đ) cộng giao dịch mới vượt quá công nợ còn lại ("
                    + invoice.getRemainingAmount().toPlainString() + "đ)");
        }

        String txRef = (req.getTransactionReference() != null && !req.getTransactionReference().isBlank())
                ? req.getTransactionReference().trim() : null;
        if (txRef != null && paymentRepository.existsByTransactionReferenceIgnoreCaseAndStatusNot(txRef, PaymentStatus.REJECTED)) {
            throw new ConflictException("Mã giao dịch " + txRef + " đã tồn tại trong hệ thống");
        }

        Payment payment = Payment.builder()
                .paymentCode("TT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .invoice(invoice)
                .apartment(invoice.getApartment())
                .amount(req.getAmount())
                .paymentMethod(req.getPaymentMethod())
                .status(PaymentStatus.PENDING)
                .transactionReference(txRef)
                .transferContent(req.getTransferContent() != null && !req.getTransferContent().isBlank()
                        ? req.getTransferContent().trim()
                        : financeMapper.buildDefaultTransferContent(invoice))
                .proofImageUrl(req.getProofImageUrl())
                .note(req.getNote())
                .recordedBy(actor)
                .paidAt(LocalDateTime.now())
                .build();
        payment = paymentRepository.save(payment);

        // Resident uploads never auto-confirm; only Accountant/Admin cash/verified payments can autoConfirm
        if (!isResident && req.isAutoConfirm() && SecurityUtils.hasAnyRole(RoleCode.ACCOUNTANT, RoleCode.ADMIN)) {
            return confirmPayment(payment.getId());
        }

        if (payment.getStatus() == PaymentStatus.PENDING) {
            for (User accountant : userRepository.findActiveByRole(RoleCode.ACCOUNTANT)) {
                notificationService.notifyUser(accountant,
                        "Chứng từ thanh toán mới: " + invoice.getInvoiceCode(),
                        "Căn hộ " + invoice.getApartment().getApartmentCode()
                                + " vừa gửi yêu cầu thanh toán " + payment.getAmount().toPlainString()
                                + " VNĐ chờ xác nhận.",
                        NotificationType.PAYMENT, "PAYMENT", payment.getId());
            }
        }

        return financeMapper.toPaymentDto(payment);
    }

    @Transactional
    public FinanceDtos.PaymentResponse confirmPayment(Long paymentId) {
        Payment payment = paymentRepository.findByIdForUpdate(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy giao dịch thanh toán"));

        if (payment.getStatus() == PaymentStatus.CONFIRMED) {
            throw new ConflictException("Giao dịch này đã được xác nhận trước đó");
        }
        if (payment.getStatus() == PaymentStatus.REJECTED) {
            throw new BusinessException("Không thể xác nhận giao dịch đã bị từ chối");
        }

        Invoice invoice = invoiceRepository.findByIdForUpdate(payment.getInvoice().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hóa đơn"));
        if (invoice.getStatus() == InvoiceStatus.CANCELLED) {
            throw new BusinessException("Không thể xác nhận thanh toán cho hóa đơn đã hủy");
        }

        if (payment.getAmount().compareTo(invoice.getRemainingAmount()) > 0) {
            throw new BusinessException("Số tiền thanh toán vượt quá số tiền còn phải thanh toán của hóa đơn");
        }

        User confirmer = userRepository.findById(SecurityUtils.getCurrentUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy kế toán xác nhận"));

        payment.setStatus(PaymentStatus.CONFIRMED);
        payment.setConfirmedBy(confirmer);
        payment.setConfirmedAt(LocalDateTime.now());
        payment = paymentRepository.save(payment);

        BigDecimal newPaid = invoice.getPaidAmount().add(payment.getAmount());
        BigDecimal newRemaining = invoice.getTotalAmount().subtract(newPaid).max(BigDecimal.ZERO);
        invoice.setPaidAmount(newPaid);
        invoice.setRemainingAmount(newRemaining);
        if (newRemaining.compareTo(BigDecimal.ZERO) == 0) {
            invoice.setStatus(InvoiceStatus.PAID);
        } else if (invoice.getStatus() == InvoiceStatus.OVERDUE
                || (invoice.getDueDate() != null && invoice.getDueDate().isBefore(LocalDate.now()))) {
            invoice.setStatus(InvoiceStatus.OVERDUE);
        } else {
            invoice.setStatus(InvoiceStatus.PARTIALLY_PAID);
        }
        invoiceRepository.save(invoice);

        notificationService.notifyApartmentResidents(invoice.getApartment().getId(),
                "Xác nhận thanh toán " + invoice.getInvoiceCode(),
                "Khoản thanh toán " + payment.getAmount().toPlainString() + " VNĐ đã được kế toán xác nhận.",
                NotificationType.PAYMENT, "INVOICE", invoice.getId());

        activityLogService.log(confirmer.getId(), confirmer.getUsername(), "CONFIRM_PAYMENT",
                "PAYMENT", payment.getId(), "Xác nhận thanh toán " + payment.getPaymentCode() + " cho " + invoice.getInvoiceCode());
        publishSync("INVOICES", invoice.getId());
        publishSync("PAYMENTS", payment.getId());
        return financeMapper.toPaymentDto(payment);
    }

    @Transactional
    public FinanceDtos.PaymentResponse rejectPayment(Long paymentId, FinanceDtos.RejectPaymentRequest req) {
        Payment payment = paymentRepository.findByIdForUpdate(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy giao dịch thanh toán"));
        if (payment.getStatus() != PaymentStatus.PENDING) {
            throw new BusinessException("Chỉ có thể từ chối giao dịch đang chờ xác nhận");
        }
        User actor = userRepository.findById(SecurityUtils.getCurrentUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng"));

        payment.setStatus(PaymentStatus.REJECTED);
        payment.setActiveTxReference(null);
        payment.setRejectionReason(req.getReason().trim());
        payment.setConfirmedBy(actor);
        payment.setConfirmedAt(LocalDateTime.now());
        payment = paymentRepository.save(payment);

        notificationService.notifyApartmentResidents(payment.getApartment().getId(),
                "Thanh toán bị từ chối",
                "Giao dịch " + payment.getPaymentCode() + " bị từ chối. Lý do: " + req.getReason().trim(),
                NotificationType.PAYMENT, "INVOICE", payment.getInvoice().getId());

        activityLogService.log(actor.getId(), actor.getUsername(), "REJECT_PAYMENT",
                "PAYMENT", payment.getId(), "Từ chối thanh toán " + payment.getPaymentCode());
        return financeMapper.toPaymentDto(payment);
    }

    @Transactional(readOnly = true)
    public List<FinanceDtos.PaymentAccountDto> getPaymentAccounts() {
        return paymentAccountRepository.findAllByOrderByActiveDescIdAsc().stream()
                .map(financeMapper::toAccountDto)
                .toList();
    }

    @Transactional
    public FinanceDtos.PaymentAccountDto savePaymentAccount(Long id, FinanceDtos.PaymentAccountRequest req) {
        PaymentAccount acc = (id != null)
                ? paymentAccountRepository.findById(id)
                        .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài khoản ngân hàng"))
                : new PaymentAccount();
        String bankName = (req.getBankName() != null && !req.getBankName().isBlank())
                ? req.getBankName().trim()
                : (acc.getBankName() != null && !acc.getBankName().isBlank() ? acc.getBankName() : "Ngân hàng");
        String bankCode = (req.getBankCode() != null && !req.getBankCode().isBlank())
                ? req.getBankCode().trim().toUpperCase()
                : (acc.getBankCode() != null && !acc.getBankCode().isBlank() ? acc.getBankCode() : "BANK");
        String accountHolder = (req.getAccountHolder() != null && !req.getAccountHolder().isBlank())
                ? req.getAccountHolder().trim().toUpperCase()
                : (acc.getAccountHolder() != null && !acc.getAccountHolder().isBlank() ? acc.getAccountHolder() : "HOMEHUB");

        acc.setBankName(bankName);
        acc.setBankCode(bankCode);
        acc.setAccountNumber(req.getAccountNumber().trim());
        acc.setAccountHolder(accountHolder);
        String qrUrl = (req.getQrTemplateUrl() == null || req.getQrTemplateUrl().isBlank())
                ? "/img/QR.jpg"
                : req.getQrTemplateUrl().trim();
        acc.setQrTemplateUrl(qrUrl);
        if (req.getActive() != null) {
            acc.setActive(req.getActive());
        }
        return financeMapper.toAccountDto(paymentAccountRepository.save(acc));
    }

    private boolean isResidentOnly() {
        return SecurityUtils.hasRole(RoleCode.RESIDENT)
                && !SecurityUtils.hasAnyRole(RoleCode.ADMIN, RoleCode.MANAGER, RoleCode.ACCOUNTANT);
    }

    private void publishSync(String moduleName, Long entityId) {
        try {
            eventPublisher.publishEvent(new SyncChangeEvent(moduleName, entityId, "UPSERT"));
        } catch (Exception ignored) {
        }
    }
}
