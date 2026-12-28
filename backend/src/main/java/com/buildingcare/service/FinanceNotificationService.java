package com.buildingcare.service;

import com.buildingcare.common.PageResponse;
import com.buildingcare.dto.finance.FinanceNotificationDtos;
import com.buildingcare.entity.*;
import com.buildingcare.entity.enums.FinanceNotificationStatus;
import com.buildingcare.entity.enums.InvoiceStatus;
import com.buildingcare.entity.enums.NotificationType;
import com.buildingcare.entity.enums.UserStatus;
import com.buildingcare.exception.BusinessException;
import com.buildingcare.exception.ConflictException;
import com.buildingcare.exception.ForbiddenException;
import com.buildingcare.exception.ResourceNotFoundException;
import com.buildingcare.repository.*;
import com.buildingcare.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class FinanceNotificationService {

    public static final String REFERENCE_TYPE = "FINANCE_NOTIFICATION";

    private final FinanceNotificationRepository financeNotificationRepository;
    private final FinanceNotificationRecipientRepository recipientRepository;
    private final InvoiceRepository invoiceRepository;
    private final ApartmentResidentRepository apartmentResidentRepository;
    private final ApartmentOwnerRepository apartmentOwnerRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;
    private final BuildingService buildingService;
    private final ActivityLogService activityLogService;

    @Transactional(readOnly = true)
    public FinanceNotificationDtos.FinanceNotificationPreviewResponse preview(
            FinanceNotificationDtos.SaveFinanceNotificationRequest req) {
        List<Invoice> invoices = resolveTargetInvoices(
                req.getBillingMonth(), req.getBillingYear(), req.getApartmentId(), req.getInvoiceIds());

        Map<Long, List<Invoice>> byApartment = invoices.stream()
                .collect(Collectors.groupingBy(i -> i.getApartment().getId(), LinkedHashMap::new, Collectors.toList()));

        int estimatedRecipients = 0;
        for (Long aptId : byApartment.keySet()) {
            estimatedRecipients += resolveApartmentRecipientUsers(aptId).size();
        }

        BigDecimal totalAmount = invoices.stream().map(Invoice::getTotalAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal remainingAmount = invoices.stream().map(Invoice::getRemainingAmount).reduce(BigDecimal.ZERO, BigDecimal::add);

        return FinanceNotificationDtos.FinanceNotificationPreviewResponse.builder()
                .title(req.getTitle().trim())
                .summary(req.getSummary().trim())
                .description(req.getDescription().trim())
                .paymentReminder(trimOrNull(req.getPaymentReminder()))
                .billingMonth(req.getBillingMonth() != null ? req.getBillingMonth() : invoices.get(0).getBillingMonth())
                .billingYear(req.getBillingYear() != null ? req.getBillingYear() : invoices.get(0).getBillingYear())
                .invoiceCount(invoices.size())
                .apartmentCount(byApartment.size())
                .estimatedRecipientCount(estimatedRecipients)
                .totalAmount(totalAmount)
                .remainingAmount(remainingAmount)
                .invoices(invoices.stream().map(this::toInvoiceSummary).toList())
                .build();
    }

    @Transactional
    public FinanceNotificationDtos.FinanceNotificationResponse saveDraft(
            FinanceNotificationDtos.SaveFinanceNotificationRequest req) {
        User actor = getCurrentUser();
        List<Invoice> invoices = resolveTargetInvoices(
                req.getBillingMonth(), req.getBillingYear(), req.getApartmentId(), req.getInvoiceIds());

        FinanceNotification entity;
        if (req.getDraftId() != null) {
            entity = financeNotificationRepository.findById(req.getDraftId())
                    .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bản nháp thông báo tài chính"));
            if (entity.getStatus() == FinanceNotificationStatus.SENT) {
                throw new ConflictException("Thông báo đã được gửi, không thể chỉnh sửa");
            }
        } else {
            entity = FinanceNotification.builder()
                    .createdBy(actor)
                    .status(FinanceNotificationStatus.DRAFT)
                    .build();
        }

        applyContentFields(
                entity,
                req.getBillingMonth() != null ? req.getBillingMonth() : invoices.get(0).getBillingMonth(),
                req.getBillingYear() != null ? req.getBillingYear() : invoices.get(0).getBillingYear(),
                req.getApartmentId(),
                invoices,
                req.getTitle(),
                req.getSummary(),
                req.getDescription(),
                req.getPaymentReminder(),
                req.getSuggestedTone(),
                req.getRecommendation(),
                req.isAiGenerated(),
                req.getAiModel()
        );

        if (req.isMarkReviewed()) {
            entity.setStatus(FinanceNotificationStatus.REVIEWED);
            entity.setReviewedBy(actor);
            entity.setReviewedAt(LocalDateTime.now());
        } else if (entity.getStatus() == FinanceNotificationStatus.FAILED) {
            entity.setStatus(FinanceNotificationStatus.DRAFT);
            entity.setFailureReason(null);
        }

        FinanceNotification saved = financeNotificationRepository.save(entity);
        return toBatchResponse(saved);
    }

    @Transactional
    public FinanceNotificationDtos.FinanceNotificationResponse markReviewed(Long id) {
        FinanceNotification entity = financeNotificationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy thông báo tài chính"));
        if (entity.getStatus() == FinanceNotificationStatus.SENT) {
            throw new ConflictException("Thông báo đã được gửi trước đó");
        }
        User actor = getCurrentUser();
        entity.setStatus(FinanceNotificationStatus.REVIEWED);
        entity.setReviewedBy(actor);
        entity.setReviewedAt(LocalDateTime.now());
        return toBatchResponse(financeNotificationRepository.save(entity));
    }

    @Transactional
    public FinanceNotificationDtos.FinanceNotificationResponse sendNotification(
            FinanceNotificationDtos.SendFinanceNotificationRequest req) {
        if (!req.isConfirmed()) {
            throw new BusinessException("Vui lòng xác nhận trước khi gửi thông báo tài chính đến cư dân");
        }

        User actor = getCurrentUser();
        List<Invoice> invoices = resolveTargetInvoices(
                req.getBillingMonth(), req.getBillingYear(), req.getApartmentId(), req.getInvoiceIds());

        FinanceNotification entity;
        if (req.getDraftId() != null) {
            entity = financeNotificationRepository.findById(req.getDraftId())
                    .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bản nháp thông báo tài chính"));
            if (entity.getStatus() == FinanceNotificationStatus.SENT) {
                throw new ConflictException("Thông báo này đã được gửi trước đó, không thể gửi trùng");
            }
        } else {
            entity = FinanceNotification.builder()
                    .createdBy(actor)
                    .build();
        }

        applyContentFields(
                entity,
                req.getBillingMonth() != null ? req.getBillingMonth() : invoices.get(0).getBillingMonth(),
                req.getBillingYear() != null ? req.getBillingYear() : invoices.get(0).getBillingYear(),
                req.getApartmentId(),
                invoices,
                req.getTitle(),
                req.getSummary(),
                req.getDescription(),
                req.getPaymentReminder(),
                req.getSuggestedTone(),
                req.getRecommendation(),
                req.isAiGenerated(),
                req.getAiModel()
        );

        entity.setStatus(FinanceNotificationStatus.REVIEWED);
        if (entity.getReviewedBy() == null) {
            entity.setReviewedBy(actor);
            entity.setReviewedAt(LocalDateTime.now());
        }
        entity = financeNotificationRepository.save(entity);

        Map<Long, List<Invoice>> byApartment = invoices.stream()
                .collect(Collectors.groupingBy(i -> i.getApartment().getId(), LinkedHashMap::new, Collectors.toList()));

        int totalRecipients = 0;
        int sentCount = 0;
        int failedCount = 0;

        for (Map.Entry<Long, List<Invoice>> entry : byApartment.entrySet()) {
            Long apartmentId = entry.getKey();
            List<Invoice> aptInvoices = entry.getValue();
            Apartment apartment = aptInvoices.get(0).getApartment();
            String aptInvoiceCsv = aptInvoices.stream()
                    .map(i -> String.valueOf(i.getId()))
                    .collect(Collectors.joining(","));

            List<User> recipients = resolveApartmentRecipientUsers(apartmentId);
            for (User recipientUser : recipients) {
                totalRecipients++;
                if (recipientRepository.existsByFinanceNotificationIdAndResidentUserIdAndApartmentId(
                        entity.getId(), recipientUser.getId(), apartmentId)) {
                    continue;
                }
                try {
                    String shortBody = entity.getSummary();
                    Notification createdNotif = notificationService.createNotification(
                            recipientUser,
                            entity.getTitle(),
                            shortBody,
                            NotificationType.INVOICE,
                            REFERENCE_TYPE,
                            entity.getId()
                    );
                    recipientRepository.save(FinanceNotificationRecipient.builder()
                            .financeNotification(entity)
                            .residentUser(recipientUser)
                            .apartment(apartment)
                            .notification(createdNotif)
                            .invoiceIdsCsv(aptInvoiceCsv)
                            .deliveryStatus("SENT")
                            .build());
                    sentCount++;
                } catch (Exception ex) {
                    failedCount++;
                    recipientRepository.save(FinanceNotificationRecipient.builder()
                            .financeNotification(entity)
                            .residentUser(recipientUser)
                            .apartment(apartment)
                            .invoiceIdsCsv(aptInvoiceCsv)
                            .deliveryStatus("FAILED")
                            .errorMessage(ex.getMessage() != null && ex.getMessage().length() > 280
                                    ? ex.getMessage().substring(0, 280)
                                    : ex.getMessage())
                            .build());
                }
            }
        }

        if (totalRecipients == 0) {
            entity.setStatus(FinanceNotificationStatus.FAILED);
            entity.setFailureReason("Không tìm thấy tài khoản cư dân đang hoạt động gắn với các căn hộ đã chọn");
        } else if (sentCount == 0 && failedCount > 0) {
            entity.setStatus(FinanceNotificationStatus.FAILED);
            entity.setFailureReason("Gửi thông báo thất bại cho toàn bộ người nhận");
        } else {
            entity.setStatus(FinanceNotificationStatus.SENT);
            entity.setFailureReason(null);
            entity.setSentBy(actor);
            entity.setSentAt(LocalDateTime.now());
        }

        entity.setTotalRecipients(totalRecipients);
        entity.setSentCount(sentCount);
        entity.setFailedCount(failedCount);
        FinanceNotification saved = financeNotificationRepository.save(entity);

        activityLogService.log(
                actor.getId(),
                actor.getUsername(),
                "FINANCE_NOTIFICATION_SEND",
                REFERENCE_TYPE,
                saved.getId(),
                "Gửi thông báo tài chính '" + saved.getTitle() + "' tới " + sentCount + "/" + totalRecipients + " cư dân"
        );

        return toBatchResponse(saved);
    }

    @Transactional(readOnly = true)
    public PageResponse<FinanceNotificationDtos.FinanceNotificationResponse> listBatches(
            Integer billingMonth,
            Integer billingYear,
            FinanceNotificationStatus status,
            Pageable pageable) {
        Page<FinanceNotification> page = financeNotificationRepository.search(billingMonth, billingYear, status, pageable);
        return PageResponse.from(page, this::toBatchResponse);
    }

    @Transactional(readOnly = true)
    public FinanceNotificationDtos.FinanceNotificationStatsDto getStats() {
        return FinanceNotificationDtos.FinanceNotificationStatsDto.builder()
                .totalSentBatches(financeNotificationRepository.countByStatus(FinanceNotificationStatus.SENT))
                .totalDraftBatches(financeNotificationRepository.countByStatus(FinanceNotificationStatus.DRAFT)
                        + financeNotificationRepository.countByStatus(FinanceNotificationStatus.REVIEWED))
                .totalFailedBatches(financeNotificationRepository.countByStatus(FinanceNotificationStatus.FAILED))
                .totalResidentsReceived(recipientRepository.countDistinctDeliveredResidents())
                .unreadCount(recipientRepository.countUnreadDeliveries())
                .readCount(recipientRepository.countReadDeliveries())
                .failedDeliveries(recipientRepository.countFailedDeliveries())
                .build();
    }

    @Transactional(readOnly = true)
    public PageResponse<FinanceNotificationDtos.ResidentFinanceNotificationResponse> getResidentNotifications(
            Pageable pageable) {
        Long userId = SecurityUtils.getCurrentUserId();
        Page<FinanceNotificationRecipient> page = recipientRepository.findResidentNotifications(userId, pageable);
        return PageResponse.from(page, this::toResidentNotificationResponse);
    }

    @Transactional(readOnly = true)
    public FinanceNotificationDtos.ResidentFinanceNotificationResponse getResidentNotificationDetail(Long id) {
        Long userId = SecurityUtils.getCurrentUserId();
        FinanceNotificationRecipient recipient = recipientRepository.findByIdWithDetails(id)
                .or(() -> recipientRepository.findByNotificationIdAndResidentUserId(id, userId))
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy thông báo tài chính"));

        if (!recipient.getResidentUser().getId().equals(userId)) {
            throw new ForbiddenException("Bạn không có quyền xem thông báo tài chính của cư dân khác");
        }
        buildingService.requireResidentApartmentAccess(userId, recipient.getApartment().getId());

        if (recipient.getFinanceNotification().getStatus() != FinanceNotificationStatus.SENT) {
            throw new ResourceNotFoundException("Thông báo chưa được phát hành");
        }
        return toResidentNotificationResponse(recipient);
    }

    private List<Invoice> resolveTargetInvoices(
            Integer billingMonth,
            Integer billingYear,
            Long apartmentId,
            List<Long> invoiceIds) {
        List<Invoice> raw;
        if (invoiceIds != null && !invoiceIds.isEmpty()) {
            raw = invoiceRepository.findAllById(invoiceIds).stream()
                    .filter(inv -> inv.getStatus() != InvoiceStatus.CANCELLED)
                    .toList();
        } else {
            raw = invoiceRepository.searchInvoices(
                    null, apartmentId, billingMonth, billingYear, null, PageRequest.of(0, 200))
                    .getContent()
                    .stream()
                    .filter(inv -> inv.getStatus() != InvoiceStatus.CANCELLED)
                    .toList();
        }
        if (raw.isEmpty()) {
            throw new BusinessException("Không có hóa đơn hợp lệ nào để tạo thông báo tài chính");
        }
        return raw;
    }

    private List<User> resolveApartmentRecipientUsers(Long apartmentId) {
        Map<Long, User> uniqueUsers = new LinkedHashMap<>();
        for (ApartmentResident link : apartmentResidentRepository.findActiveWithUserByApartmentId(apartmentId)) {
            User user = link.getResident() != null ? link.getResident().getUser() : null;
            if (user != null && user.getStatus() == UserStatus.ACTIVE) {
                uniqueUsers.putIfAbsent(user.getId(), user);
            }
        }
        for (ApartmentOwner ownerLink : apartmentOwnerRepository.findActiveWithUserByApartmentId(apartmentId)) {
            User user = ownerLink.getResident() != null ? ownerLink.getResident().getUser() : null;
            if (user != null && user.getStatus() == UserStatus.ACTIVE) {
                uniqueUsers.putIfAbsent(user.getId(), user);
            }
        }
        return new ArrayList<>(uniqueUsers.values());
    }

    private void applyContentFields(
            FinanceNotification entity,
            Integer billingMonth,
            Integer billingYear,
            Long apartmentId,
            List<Invoice> invoices,
            String title,
            String summary,
            String description,
            String paymentReminder,
            String suggestedTone,
            String recommendation,
            boolean aiGenerated,
            String aiModel) {

        entity.setBillingMonth(billingMonth);
        entity.setBillingYear(billingYear);
        entity.setApartmentId(apartmentId);
        entity.setInvoiceIdsCsv(invoices.stream()
                .map(i -> String.valueOf(i.getId()))
                .collect(Collectors.joining(",")));
        entity.setTitle(title.trim());
        entity.setSummary(summary.trim());
        entity.setDescription(description.trim());
        entity.setPaymentReminder(trimOrNull(paymentReminder));
        entity.setSuggestedTone(trimOrNull(suggestedTone));
        entity.setRecommendation(trimOrNull(recommendation));
        entity.setAiGenerated(aiGenerated);
        entity.setAiModel(trimOrNull(aiModel));
    }

    private FinanceNotificationDtos.FinanceNotificationResponse toBatchResponse(FinanceNotification fn) {
        return FinanceNotificationDtos.FinanceNotificationResponse.builder()
                .id(fn.getId())
                .billingMonth(fn.getBillingMonth())
                .billingYear(fn.getBillingYear())
                .apartmentId(fn.getApartmentId())
                .invoiceIds(parseCsvIds(fn.getInvoiceIdsCsv()))
                .title(fn.getTitle())
                .summary(fn.getSummary())
                .description(fn.getDescription())
                .paymentReminder(fn.getPaymentReminder())
                .suggestedTone(fn.getSuggestedTone())
                .recommendation(fn.getRecommendation())
                .aiGenerated(fn.isAiGenerated())
                .aiModel(fn.getAiModel())
                .status(fn.getStatus())
                .failureReason(fn.getFailureReason())
                .createdByName(fn.getCreatedBy() != null ? fn.getCreatedBy().getFullName() : null)
                .reviewedByName(fn.getReviewedBy() != null ? fn.getReviewedBy().getFullName() : null)
                .reviewedAt(fn.getReviewedAt())
                .sentByName(fn.getSentBy() != null ? fn.getSentBy().getFullName() : null)
                .sentAt(fn.getSentAt())
                .totalRecipients(fn.getTotalRecipients())
                .sentCount(fn.getSentCount())
                .failedCount(fn.getFailedCount())
                .createdAt(fn.getCreatedAt())
                .build();
    }

    private FinanceNotificationDtos.ResidentFinanceNotificationResponse toResidentNotificationResponse(
            FinanceNotificationRecipient rec) {
        FinanceNotification fn = rec.getFinanceNotification();
        Notification notif = rec.getNotification();
        List<Long> invIds = parseCsvIds(rec.getInvoiceIdsCsv());
        List<Invoice> liveInvoices = invIds.isEmpty()
                ? List.of()
                : invoiceRepository.findAllById(invIds).stream()
                    .filter(inv -> inv.getApartment().getId().equals(rec.getApartment().getId()))
                    .toList();

        BigDecimal totalAmount = liveInvoices.stream().map(Invoice::getTotalAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal paidAmount = liveInvoices.stream().map(Invoice::getPaidAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal remainingAmount = liveInvoices.stream().map(Invoice::getRemainingAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        LocalDate nearestDue = liveInvoices.stream()
                .map(Invoice::getDueDate)
                .filter(Objects::nonNull)
                .min(LocalDate::compareTo)
                .orElse(null);

        return FinanceNotificationDtos.ResidentFinanceNotificationResponse.builder()
                .id(rec.getId())
                .financeNotificationId(fn.getId())
                .notificationId(notif != null ? notif.getId() : null)
                .apartmentId(rec.getApartment().getId())
                .apartmentCode(rec.getApartment().getApartmentCode())
                .billingMonth(fn.getBillingMonth())
                .billingYear(fn.getBillingYear())
                .title(fn.getTitle())
                .summary(fn.getSummary())
                .description(fn.getDescription())
                .paymentReminder(fn.getPaymentReminder())
                .read(notif != null && notif.isRead())
                .readAt(notif != null ? notif.getReadAt() : null)
                .createdAt(rec.getCreatedAt())
                .totalAmount(totalAmount)
                .paidAmount(paidAmount)
                .remainingAmount(remainingAmount)
                .nearestDueDate(nearestDue)
                .invoices(liveInvoices.stream().map(this::toInvoiceSummary).toList())
                .build();
    }

    private FinanceNotificationDtos.InvoiceSummaryDto toInvoiceSummary(Invoice inv) {
        List<String> feeNames = inv.getItems() == null
                ? List.of()
                : inv.getItems().stream()
                    .map(InvoiceItem::getFeeNameSnapshot)
                    .distinct()
                    .toList();
        return FinanceNotificationDtos.InvoiceSummaryDto.builder()
                .id(inv.getId())
                .invoiceCode(inv.getInvoiceCode())
                .apartmentId(inv.getApartment().getId())
                .apartmentCode(inv.getApartment().getApartmentCode())
                .billingMonth(inv.getBillingMonth())
                .billingYear(inv.getBillingYear())
                .dueDate(inv.getDueDate())
                .totalAmount(inv.getTotalAmount())
                .paidAmount(inv.getPaidAmount())
                .remainingAmount(inv.getRemainingAmount())
                .status(inv.getStatus())
                .note(inv.getNote())
                .feeNames(feeNames)
                .build();
    }

    private List<Long> parseCsvIds(String csv) {
        if (csv == null || csv.isBlank()) {
            return List.of();
        }
        return Arrays.stream(csv.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(Long::valueOf)
                .toList();
    }

    private String trimOrNull(String value) {
        if (value == null) return null;
        String t = value.trim();
        return t.isEmpty() ? null : t;
    }

    private User getCurrentUser() {
        return userRepository.findById(SecurityUtils.getCurrentUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng hiện tại"));
    }
}
