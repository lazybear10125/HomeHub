package com.buildingcare.service;

import com.buildingcare.common.PageResponse;
import com.buildingcare.dto.finance.FinanceDtos;
import com.buildingcare.entity.*;
import com.buildingcare.entity.enums.*;
import com.buildingcare.exception.BusinessException;
import com.buildingcare.exception.ConflictException;
import com.buildingcare.exception.ForbiddenException;
import com.buildingcare.exception.ResourceNotFoundException;
import com.buildingcare.repository.*;
import com.buildingcare.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class FinanceService {

    private final FeeTypeRepository feeTypeRepository;
    private final InvoiceRepository invoiceRepository;
    private final PaymentRepository paymentRepository;
    private final PaymentAccountRepository paymentAccountRepository;
    private final ApartmentRepository apartmentRepository;
    private final VehicleRepository vehicleRepository;
    private final UserRepository userRepository;
    private final BuildingService buildingService;
    private final SettingService settingService;
    private final NotificationService notificationService;
    private final ActivityLogService activityLogService;

    // --- Fee Types ---

    @Transactional(readOnly = true)
    public List<FinanceDtos.FeeTypeResponse> getAllFeeTypes(boolean onlyActive) {
        List<FeeType> list = onlyActive
                ? feeTypeRepository.findByActiveTrueOrderByNameAsc()
                : feeTypeRepository.findAllByOrderByActiveDescNameAsc();
        return list.stream().map(this::toFeeDto).toList();
    }

    @Transactional
    public FinanceDtos.FeeTypeResponse createFeeType(FinanceDtos.FeeTypeRequest req) {
        String code = req.getCode().trim().toUpperCase();
        if (feeTypeRepository.existsByCode(code)) {
            throw new ConflictException("Mã loại phí " + code + " đã tồn tại");
        }
        FeeType fee = FeeType.builder()
                .code(code)
                .name(req.getName().trim())
                .unit(req.getUnit().trim())
                .calculationMethod(req.getCalculationMethod())
                .defaultUnitPrice(req.getDefaultUnitPrice())
                .category(req.getCategory())
                .active(req.getActive() == null || req.getActive())
                .description(req.getDescription())
                .build();
        return toFeeDto(feeTypeRepository.save(fee));
    }

    @Transactional
    public FinanceDtos.FeeTypeResponse updateFeeType(Long id, FinanceDtos.FeeTypeRequest req) {
        FeeType fee = feeTypeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy loại phí"));
        String code = req.getCode().trim().toUpperCase();
        if (!fee.getCode().equalsIgnoreCase(code) && feeTypeRepository.existsByCode(code)) {
            throw new ConflictException("Mã loại phí " + code + " đã tồn tại");
        }
        fee.setCode(code);
        fee.setName(req.getName().trim());
        fee.setUnit(req.getUnit().trim());
        fee.setCalculationMethod(req.getCalculationMethod());
        fee.setDefaultUnitPrice(req.getDefaultUnitPrice());
        fee.setCategory(req.getCategory());
        if (req.getActive() != null) {
            fee.setActive(req.getActive());
        }
        fee.setDescription(req.getDescription());
        return toFeeDto(feeTypeRepository.save(fee));
    }

    // --- Invoices ---

    @Transactional(readOnly = true)
    public PageResponse<FinanceDtos.InvoiceResponse> searchInvoices(String keyword,
                                                                  Long apartmentId,
                                                                  Integer billingMonth,
                                                                  Integer billingYear,
                                                                  InvoiceStatus status,
                                                                  Pageable pageable) {
        String kw = (keyword == null || keyword.isBlank()) ? null : keyword.trim();
        Page<Invoice> page = invoiceRepository.searchInvoices(kw, apartmentId, billingMonth, billingYear, status, pageable);
        return PageResponse.from(page, i -> toInvoiceDto(i, false));
    }

    @Transactional(readOnly = true)
    public List<FinanceDtos.InvoiceResponse> getMyInvoices() {
        List<Long> aptIds = buildingService.getResidentActiveApartmentIds(SecurityUtils.getCurrentUserId());
        if (aptIds.isEmpty()) {
            return List.of();
        }
        return invoiceRepository.findByApartmentIds(aptIds).stream()
                .map(i -> toInvoiceDto(i, true))
                .toList();
    }

    @Transactional(readOnly = true)
    public FinanceDtos.InvoiceResponse getInvoiceById(Long id) {
        Invoice invoice = invoiceRepository.findByIdWithDetails(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hóa đơn"));
        if (isResidentOnly()) {
            buildingService.requireResidentApartmentAccess(SecurityUtils.getCurrentUserId(), invoice.getApartment().getId());
        }
        return toInvoiceDto(invoice, true);
    }

    @Transactional
    public FinanceDtos.InvoiceResponse createInvoice(FinanceDtos.CreateInvoiceRequest req) {
        Apartment apartment = apartmentRepository.findByIdAndDeletedAtIsNull(req.getApartmentId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy căn hộ"));

        if (invoiceRepository.existsByApartmentIdAndBillingYearAndBillingMonth(
                apartment.getId(), req.getBillingYear(), req.getBillingMonth())) {
            throw new ConflictException("Hóa đơn kỳ " + req.getBillingMonth() + "/" + req.getBillingYear()
                    + " của căn hộ " + apartment.getApartmentCode() + " đã tồn tại");
        }

        User creator = userRepository.findById(SecurityUtils.getCurrentUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài khoản người tạo"));

        int defaultDueDays = parseIntOrDefault(settingService.getValue("INVOICE_DUE_DAYS", "15"), 15);
        LocalDate dueDate = req.getDueDate() != null ? req.getDueDate() : LocalDate.now().plusDays(defaultDueDays);

        Invoice invoice = Invoice.builder()
                .invoiceCode(generateInvoiceCode(apartment.getApartmentCode(), req.getBillingYear(), req.getBillingMonth()))
                .apartment(apartment)
                .billingMonth(req.getBillingMonth())
                .billingYear(req.getBillingYear())
                .dueDate(dueDate)
                .note(req.getNote())
                .createdBy(creator)
                .status(InvoiceStatus.UNPAID)
                .build();

        List<InvoiceItem> items = buildItemsForApartment(invoice, apartment, req.getItems());
        if (items.isEmpty()) {
            throw new BusinessException("Hóa đơn phải có ít nhất một khoản phí hợp lệ");
        }

        BigDecimal total = items.stream()
                .map(InvoiceItem::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        invoice.setItems(items);
        invoice.setTotalAmount(total);
        invoice.setPaidAmount(BigDecimal.ZERO);
        invoice.setRemainingAmount(total);
        invoice = invoiceRepository.save(invoice);

        notificationService.notifyApartmentResidents(apartment.getId(),
                "Hóa đơn mới tháng " + req.getBillingMonth() + "/" + req.getBillingYear(),
                "Căn hộ " + apartment.getApartmentCode() + " có hóa đơn " + invoice.getInvoiceCode()
                        + " tổng tiền " + total.toPlainString() + " VNĐ.",
                NotificationType.INVOICE, "INVOICE", invoice.getId());

        activityLogService.log(creator.getId(), creator.getUsername(), "CREATE_INVOICE",
                "INVOICE", invoice.getId(), "Lập hóa đơn " + invoice.getInvoiceCode());
        return toInvoiceDto(invoice, true);
    }

    @Transactional
    public FinanceDtos.BatchInvoiceResultDto generateBatchInvoices(FinanceDtos.GenerateBatchInvoiceRequest req) {
        User creator = userRepository.findById(SecurityUtils.getCurrentUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài khoản"));

        List<Apartment> apartments = apartmentRepository.findByStatusAndDeletedAtIsNull(ApartmentStatus.OCCUPIED);
        List<FeeType> activeAutoFees = resolveBatchFees(req);
        if (activeAutoFees.isEmpty()) {
            throw new BusinessException("Không có loại phí tự động nào được chọn để tạo hóa đơn hàng loạt");
        }

        int defaultDueDays = parseIntOrDefault(settingService.getValue("INVOICE_DUE_DAYS", "15"), 15);
        LocalDate dueDate = req.getDueDate() != null ? req.getDueDate() : LocalDate.now().plusDays(defaultDueDays);

        List<String> createdCodes = new ArrayList<>();
        List<String> skippedApartments = new ArrayList<>();

        for (Apartment apt : apartments) {
            if (invoiceRepository.existsByApartmentIdAndBillingYearAndBillingMonth(
                    apt.getId(), req.getBillingYear(), req.getBillingMonth())) {
                skippedApartments.add(apt.getApartmentCode());
                continue;
            }

            Invoice invoice = Invoice.builder()
                    .invoiceCode(generateInvoiceCode(apt.getApartmentCode(), req.getBillingYear(), req.getBillingMonth()))
                    .apartment(apt)
                    .billingMonth(req.getBillingMonth())
                    .billingYear(req.getBillingYear())
                    .dueDate(dueDate)
                    .note(req.getNote())
                    .createdBy(creator)
                    .status(InvoiceStatus.UNPAID)
                    .build();

            List<InvoiceItem> items = new ArrayList<>();
            for (FeeType fee : activeAutoFees) {
                BigDecimal qty = resolveAutoQuantity(apt, fee);
                if (qty.compareTo(BigDecimal.ZERO) <= 0) {
                    continue;
                }
                BigDecimal amount = fee.getDefaultUnitPrice().multiply(qty).setScale(2, RoundingMode.HALF_UP);
                items.add(InvoiceItem.builder()
                        .invoice(invoice)
                        .feeType(fee)
                        .feeNameSnapshot(fee.getName())
                        .unitSnapshot(fee.getUnit())
                        .calculationMethodSnapshot(fee.getCalculationMethod())
                        .quantity(qty)
                        .unitPriceSnapshot(fee.getDefaultUnitPrice())
                        .amount(amount)
                        .build());
            }

            if (items.isEmpty()) {
                skippedApartments.add(apt.getApartmentCode());
                continue;
            }

            BigDecimal total = items.stream().map(InvoiceItem::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
            invoice.setItems(items);
            invoice.setTotalAmount(total);
            invoice.setPaidAmount(BigDecimal.ZERO);
            invoice.setRemainingAmount(total);
            invoice = invoiceRepository.save(invoice);
            createdCodes.add(invoice.getInvoiceCode());

            notificationService.notifyApartmentResidents(apt.getId(),
                    "Hóa đơn mới tháng " + req.getBillingMonth() + "/" + req.getBillingYear(),
                    "Hóa đơn " + invoice.getInvoiceCode() + " đã được phát hành. Hạn thanh toán: " + dueDate,
                    NotificationType.INVOICE, "INVOICE", invoice.getId());
        }

        activityLogService.log(creator.getId(), creator.getUsername(), "GENERATE_BATCH_INVOICES",
                "INVOICE", null, "Tạo hàng loạt " + createdCodes.size() + " hóa đơn kỳ "
                        + req.getBillingMonth() + "/" + req.getBillingYear());

        return FinanceDtos.BatchInvoiceResultDto.builder()
                .createdCount(createdCodes.size())
                .skippedCount(skippedApartments.size())
                .createdCodes(createdCodes)
                .skippedApartments(skippedApartments)
                .build();
    }

    @Transactional
    public int markOverdueInvoices() {
        LocalDate today = LocalDate.now();
        List<Invoice> candidates = invoiceRepository.findAll().stream()
                .filter(i -> i.getDueDate().isBefore(today)
                        && (i.getStatus() == InvoiceStatus.UNPAID || i.getStatus() == InvoiceStatus.PARTIALLY_PAID))
                .toList();
        for (Invoice invoice : candidates) {
            invoice.setStatus(InvoiceStatus.OVERDUE);
            invoiceRepository.save(invoice);
        }
        return candidates.size();
    }

    // --- Payments ---

    @Transactional(readOnly = true)
    public PageResponse<FinanceDtos.PaymentResponse> searchPayments(String keyword,
                                                                  PaymentStatus status,
                                                                  PaymentMethod method,
                                                                  Long apartmentId,
                                                                  Pageable pageable) {
        String kw = (keyword == null || keyword.isBlank()) ? null : keyword.trim();
        Page<Payment> page = paymentRepository.searchPayments(kw, status, method, apartmentId, pageable);
        return PageResponse.from(page, this::toPaymentDto);
    }

    @Transactional
    public FinanceDtos.PaymentResponse createPayment(FinanceDtos.CreatePaymentRequest req) {
        Invoice invoice = invoiceRepository.findByIdWithDetails(req.getInvoiceId())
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

        String txRef = (req.getTransactionReference() != null && !req.getTransactionReference().isBlank())
                ? req.getTransactionReference().trim() : null;
        if (txRef != null && paymentRepository.existsByTransactionReferenceIgnoreCase(txRef)) {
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
                        : buildDefaultTransferContent(invoice))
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

        return toPaymentDto(payment);
    }

    @Transactional
    public FinanceDtos.PaymentResponse confirmPayment(Long paymentId) {
        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy giao dịch thanh toán"));

        if (payment.getStatus() == PaymentStatus.CONFIRMED) {
            throw new ConflictException("Giao dịch này đã được xác nhận trước đó");
        }
        if (payment.getStatus() == PaymentStatus.REJECTED) {
            throw new BusinessException("Không thể xác nhận giao dịch đã bị từ chối");
        }

        Invoice invoice = invoiceRepository.findByIdWithDetails(payment.getInvoice().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hóa đơn"));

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
        invoice.setStatus(newRemaining.compareTo(BigDecimal.ZERO) == 0
                ? InvoiceStatus.PAID
                : InvoiceStatus.PARTIALLY_PAID);
        invoiceRepository.save(invoice);

        notificationService.notifyApartmentResidents(invoice.getApartment().getId(),
                "Xác nhận thanh toán " + invoice.getInvoiceCode(),
                "Khoản thanh toán " + payment.getAmount().toPlainString() + " VNĐ đã được kế toán xác nhận.",
                NotificationType.PAYMENT, "INVOICE", invoice.getId());

        activityLogService.log(confirmer.getId(), confirmer.getUsername(), "CONFIRM_PAYMENT",
                "PAYMENT", payment.getId(), "Xác nhận thanh toán " + payment.getPaymentCode() + " cho " + invoice.getInvoiceCode());
        return toPaymentDto(payment);
    }

    @Transactional
    public FinanceDtos.PaymentResponse rejectPayment(Long paymentId, FinanceDtos.RejectPaymentRequest req) {
        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy giao dịch thanh toán"));
        if (payment.getStatus() != PaymentStatus.PENDING) {
            throw new BusinessException("Chỉ có thể từ chối giao dịch đang chờ xác nhận");
        }
        User actor = userRepository.findById(SecurityUtils.getCurrentUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng"));

        payment.setStatus(PaymentStatus.REJECTED);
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
        return toPaymentDto(payment);
    }

    // --- Payment Accounts ---

    @Transactional(readOnly = true)
    public List<FinanceDtos.PaymentAccountDto> getPaymentAccounts() {
        return paymentAccountRepository.findAllByOrderByActiveDescIdAsc().stream()
                .map(this::toAccountDto)
                .toList();
    }

    @Transactional
    public FinanceDtos.PaymentAccountDto savePaymentAccount(Long id, FinanceDtos.PaymentAccountRequest req) {
        PaymentAccount acc = (id != null)
                ? paymentAccountRepository.findById(id)
                        .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài khoản ngân hàng"))
                : new PaymentAccount();
        acc.setBankName(req.getBankName().trim());
        acc.setBankCode(req.getBankCode().trim().toUpperCase());
        acc.setAccountNumber(req.getAccountNumber().trim());
        acc.setAccountHolder(req.getAccountHolder().trim().toUpperCase());
        acc.setQrTemplateUrl(req.getQrTemplateUrl());
        if (req.getActive() != null) {
            acc.setActive(req.getActive());
        }
        return toAccountDto(paymentAccountRepository.save(acc));
    }

    @Transactional(readOnly = true)
    public String exportInvoicesCsv(Integer year, Integer month) {
        List<Invoice> invoices = invoiceRepository.searchInvoices(null, null, month, year, null, Pageable.unpaged()).getContent();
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

    // --- Helpers ---

    private List<InvoiceItem> buildItemsForApartment(Invoice invoice, Apartment apartment,
                                                     List<FinanceDtos.InvoiceItemInput> itemInputs) {
        List<InvoiceItem> items = new ArrayList<>();
        if (itemInputs == null || itemInputs.isEmpty()) {
            for (FeeType fee : feeTypeRepository.findByActiveTrueOrderByNameAsc()) {
                BigDecimal qty = resolveAutoQuantity(apartment, fee);
                if (qty.compareTo(BigDecimal.ZERO) > 0) {
                    BigDecimal amount = fee.getDefaultUnitPrice().multiply(qty).setScale(2, RoundingMode.HALF_UP);
                    items.add(InvoiceItem.builder()
                            .invoice(invoice)
                            .feeType(fee)
                            .feeNameSnapshot(fee.getName())
                            .unitSnapshot(fee.getUnit())
                            .calculationMethodSnapshot(fee.getCalculationMethod())
                            .quantity(qty)
                            .unitPriceSnapshot(fee.getDefaultUnitPrice())
                            .amount(amount)
                            .build());
                }
            }
            return items;
        }

        for (FinanceDtos.InvoiceItemInput input : itemInputs) {
            FeeType fee = feeTypeRepository.findById(input.getFeeTypeId())
                    .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy loại phí ID " + input.getFeeTypeId()));
            BigDecimal qty = input.getQuantity() != null ? input.getQuantity() : resolveAutoQuantity(apartment, fee);
            BigDecimal unitPrice = input.getCustomUnitPrice() != null ? input.getCustomUnitPrice() : fee.getDefaultUnitPrice();
            BigDecimal amount = unitPrice.multiply(qty).setScale(2, RoundingMode.HALF_UP);
            items.add(InvoiceItem.builder()
                    .invoice(invoice)
                    .feeType(fee)
                    .feeNameSnapshot(fee.getName())
                    .unitSnapshot(fee.getUnit())
                    .calculationMethodSnapshot(fee.getCalculationMethod())
                    .quantity(qty)
                    .unitPriceSnapshot(unitPrice)
                    .amount(amount)
                    .note(input.getNote())
                    .build());
        }
        return items;
    }

    private List<FeeType> resolveBatchFees(FinanceDtos.GenerateBatchInvoiceRequest req) {
        if (req.getFeeTypeIds() != null && !req.getFeeTypeIds().isEmpty()) {
            return feeTypeRepository.findAllById(req.getFeeTypeIds()).stream()
                    .filter(FeeType::isActive)
                    .toList();
        }
        return feeTypeRepository.findByActiveTrueOrderByNameAsc().stream()
                .filter(f -> f.getCalculationMethod() != CalculationMethod.USAGE)
                .toList();
    }

    private BigDecimal resolveAutoQuantity(Apartment apartment, FeeType fee) {
        return switch (fee.getCalculationMethod()) {
            case FIXED -> BigDecimal.ONE;
            case PER_SQM -> apartment.getArea();
            case PER_VEHICLE -> {
                if (fee.getCategory() == FeeCategory.MOTORBIKE_PARKING) {
                    yield BigDecimal.valueOf(vehicleRepository.countByApartmentIdAndVehicleTypeAndStatus(
                            apartment.getId(), VehicleType.MOTORBIKE, VehicleStatus.ACTIVE));
                } else if (fee.getCategory() == FeeCategory.CAR_PARKING) {
                    yield BigDecimal.valueOf(vehicleRepository.countByApartmentIdAndVehicleTypeAndStatus(
                            apartment.getId(), VehicleType.CAR, VehicleStatus.ACTIVE));
                }
                yield BigDecimal.ZERO;
            }
            case USAGE -> BigDecimal.ZERO;
        };
    }

    private String generateInvoiceCode(String apartmentCode, int year, int month) {
        return String.format("HD-%d%02d-%s", year, month, apartmentCode.replaceAll("[^A-Za-z0-9]", ""));
    }

    private String buildDefaultTransferContent(Invoice invoice) {
        return "BC " + invoice.getInvoiceCode();
    }

    private boolean isResidentOnly() {
        return SecurityUtils.hasRole(RoleCode.RESIDENT)
                && !SecurityUtils.hasAnyRole(RoleCode.ADMIN, RoleCode.MANAGER, RoleCode.ACCOUNTANT);
    }

    private int parseIntOrDefault(String value, int fallback) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    private String escapeCsv(String v) {
        if (v == null) return "";
        if (v.contains(",") || v.contains("\"")) {
            return "\"" + v.replace("\"", "\"\"") + "\"";
        }
        return v;
    }

    private FinanceDtos.FeeTypeResponse toFeeDto(FeeType f) {
        return FinanceDtos.FeeTypeResponse.builder()
                .id(f.getId())
                .code(f.getCode())
                .name(f.getName())
                .unit(f.getUnit())
                .calculationMethod(f.getCalculationMethod())
                .defaultUnitPrice(f.getDefaultUnitPrice())
                .category(f.getCategory())
                .active(f.isActive())
                .description(f.getDescription())
                .build();
    }

    private FinanceDtos.InvoiceResponse toInvoiceDto(Invoice i, boolean includeDetails) {
        FinanceDtos.InvoiceResponse.InvoiceResponseBuilder builder = FinanceDtos.InvoiceResponse.builder()
                .id(i.getId())
                .invoiceCode(i.getInvoiceCode())
                .apartmentId(i.getApartment().getId())
                .apartmentCode(i.getApartment().getApartmentCode())
                .billingMonth(i.getBillingMonth())
                .billingYear(i.getBillingYear())
                .dueDate(i.getDueDate())
                .totalAmount(i.getTotalAmount())
                .paidAmount(i.getPaidAmount())
                .remainingAmount(i.getRemainingAmount())
                .status(i.getStatus())
                .note(i.getNote())
                .transferContent(buildDefaultTransferContent(i))
                .createdByName(i.getCreatedBy().getFullName())
                .createdAt(i.getCreatedAt());

        if (includeDetails) {
            builder.items(i.getItems().stream()
                    .map(it -> FinanceDtos.InvoiceItemDto.builder()
                            .id(it.getId())
                            .feeTypeId(it.getFeeType().getId())
                            .feeName(it.getFeeNameSnapshot())
                            .unit(it.getUnitSnapshot())
                            .calculationMethod(it.getCalculationMethodSnapshot())
                            .quantity(it.getQuantity())
                            .unitPrice(it.getUnitPriceSnapshot())
                            .amount(it.getAmount())
                            .note(it.getNote())
                            .build())
                    .toList());
            builder.payments(paymentRepository.findByInvoiceIdOrderByCreatedAtDesc(i.getId()).stream()
                    .map(this::toPaymentDto)
                    .toList());
            builder.paymentAccount(paymentAccountRepository.findFirstByActiveTrueOrderByIdAsc()
                    .map(this::toAccountDto)
                    .orElse(null));
        }

        return builder.build();
    }

    private FinanceDtos.PaymentResponse toPaymentDto(Payment p) {
        return FinanceDtos.PaymentResponse.builder()
                .id(p.getId())
                .paymentCode(p.getPaymentCode())
                .invoiceId(p.getInvoice().getId())
                .invoiceCode(p.getInvoice().getInvoiceCode())
                .apartmentId(p.getApartment().getId())
                .apartmentCode(p.getApartment().getApartmentCode())
                .amount(p.getAmount())
                .paymentMethod(p.getPaymentMethod())
                .status(p.getStatus())
                .transactionReference(p.getTransactionReference())
                .transferContent(p.getTransferContent())
                .proofImageUrl(p.getProofImageUrl())
                .note(p.getNote())
                .rejectionReason(p.getRejectionReason())
                .recordedByName(p.getRecordedBy().getFullName())
                .confirmedByName(p.getConfirmedBy() != null ? p.getConfirmedBy().getFullName() : null)
                .paidAt(p.getPaidAt())
                .confirmedAt(p.getConfirmedAt())
                .createdAt(p.getCreatedAt())
                .build();
    }

    private FinanceDtos.PaymentAccountDto toAccountDto(PaymentAccount a) {
        return FinanceDtos.PaymentAccountDto.builder()
                .id(a.getId())
                .bankName(a.getBankName())
                .bankCode(a.getBankCode())
                .accountNumber(a.getAccountNumber())
                .accountHolder(a.getAccountHolder())
                .qrTemplateUrl(a.getQrTemplateUrl())
                .active(a.isActive())
                .build();
    }
}
