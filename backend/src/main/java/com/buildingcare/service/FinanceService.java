package com.buildingcare.service;

import com.buildingcare.common.PageResponse;
import com.buildingcare.dto.finance.FinanceDtos;
import com.buildingcare.dto.finance.UtilityDtos;
import com.buildingcare.entity.*;
import com.buildingcare.entity.enums.*;
import com.buildingcare.exception.BusinessException;
import com.buildingcare.exception.ConflictException;
import com.buildingcare.exception.ForbiddenException;
import com.buildingcare.exception.ResourceNotFoundException;
import com.buildingcare.repository.*;
import com.buildingcare.security.SecurityUtils;
import com.buildingcare.service.integrations.SyncChangeEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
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
    private final UtilityMeterReadingRepository utilityMeterReadingRepository;
    private final ApartmentResidentRepository apartmentResidentRepository;
    private final ApartmentOwnerRepository apartmentOwnerRepository;
    private final UserRepository userRepository;
    private final BuildingService buildingService;
    private final SettingService settingService;
    private final NotificationService notificationService;
    private final ActivityLogService activityLogService;
    private final PdfDocumentService pdfDocumentService;
    private final ExcelExportService excelExportService;
    private final UtilityTariffService utilityTariffService;
    private final ApplicationEventPublisher eventPublisher;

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

        if (invoiceRepository.existsByApartmentIdAndBillingYearAndBillingMonthAndStatusNot(
                apartment.getId(), req.getBillingYear(), req.getBillingMonth(), InvoiceStatus.CANCELLED)) {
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

        List<UtilityMeterReading> billedReadings = new ArrayList<>();
        List<InvoiceItem> items = buildItemsForApartment(
                invoice, apartment, req.getBillingYear(), req.getBillingMonth(), req.getItems(), billedReadings);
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
        try {
            invoice = invoiceRepository.saveAndFlush(invoice);
        } catch (org.springframework.dao.DataIntegrityViolationException ex) {
            throw new ConflictException("Hóa đơn kỳ " + req.getBillingMonth() + "/" + req.getBillingYear()
                    + " của căn hộ " + apartment.getApartmentCode() + " đã tồn tại hoặc đang được xử lý");
        }
        markReadingsAsBilled(billedReadings, invoice.getId());

        notificationService.notifyApartmentResidents(apartment.getId(),
                "Hóa đơn mới tháng " + req.getBillingMonth() + "/" + req.getBillingYear(),
                "Căn hộ " + apartment.getApartmentCode() + " có hóa đơn " + invoice.getInvoiceCode()
                        + " tổng tiền " + total.toPlainString() + " VNĐ.",
                NotificationType.INVOICE, "INVOICE", invoice.getId());

        activityLogService.log(creator.getId(), creator.getUsername(), "CREATE_INVOICE",
                "INVOICE", invoice.getId(), "Lập hóa đơn " + invoice.getInvoiceCode());
        publishSync("INVOICES", invoice.getId());
        return toInvoiceDto(invoice, true);
    }

    @Transactional
    public FinanceDtos.InvoiceResponse updateInvoice(Long id, FinanceDtos.UpdateInvoiceRequest req) {
        Invoice invoice = invoiceRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hóa đơn"));
        if (invoice.getStatus() == InvoiceStatus.PAID
                || invoice.getStatus() == InvoiceStatus.PARTIALLY_PAID
                || invoice.getStatus() == InvoiceStatus.CANCELLED
                || invoice.getPaidAmount().compareTo(BigDecimal.ZERO) > 0) {
            throw new BusinessException("Không thể chỉnh sửa hóa đơn đã thanh toán hoặc đã hủy để đảm bảo tính toàn vẹn sổ sách");
        }
        User actor = userRepository.findById(SecurityUtils.getCurrentUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài khoản"));

        BigDecimal beforeTotal = invoice.getTotalAmount();
        if (req.getDueDate() != null) {
            invoice.setDueDate(req.getDueDate());
            if (invoice.getDueDate().isBefore(LocalDate.now())) {
                invoice.setStatus(InvoiceStatus.OVERDUE);
            } else {
                invoice.setStatus(InvoiceStatus.UNPAID);
            }
        }
        if (req.getNote() != null) {
            invoice.setNote(req.getNote().trim());
        }
        if (req.getItems() != null) {
            if (req.getItems().isEmpty()) {
                throw new BusinessException("Hóa đơn phải có ít nhất một khoản phí hợp lệ");
            }
            List<InvoiceItem> rebuilt = rebuildUpdatedItems(invoice, req.getItems());
            invoice.getItems().clear();
            invoice.getItems().addAll(rebuilt);
            BigDecimal newTotal = rebuilt.stream().map(InvoiceItem::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
            invoice.setTotalAmount(newTotal);
            invoice.setRemainingAmount(newTotal.subtract(invoice.getPaidAmount()).max(BigDecimal.ZERO));
        }
        invoice = invoiceRepository.save(invoice);

        activityLogService.log(actor.getId(), actor.getUsername(), "UPDATE_INVOICE",
                "INVOICE", invoice.getId(),
                "Điều chỉnh hóa đơn " + invoice.getInvoiceCode()
                        + " (trước: " + beforeTotal.toPlainString()
                        + "đ, sau: " + invoice.getTotalAmount().toPlainString() + "đ)");
        publishSync("INVOICES", invoice.getId());
        return toInvoiceDto(invoice, true);
    }

    @Transactional
    public FinanceDtos.InvoiceResponse cancelInvoice(Long id, FinanceDtos.CancelInvoiceRequest req) {
        Invoice invoice = invoiceRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hóa đơn"));
        if (invoice.getStatus() == InvoiceStatus.CANCELLED) {
            throw new ConflictException("Hóa đơn này đã được hủy trước đó");
        }
        if (invoice.getStatus() == InvoiceStatus.PAID
                || invoice.getStatus() == InvoiceStatus.PARTIALLY_PAID
                || invoice.getPaidAmount().compareTo(BigDecimal.ZERO) > 0) {
            throw new BusinessException("Không thể hủy hóa đơn đã phát sinh thanh toán để bảo toàn sổ sách kế toán");
        }
        User actor = userRepository.findById(SecurityUtils.getCurrentUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài khoản"));

        String reason = req.getReason().trim();
        BigDecimal beforeTotal = invoice.getTotalAmount();
        invoice.setStatus(InvoiceStatus.CANCELLED);
        invoice.setActivePeriodKey(null);
        invoice.setRemainingAmount(BigDecimal.ZERO);
        invoice.setNote((invoice.getNote() != null && !invoice.getNote().isBlank() ? invoice.getNote() + " | " : "")
                + "Hủy hóa đơn: " + reason);
        invoice = invoiceRepository.save(invoice);
        releaseReadingsForCancelledInvoice(invoice.getId());

        activityLogService.log(actor.getId(), actor.getUsername(), "CANCEL_INVOICE",
                "INVOICE", invoice.getId(),
                "Hủy hóa đơn " + invoice.getInvoiceCode() + " (giá trị " + beforeTotal.toPlainString() + "đ): " + reason);
        notificationService.notifyApartmentResidents(invoice.getApartment().getId(),
                "Hủy hóa đơn " + invoice.getInvoiceCode(),
                "Hóa đơn " + invoice.getInvoiceCode() + " đã được Ban quản lý hủy. Lý do: " + reason,
                NotificationType.INVOICE, "INVOICE", invoice.getId());
        publishSync("INVOICES", invoice.getId());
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
            Optional<Invoice> existingOpt = invoiceRepository
                    .findFirstByApartmentIdAndBillingYearAndBillingMonthAndStatusNotOrderByIdDesc(
                            apt.getId(), req.getBillingYear(), req.getBillingMonth(), InvoiceStatus.CANCELLED);
            if (existingOpt.isPresent()) {
                Invoice existing = invoiceRepository.findByIdForUpdate(existingOpt.get().getId())
                        .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hóa đơn"));
                if (existing.getStatus() != InvoiceStatus.UNPAID
                        || existing.getPaidAmount().compareTo(BigDecimal.ZERO) > 0) {
                    skippedApartments.add(apt.getApartmentCode());
                    continue;
                }
                java.util.Set<Long> existingFeeTypeIds = existing.getItems().stream()
                        .map(item -> item.getFeeType().getId())
                        .collect(java.util.stream.Collectors.toSet());
                List<InvoiceItem> addedItems = new ArrayList<>();
                List<UtilityMeterReading> billedReadings = new ArrayList<>();
                for (FeeType fee : activeAutoFees) {
                    if (existingFeeTypeIds.contains(fee.getId())) {
                        continue;
                    }
                    buildAutoItemForFee(existing, apt, fee, req.getBillingYear(), req.getBillingMonth(), billedReadings)
                            .ifPresent(item -> {
                                addedItems.add(item);
                                existingFeeTypeIds.add(fee.getId());
                            });
                }
                if (addedItems.isEmpty()) {
                    skippedApartments.add(apt.getApartmentCode());
                    continue;
                }
                existing.getItems().addAll(addedItems);
                BigDecimal updatedTotal = existing.getItems().stream()
                        .map(InvoiceItem::getAmount)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);
                existing.setTotalAmount(updatedTotal);
                existing.setRemainingAmount(updatedTotal.subtract(existing.getPaidAmount()).max(BigDecimal.ZERO));
                existing = invoiceRepository.save(existing);
                markReadingsAsBilled(billedReadings, existing.getId());
                createdCodes.add(existing.getInvoiceCode());
                publishSync("INVOICES", existing.getId());
                notificationService.notifyApartmentResidents(apt.getId(),
                        "Cập nhật hóa đơn tháng " + req.getBillingMonth() + "/" + req.getBillingYear(),
                        "Hóa đơn " + existing.getInvoiceCode() + " đã được bổ sung các khoản phí định kỳ.",
                        NotificationType.INVOICE, "INVOICE", existing.getId());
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
            List<UtilityMeterReading> billedReadings = new ArrayList<>();
            for (FeeType fee : activeAutoFees) {
                Optional<InvoiceItem> builtItem = buildAutoItemForFee(
                        invoice, apt, fee, req.getBillingYear(), req.getBillingMonth(), billedReadings);
                builtItem.ifPresent(items::add);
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
            markReadingsAsBilled(billedReadings, invoice.getId());
            createdCodes.add(invoice.getInvoiceCode());
            publishSync("INVOICES", invoice.getId());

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
        List<Invoice> candidates = invoiceRepository.findOverdueCandidates(
                today, List.of(InvoiceStatus.UNPAID, InvoiceStatus.PARTIALLY_PAID));
        for (Invoice invoice : candidates) {
            invoice.setStatus(InvoiceStatus.OVERDUE);
            invoiceRepository.save(invoice);
            notificationService.notifyApartmentResidents(invoice.getApartment().getId(),
                    "Cảnh báo hóa đơn quá hạn: " + invoice.getInvoiceCode(),
                    "Hóa đơn " + invoice.getInvoiceCode() + " (hạn " + invoice.getDueDate()
                            + ") đang quá hạn với số tiền còn lại " + invoice.getRemainingAmount().toPlainString() + " VNĐ.",
                    NotificationType.INVOICE, "INVOICE", invoice.getId());
        }
        return candidates.size();
    }

    @Transactional
    public FinanceDtos.BatchInvoiceResultDto generateUtilityInvoicesForPeriod(UtilityDtos.GenerateUtilityInvoicesRequest req) {
        User creator = userRepository.findById(SecurityUtils.getCurrentUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài khoản"));

        List<FeeType> utilityFees = feeTypeRepository.findByActiveTrueOrderByNameAsc().stream()
                .filter(f -> f.getCalculationMethod() == CalculationMethod.USAGE
                        && (f.getCategory() == FeeCategory.ELECTRICITY || f.getCategory() == FeeCategory.WATER))
                .toList();
        if (utilityFees.isEmpty()) {
            throw new BusinessException("Chưa có loại phí Điện/Nước đang kích hoạt trong Danh mục phí");
        }

        List<Apartment> apartments = apartmentRepository.findAll().stream()
                .filter(a -> a.getDeletedAt() == null)
                .toList();
        int defaultDueDays = parseIntOrDefault(settingService.getValue("INVOICE_DUE_DAYS", "15"), 15);
        LocalDate dueDate = req.getDueDate() != null ? req.getDueDate() : LocalDate.now().plusDays(defaultDueDays);

        List<String> createdOrUpdatedCodes = new ArrayList<>();
        List<String> skippedApartments = new ArrayList<>();

        for (Apartment apt : apartments) {
            Optional<Invoice> existingOpt = invoiceRepository.findByApartmentIdAndBillingYearAndBillingMonth(
                    apt.getId(), req.getBillingYear(), req.getBillingMonth());
            if (existingOpt.isPresent()) {
                Invoice existing = existingOpt.get();
                if (existing.getStatus() != InvoiceStatus.UNPAID) {
                    skippedApartments.add(apt.getApartmentCode());
                    continue;
                }
                List<UtilityMeterReading> billedReadings = new ArrayList<>();
                boolean addedAny = false;
                for (FeeType fee : utilityFees) {
                    boolean alreadyHasFee = existing.getItems().stream()
                            .anyMatch(it -> it.getFeeType() != null && it.getFeeType().getId().equals(fee.getId()));
                    if (alreadyHasFee) continue;
                    Optional<InvoiceItem> built = buildAutoItemForFee(
                            existing, apt, fee, req.getBillingYear(), req.getBillingMonth(), billedReadings);
                    if (built.isPresent()) {
                        existing.getItems().add(built.get());
                        addedAny = true;
                    }
                }
                if (!addedAny) {
                    skippedApartments.add(apt.getApartmentCode());
                    continue;
                }
                BigDecimal newTotal = existing.getItems().stream()
                        .map(InvoiceItem::getAmount)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);
                existing.setTotalAmount(newTotal);
                existing.setRemainingAmount(newTotal.subtract(existing.getPaidAmount()));
                existing = invoiceRepository.save(existing);
                markReadingsAsBilled(billedReadings, existing.getId());
                createdOrUpdatedCodes.add(existing.getInvoiceCode());
                publishSync("INVOICES", existing.getId());
                continue;
            }

            Invoice invoice = Invoice.builder()
                    .invoiceCode(generateInvoiceCode(apt.getApartmentCode(), req.getBillingYear(), req.getBillingMonth()))
                    .apartment(apt)
                    .billingMonth(req.getBillingMonth())
                    .billingYear(req.getBillingYear())
                    .dueDate(dueDate)
                    .note(req.getNote() != null && !req.getNote().isBlank() ? req.getNote() : "Hóa đơn tiền điện/nước")
                    .createdBy(creator)
                    .status(InvoiceStatus.UNPAID)
                    .build();

            List<InvoiceItem> items = new ArrayList<>();
            List<UtilityMeterReading> billedReadings = new ArrayList<>();
            for (FeeType fee : utilityFees) {
                buildAutoItemForFee(invoice, apt, fee, req.getBillingYear(), req.getBillingMonth(), billedReadings)
                        .ifPresent(items::add);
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
            markReadingsAsBilled(billedReadings, invoice.getId());
            createdOrUpdatedCodes.add(invoice.getInvoiceCode());
            publishSync("INVOICES", invoice.getId());

            notificationService.notifyApartmentResidents(apt.getId(),
                    "Hóa đơn điện/nước tháng " + req.getBillingMonth() + "/" + req.getBillingYear(),
                    "Hóa đơn " + invoice.getInvoiceCode() + " đã được tạo. Hạn thanh toán: " + dueDate,
                    NotificationType.INVOICE, "INVOICE", invoice.getId());
        }

        activityLogService.log(creator.getId(), creator.getUsername(), "GENERATE_UTILITY_INVOICES",
                "INVOICE", null, "Lập " + createdOrUpdatedCodes.size() + " hóa đơn điện/nước kỳ "
                        + req.getBillingMonth() + "/" + req.getBillingYear());

        return FinanceDtos.BatchInvoiceResultDto.builder()
                .createdCount(createdOrUpdatedCodes.size())
                .skippedCount(skippedApartments.size())
                .createdCodes(createdOrUpdatedCodes)
                .skippedApartments(skippedApartments)
                .build();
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

        return toPaymentDto(payment);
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
        return toPaymentDto(payment);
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
        return toAccountDto(paymentAccountRepository.save(acc));
    }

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
        FinanceDtos.InvoiceResponse dto = getInvoiceById(invoiceId);
        return pdfDocumentService.renderInvoicePdf(dto);
    }

    @Transactional(readOnly = true)
    public byte[] exportInvoicePng(Long invoiceId) {
        FinanceDtos.InvoiceResponse dto = getInvoiceById(invoiceId);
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

    // --- Helpers ---

    private List<InvoiceItem> buildItemsForApartment(Invoice invoice, Apartment apartment,
                                                     int billingYear, int billingMonth,
                                                     List<FinanceDtos.InvoiceItemInput> itemInputs,
                                                     List<UtilityMeterReading> billedReadings) {
        List<InvoiceItem> items = new ArrayList<>();
        if (itemInputs == null || itemInputs.isEmpty()) {
            for (FeeType fee : feeTypeRepository.findByActiveTrueOrderByNameAsc()) {
                buildAutoItemForFee(invoice, apartment, fee, billingYear, billingMonth, billedReadings)
                        .ifPresent(items::add);
            }
            return items;
        }

        for (FinanceDtos.InvoiceItemInput input : itemInputs) {
            FeeType fee = feeTypeRepository.findById(input.getFeeTypeId())
                    .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy loại phí ID " + input.getFeeTypeId()));
            BigDecimal qty = input.getQuantity() != null
                    ? input.getQuantity()
                    : resolveAutoQuantity(apartment, fee, billingYear, billingMonth);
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

    private List<InvoiceItem> rebuildUpdatedItems(Invoice invoice, List<FinanceDtos.InvoiceItemInput> itemInputs) {
        List<InvoiceItem> remainingExisting = new ArrayList<>(invoice.getItems());
        List<InvoiceItem> rebuilt = new ArrayList<>();

        for (FinanceDtos.InvoiceItemInput input : itemInputs) {
            InvoiceItem existing = matchExistingItem(remainingExisting, input);
            FeeType fee = (existing != null && existing.getFeeType().getId().equals(input.getFeeTypeId()))
                    ? existing.getFeeType()
                    : feeTypeRepository.findById(input.getFeeTypeId())
                            .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy loại phí ID " + input.getFeeTypeId()));

            BigDecimal qty = input.getQuantity() != null
                    ? input.getQuantity()
                    : (existing != null ? existing.getQuantity()
                    : resolveAutoQuantity(invoice.getApartment(), fee, invoice.getBillingYear(), invoice.getBillingMonth()));

            if (existing != null && existing.getFeeType().getId().equals(fee.getId())) {
                boolean qtyUnchanged = existing.getQuantity() != null
                        && qty != null
                        && existing.getQuantity().compareTo(qty) == 0;
                if (qtyUnchanged && input.getCustomUnitPrice() == null) {
                    rebuilt.add(InvoiceItem.builder()
                            .invoice(invoice)
                            .feeType(fee)
                            .feeNameSnapshot(existing.getFeeNameSnapshot())
                            .unitSnapshot(existing.getUnitSnapshot())
                            .calculationMethodSnapshot(existing.getCalculationMethodSnapshot())
                            .quantity(existing.getQuantity())
                            .unitPriceSnapshot(existing.getUnitPriceSnapshot())
                            .amount(existing.getAmount())
                            .note(input.getNote() != null ? input.getNote() : existing.getNote())
                            .calculationDetailJson(existing.getCalculationDetailJson())
                            .build());
                    continue;
                }
                BigDecimal fallbackUnitPrice = input.getCustomUnitPrice() != null
                        ? input.getCustomUnitPrice()
                        : existing.getUnitPriceSnapshot();
                rebuilt.add(buildItemWithPricing(
                        invoice, fee, qty, input.getCustomUnitPrice(), fallbackUnitPrice,
                        input.getNote() != null ? input.getNote() : existing.getNote()));
            } else {
                rebuilt.add(buildItemWithPricing(
                        invoice, fee, qty, input.getCustomUnitPrice(), fee.getDefaultUnitPrice(), input.getNote()));
            }
        }
        return rebuilt;
    }

    private InvoiceItem matchExistingItem(List<InvoiceItem> remainingExisting, FinanceDtos.InvoiceItemInput input) {
        if (input.getId() != null) {
            for (int i = 0; i < remainingExisting.size(); i++) {
                if (input.getId().equals(remainingExisting.get(i).getId())) {
                    return remainingExisting.remove(i);
                }
            }
        }
        if (input.getFeeTypeId() != null) {
            for (int i = 0; i < remainingExisting.size(); i++) {
                if (remainingExisting.get(i).getFeeType() != null
                        && input.getFeeTypeId().equals(remainingExisting.get(i).getFeeType().getId())) {
                    return remainingExisting.remove(i);
                }
            }
        }
        return null;
    }

    private InvoiceItem buildItemWithPricing(Invoice invoice,
                                             FeeType fee,
                                             BigDecimal qty,
                                             BigDecimal explicitCustomUnitPrice,
                                             BigDecimal fallbackUnitPrice,
                                             String note) {
        BigDecimal unitPrice;
        BigDecimal amount;
        String resolvedNote = note;
        String detailJson = null;

        if (explicitCustomUnitPrice != null) {
            unitPrice = explicitCustomUnitPrice;
            amount = unitPrice.multiply(qty).setScale(2, RoundingMode.HALF_UP);
        } else {
            UtilityType utilityType = fee.getCalculationMethod() == CalculationMethod.USAGE
                    ? (fee.getCategory() == FeeCategory.ELECTRICITY ? UtilityType.ELECTRICITY
                    : (fee.getCategory() == FeeCategory.WATER ? UtilityType.WATER : null))
                    : null;
            var tariffOpt = utilityType != null
                    ? utilityTariffService.resolveEffectiveTariff(utilityType, invoice.getBillingYear(), invoice.getBillingMonth())
                    : java.util.Optional.<UtilityTariff>empty();

            if (tariffOpt.isPresent()) {
                UtilityDtos.CostCalculationDto calc = utilityTariffService.calculateCost(qty, tariffOpt.get());
                amount = calc.getTotalAmount();
                unitPrice = qty.compareTo(BigDecimal.ZERO) > 0
                        ? amount.divide(qty, 2, RoundingMode.HALF_UP)
                        : BigDecimal.ZERO;
                detailJson = calc.getBreakdownJson();
                if (resolvedNote == null || resolvedNote.isBlank() || resolvedNote.startsWith("Biểu giá ")) {
                    resolvedNote = "Biểu giá " + calc.getTariffCode() + " (VAT " + calc.getVatPercent() + "%)";
                }
            } else {
                unitPrice = fallbackUnitPrice != null ? fallbackUnitPrice : fee.getDefaultUnitPrice();
                amount = unitPrice.multiply(qty).setScale(2, RoundingMode.HALF_UP);
            }
        }

        return InvoiceItem.builder()
                .invoice(invoice)
                .feeType(fee)
                .feeNameSnapshot(fee.getName())
                .unitSnapshot(fee.getUnit())
                .calculationMethodSnapshot(fee.getCalculationMethod())
                .quantity(qty)
                .unitPriceSnapshot(unitPrice)
                .amount(amount)
                .note(resolvedNote)
                .calculationDetailJson(detailJson)
                .build();
    }

    private java.util.Optional<InvoiceItem> buildAutoItemForFee(
            Invoice invoice,
            Apartment apartment,
            FeeType fee,
            int billingYear,
            int billingMonth,
            List<UtilityMeterReading> billedReadings) {
        if (fee.getCalculationMethod() == CalculationMethod.USAGE) {
            UtilityType utilityType = fee.getCategory() == FeeCategory.ELECTRICITY
                    ? UtilityType.ELECTRICITY
                    : (fee.getCategory() == FeeCategory.WATER ? UtilityType.WATER : null);
            if (utilityType == null) {
                return java.util.Optional.empty();
            }
            UtilityMeterReading reading = utilityMeterReadingRepository
                    .findByApartmentIdAndUtilityTypeAndBillingYearAndBillingMonth(
                            apartment.getId(), utilityType, billingYear, billingMonth)
                    .orElse(null);
            if (reading == null
                    || reading.getStatus() != UtilityReadingStatus.CONFIRMED
                    || reading.getBilledInvoiceId() != null
                    || reading.getConsumption() == null
                    || reading.getConsumption().compareTo(BigDecimal.ZERO) <= 0) {
                return java.util.Optional.empty();
            }

            BigDecimal qty = reading.getConsumption();
            BigDecimal amount;
            BigDecimal unitPrice;
            String note = null;
            String detailJson = reading.getTariffBreakdownJson();

            if (reading.getCalculatedTotalAmount() != null && reading.getTariffCodeSnapshot() != null) {
                amount = reading.getCalculatedTotalAmount();
                unitPrice = amount.divide(qty, 2, RoundingMode.HALF_UP);
                note = "Biểu giá " + reading.getTariffCodeSnapshot();
            } else {
                var tariffOpt = utilityTariffService.resolveEffectiveTariff(utilityType, billingYear, billingMonth);
                if (tariffOpt.isPresent()) {
                    UtilityDtos.CostCalculationDto calc = utilityTariffService.calculateCost(qty, tariffOpt.get());
                    amount = calc.getTotalAmount();
                    unitPrice = amount.divide(qty, 2, RoundingMode.HALF_UP);
                    note = "Biểu giá " + calc.getTariffCode() + " (VAT " + calc.getVatPercent() + "%)";
                    detailJson = calc.getBreakdownJson();
                    reading.setTariffId(calc.getTariffId());
                    reading.setTariffCodeSnapshot(calc.getTariffCode());
                    reading.setTariffBreakdownJson(calc.getBreakdownJson());
                    reading.setCalculatedSubtotal(calc.getSubtotal());
                    reading.setCalculatedVatAmount(calc.getVatAmount());
                    reading.setCalculatedSurchargeAmount(calc.getSurchargeAmount());
                    reading.setCalculatedTotalAmount(calc.getTotalAmount());
                } else {
                    unitPrice = fee.getDefaultUnitPrice();
                    amount = unitPrice.multiply(qty).setScale(2, RoundingMode.HALF_UP);
                }
            }

            billedReadings.add(reading);
            return java.util.Optional.of(InvoiceItem.builder()
                    .invoice(invoice)
                    .feeType(fee)
                    .feeNameSnapshot(fee.getName())
                    .unitSnapshot(fee.getUnit())
                    .calculationMethodSnapshot(fee.getCalculationMethod())
                    .quantity(qty)
                    .unitPriceSnapshot(unitPrice)
                    .amount(amount)
                    .note(note)
                    .calculationDetailJson(detailJson)
                    .build());
        }

        BigDecimal qty = resolveAutoQuantity(apartment, fee, billingYear, billingMonth);
        if (qty.compareTo(BigDecimal.ZERO) <= 0) {
            return java.util.Optional.empty();
        }
        BigDecimal amount = fee.getDefaultUnitPrice().multiply(qty).setScale(2, RoundingMode.HALF_UP);
        return java.util.Optional.of(InvoiceItem.builder()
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

    private void markReadingsAsBilled(List<UtilityMeterReading> readings, Long invoiceId) {
        if (readings == null || readings.isEmpty() || invoiceId == null) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        for (UtilityMeterReading r : readings) {
            r.setStatus(UtilityReadingStatus.BILLED);
            r.setBilledInvoiceId(invoiceId);
            r.setBilledAt(now);
            utilityMeterReadingRepository.save(r);
        }
    }

    private List<FeeType> resolveBatchFees(FinanceDtos.GenerateBatchInvoiceRequest req) {
        if (req.getFeeTypeIds() != null && !req.getFeeTypeIds().isEmpty()) {
            return feeTypeRepository.findAllById(req.getFeeTypeIds()).stream()
                    .filter(FeeType::isActive)
                    .toList();
        }
        return feeTypeRepository.findByActiveTrueOrderByNameAsc();
    }

    private BigDecimal resolveAutoQuantity(Apartment apartment, FeeType fee, int billingYear, int billingMonth) {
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
                } else if (fee.getCategory() == FeeCategory.OTHER) {
                    yield BigDecimal.valueOf(vehicleRepository.countByApartmentIdAndVehicleTypeAndStatus(
                            apartment.getId(), VehicleType.OTHER, VehicleStatus.ACTIVE));
                }
                yield BigDecimal.ZERO;
            }
            case USAGE -> {
                UtilityType utilityType = fee.getCategory() == FeeCategory.ELECTRICITY
                        ? UtilityType.ELECTRICITY
                        : (fee.getCategory() == FeeCategory.WATER ? UtilityType.WATER : null);
                if (utilityType == null) {
                    yield BigDecimal.ZERO;
                }
                yield utilityMeterReadingRepository
                        .findByApartmentIdAndUtilityTypeAndBillingYearAndBillingMonth(
                                apartment.getId(), utilityType, billingYear, billingMonth)
                        .map(UtilityMeterReading::getConsumption)
                        .orElse(BigDecimal.ZERO);
            }
        };
    }

    private void releaseReadingsForCancelledInvoice(Long invoiceId) {
        if (invoiceId == null) {
            return;
        }
        List<UtilityMeterReading> readings = utilityMeterReadingRepository.findByBilledInvoiceId(invoiceId);
        for (UtilityMeterReading reading : readings) {
            reading.setStatus(UtilityReadingStatus.CONFIRMED);
            reading.setBilledInvoiceId(null);
            reading.setBilledAt(null);
            utilityMeterReadingRepository.save(reading);
        }
    }

    private String generateInvoiceCode(String apartmentCode, int year, int month) {
        String base = String.format("HD-%d%02d-%s", year, month, apartmentCode.replaceAll("[^A-Za-z0-9]", ""));
        if (!invoiceRepository.existsByInvoiceCode(base)) {
            return base;
        }
        int seq = 2;
        while (invoiceRepository.existsByInvoiceCode(base + "-R" + seq)) {
            seq++;
        }
        return base + "-R" + seq;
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
        String safe = ExcelExportService.neutralizeSpreadsheetFormula(v);
        if (safe.contains(",") || safe.contains("\"") || safe.contains("\n")) {
            return "\"" + safe.replace("\"", "\"\"") + "\"";
        }
        return safe;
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

    private void publishSync(String moduleName, Long entityId) {
        try {
            eventPublisher.publishEvent(new SyncChangeEvent(moduleName, entityId, "UPSERT"));
        } catch (Exception ignored) {
        }
    }

    private FinanceDtos.InvoiceResponse toInvoiceDto(Invoice i, boolean includeDetails) {
        Apartment apt = i.getApartment();
        FinanceDtos.InvoiceResponse.InvoiceResponseBuilder builder = FinanceDtos.InvoiceResponse.builder()
                .id(i.getId())
                .invoiceCode(i.getInvoiceCode())
                .apartmentId(apt.getId())
                .apartmentCode(apt.getApartmentCode())
                .apartmentNumber(apt.getApartmentNumber())
                .floorNumber(apt.getFloorNumber())
                .floorName(apt.getFloor() != null ? apt.getFloor().getName() : "Tầng " + apt.getFloorNumber())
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
                .createdAt(i.getCreatedAt())
                .updatedAt(i.getUpdatedAt());

        if (includeDetails) {
            String buildingName = settingService.getValue("BUILDING_NAME",
                    apt.getBuilding() != null ? apt.getBuilding().getName() : "HomeHub BuildingCare");
            String buildingAddress = settingService.getValue("BUILDING_ADDRESS",
                    apt.getBuilding() != null ? apt.getBuilding().getAddress() : "");
            String buildingPhone = settingService.getValue("BUILDING_PHONE", "");
            String buildingLogo = settingService.getValue("BUILDING_LOGO_URL", "/logo-homehub.svg");
            builder.buildingName(buildingName)
                    .buildingAddress(buildingAddress)
                    .buildingPhone(buildingPhone)
                    .buildingLogoUrl(buildingLogo);

            Resident payer = null;
            List<ApartmentResident> activeRes = apartmentResidentRepository.findActiveWithUserByApartmentId(apt.getId());
            if (!activeRes.isEmpty()) {
                payer = activeRes.stream()
                        .filter(ApartmentResident::isPrimaryResident)
                        .findFirst()
                        .orElse(activeRes.get(0))
                        .getResident();
            } else {
                List<ApartmentResident> allActiveRes = apartmentResidentRepository.findByApartmentIdAndActiveTrue(apt.getId());
                if (!allActiveRes.isEmpty()) {
                    payer = allActiveRes.get(0).getResident();
                } else {
                    List<ApartmentOwner> owners = apartmentOwnerRepository.findByApartmentIdAndActiveTrue(apt.getId());
                    if (!owners.isEmpty()) {
                        payer = owners.get(0).getResident();
                    }
                }
            }
            if (payer != null) {
                builder.payerName(payer.getFullName()).payerPhone(payer.getPhone());
            }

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
                .qrTemplateUrl((a.getQrTemplateUrl() == null || a.getQrTemplateUrl().isBlank())
                        ? "/img/QR.jpg"
                        : a.getQrTemplateUrl())
                .active(a.isActive())
                .build();
    }
}
