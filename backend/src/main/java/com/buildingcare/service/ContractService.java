package com.buildingcare.service;

import com.buildingcare.common.PageResponse;
import com.buildingcare.dto.contract.ContractDtos;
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
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class ContractService {

    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100.00");

    private final ApartmentContractRepository contractRepository;
    private final ContractHistoryRepository historyRepository;
    private final ApartmentRepository apartmentRepository;
    private final ResidentRepository residentRepository;
    private final ApartmentOwnerRepository apartmentOwnerRepository;
    private final ApartmentResidentRepository apartmentResidentRepository;
    private final ResidencyRelationshipLogRepository relationshipLogRepository;
    private final ResidencyRequestRepository residencyRequestRepository;
    private final VehicleRepository vehicleRepository;
    private final UserRepository userRepository;
    private final FileStorageService fileStorageService;
    private final NotificationService notificationService;
    private final ActivityLogService activityLogService;
    private final SettingService settingService;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional(readOnly = true)
    public PageResponse<ContractDtos.ContractResponse> searchContracts(String keyword,
                                                                      Long apartmentId,
                                                                      ContractType contractType,
                                                                      ContractStatus status,
                                                                      LocalDate startFrom,
                                                                      LocalDate startTo,
                                                                      Pageable pageable) {
        Page<ApartmentContract> page = contractRepository.searchContracts(
                keyword, apartmentId, contractType, status, startFrom, startTo, pageable);
        List<Integer> thresholds = getAlertThresholds();
        return PageResponse.from(page, c -> toDto(c, false, thresholds));
    }

    @Transactional(readOnly = true)
    public List<ContractDtos.ContractResponse> getMyContracts() {
        Resident resident = residentRepository.findByUserIdAndDeletedAtIsNull(SecurityUtils.getCurrentUserId())
                .orElseThrow(() -> new ForbiddenException("Tài khoản chưa có hồ sơ cư dân"));
        List<Long> ownedApartmentIds = apartmentOwnerRepository.findByResidentIdAndActiveTrue(resident.getId())
                .stream()
                .map(ao -> ao.getApartment().getId())
                .toList();
        List<Long> effectiveOwned = ownedApartmentIds.isEmpty() ? List.of(-1L) : ownedApartmentIds;
        List<Integer> thresholds = getAlertThresholds();
        return contractRepository.findVisibleForResident(resident.getId(), effectiveOwned)
                .stream()
                .map(c -> toDto(c, false, thresholds))
                .toList();
    }

    @Transactional(readOnly = true)
    public ContractDtos.ContractResponse getById(Long id) {
        ApartmentContract contract = contractRepository.findDetailById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hợp đồng"));
        enforceReadAccess(contract);
        return toDto(contract, true, getAlertThresholds());
    }

    @Transactional(readOnly = true)
    public ContractDtos.ContractAlertSummaryDto getAlertSummary() {
        List<Integer> thresholds = getAlertThresholds();
        int maxDays = thresholds.isEmpty() ? 30 : Collections.max(thresholds);
        LocalDate today = LocalDate.now();
        long expiringCount = contractRepository.findExpiringActiveContracts(today, today.plusDays(maxDays)).size();
        long expiredCount = contractRepository.countByStatusAndDeletedAtIsNull(ContractStatus.EXPIRED);
        long pendingCount = contractRepository.countByStatusAndDeletedAtIsNull(ContractStatus.PENDING)
                + contractRepository.countByStatusAndDeletedAtIsNull(ContractStatus.DRAFT)
                + contractRepository.countByStatusAndDeletedAtIsNull(ContractStatus.NEED_MORE_INFO);
        long rejectedCount = contractRepository.countByStatusAndDeletedAtIsNull(ContractStatus.REJECTED);

        return ContractDtos.ContractAlertSummaryDto.builder()
                .expiringWithin30Count(expiringCount)
                .expiredCount(expiredCount)
                .pendingVerifyCount(pendingCount)
                .rejectedCount(rejectedCount)
                .alertThresholds(settingService.getValue("CONTRACT_ALERT_DAYS", "30,15,7"))
                .build();
    }

    @Transactional
    public ContractDtos.ContractResponse createContract(ContractDtos.SaveContractRequest req) {
        String code = req.getContractCode().trim().toUpperCase(Locale.ROOT);
        if (contractRepository.existsByContractCodeIgnoreCaseAndDeletedAtIsNull(code)) {
            throw new ConflictException("Mã hợp đồng " + code + " đã tồn tại");
        }
        validateDates(req.getContractType(), req.getStartDate(), req.getEndDate());

        Apartment apartment = apartmentRepository.findByIdAndDeletedAtIsNull(req.getApartmentId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy căn hộ"));
        User actor = findCurrentUserOrThrow();
        Resident signerResident = resolveExistingResident(req.getSignerResidentId(), req.getSignerPhone(), req.getSignerEmail());
        ResidencyRequest linkedReq = resolveResidencyRequest(req.getResidencyRequestId());

        ContractStatus initialStatus = req.isSubmitForVerification() ? ContractStatus.PENDING : ContractStatus.DRAFT;
        boolean alsoResiding = req.getAlsoResiding() != null ? req.getAlsoResiding() : (req.getContractType() != ContractType.OTHER);

        ApartmentContract contract = ApartmentContract.builder()
                .contractCode(code)
                .contractType(req.getContractType())
                .apartment(apartment)
                .signerResident(signerResident)
                .signerName(req.getSignerName().trim())
                .signerPhone(normalizePhone(req.getSignerPhone()))
                .signerEmail(trimLower(req.getSignerEmail()))
                .signerIdCard(trimOrNull(req.getSignerIdCard()))
                .signerRole(req.getSignerRole())
                .signedDate(req.getSignedDate())
                .startDate(req.getStartDate())
                .endDate(req.getEndDate())
                .contractValue(req.getContractValue())
                .status(initialStatus)
                .alsoResiding(alsoResiding)
                .ownershipPercentage(req.getOwnershipPercentage())
                .residencyRequest(linkedReq)
                .note(trimOrNull(req.getNote()))
                .createdBy(actor)
                .syncSource("HOMEHUB")
                .build();

        contract = contractRepository.save(contract);
        recordHistory(contract, "CREATE", null, initialStatus.name(), null,
                "Tạo hợp đồng " + code + " cho căn hộ " + apartment.getApartmentCode(), actor);
        activityLogService.log(actor.getId(), actor.getUsername(), "CREATE_CONTRACT",
                "APARTMENT_CONTRACT", contract.getId(),
                "Tạo hợp đồng " + code + " (" + req.getContractType() + ") căn hộ " + apartment.getApartmentCode());

        publishSyncEvent(contract.getId(), "UPSERT");
        return toDto(contract, true, getAlertThresholds());
    }

    @Transactional
    public ContractDtos.ContractResponse updateContract(Long id, ContractDtos.SaveContractRequest req) {
        ApartmentContract contract = contractRepository.findDetailById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hợp đồng"));

        if (contract.getStatus() == ContractStatus.ACTIVE || contract.getStatus() == ContractStatus.TERMINATED
                || contract.getStatus() == ContractStatus.EXPIRED) {
            throw new BusinessException("Chỉ có thể chỉnh sửa hợp đồng đang ở trạng thái Nháp, Chờ xác minh, Cần bổ sung hoặc Bị từ chối");
        }
        validateDates(req.getContractType(), req.getStartDate(), req.getEndDate());

        String code = req.getContractCode().trim().toUpperCase(Locale.ROOT);
        if (!code.equalsIgnoreCase(contract.getContractCode())
                && contractRepository.existsByContractCodeIgnoreCaseAndDeletedAtIsNull(code)) {
            throw new ConflictException("Mã hợp đồng " + code + " đã tồn tại");
        }

        Apartment apartment = apartmentRepository.findByIdAndDeletedAtIsNull(req.getApartmentId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy căn hộ"));
        User actor = findCurrentUserOrThrow();
        Resident signerResident = resolveExistingResident(req.getSignerResidentId(), req.getSignerPhone(), req.getSignerEmail());
        ResidencyRequest linkedReq = resolveResidencyRequest(req.getResidencyRequestId());

        String fromStatus = contract.getStatus().name();
        ContractStatus nextStatus = contract.getStatus();
        if (req.isSubmitForVerification() || contract.getStatus() == ContractStatus.NEED_MORE_INFO
                || contract.getStatus() == ContractStatus.REJECTED) {
            nextStatus = ContractStatus.PENDING;
        }

        contract.setContractCode(code);
        contract.setContractType(req.getContractType());
        contract.setApartment(apartment);
        contract.setSignerResident(signerResident);
        contract.setSignerName(req.getSignerName().trim());
        contract.setSignerPhone(normalizePhone(req.getSignerPhone()));
        contract.setSignerEmail(trimLower(req.getSignerEmail()));
        contract.setSignerIdCard(trimOrNull(req.getSignerIdCard()));
        contract.setSignerRole(req.getSignerRole());
        contract.setSignedDate(req.getSignedDate());
        contract.setStartDate(req.getStartDate());
        contract.setEndDate(req.getEndDate());
        contract.setContractValue(req.getContractValue());
        if (req.getAlsoResiding() != null) {
            contract.setAlsoResiding(req.getAlsoResiding());
        }
        contract.setOwnershipPercentage(req.getOwnershipPercentage());
        contract.setResidencyRequest(linkedReq);
        contract.setNote(trimOrNull(req.getNote()));
        contract.setStatus(nextStatus);
        if (nextStatus == ContractStatus.PENDING) {
            contract.setRejectionReason(null);
        }
        contract.setSyncSource("HOMEHUB");

        contract = contractRepository.save(contract);
        recordHistory(contract, "UPDATE", fromStatus, nextStatus.name(), null,
                "Cập nhật thông tin hợp đồng " + contract.getContractCode(), actor);
        activityLogService.log(actor.getId(), actor.getUsername(), "UPDATE_CONTRACT",
                "APARTMENT_CONTRACT", contract.getId(), "Cập nhật hợp đồng " + contract.getContractCode());

        publishSyncEvent(contract.getId(), "UPSERT");
        return toDto(contract, true, getAlertThresholds());
    }

    @Transactional
    public ContractDtos.ContractResponse uploadDocument(Long id, MultipartFile file) {
        ApartmentContract contract = contractRepository.findDetailById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hợp đồng"));

        User actor = findCurrentUserOrThrow();
        FileStorageService.StoredProtectedFile stored = fileStorageService.storeProtectedContractDocument(file);

        // Uploading a scan strictly attaches the file; it NEVER auto-verifies or creates ownership/residency.
        contract.setDocumentStoredPath(stored.storedPath());
        contract.setDocumentFileName(stored.fileName());
        contract.setDocumentContentType(stored.contentType());
        contract.setDocumentFileSize(stored.size());
        contract.setSyncSource("HOMEHUB");
        contract = contractRepository.save(contract);

        recordHistory(contract, "UPLOAD_DOCUMENT", contract.getStatus().name(), contract.getStatus().name(), null,
                "Tải lên file hợp đồng: " + stored.fileName(), actor);
        activityLogService.log(actor.getId(), actor.getUsername(), "UPLOAD_CONTRACT_FILE",
                "APARTMENT_CONTRACT", contract.getId(), "Tải lên file hợp đồng " + stored.fileName());

        publishSyncEvent(contract.getId(), "UPSERT");
        return toDto(contract, true, getAlertThresholds());
    }

    @Transactional(readOnly = true)
    public DocumentDownload downloadDocument(Long id) {
        ApartmentContract contract = contractRepository.findDetailById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hợp đồng"));
        enforceReadAccess(contract);
        if (contract.getDocumentStoredPath() == null || contract.getDocumentStoredPath().isBlank()) {
            throw new ResourceNotFoundException("Hợp đồng này chưa có file đính kèm");
        }
        Resource resource = fileStorageService.loadProtectedContractDocument(contract.getDocumentStoredPath());
        return new DocumentDownload(
                resource,
                contract.getDocumentFileName() != null ? contract.getDocumentFileName() : contract.getContractCode() + ".pdf",
                contract.getDocumentContentType() != null ? contract.getDocumentContentType() : "application/pdf"
        );
    }

    @Transactional
    public ContractDtos.ContractResponse verifyContract(Long id, ContractDtos.VerifyContractRequest req) {
        ApartmentContract contract = contractRepository.findDetailById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hợp đồng"));

        if (contract.getStatus() == ContractStatus.ACTIVE) {
            throw new ConflictException("Hợp đồng này đã được xác minh trước đó");
        }
        if (contract.getStatus() == ContractStatus.TERMINATED || contract.getStatus() == ContractStatus.EXPIRED) {
            throw new BusinessException("Không thể xác minh hợp đồng đã kết thúc hoặc hết hạn");
        }
        if (contract.getDocumentStoredPath() == null || contract.getDocumentStoredPath().isBlank()) {
            throw new BusinessException("Vui lòng tải lên bản scan hợp đồng (PDF/JPG/PNG) trước khi xác minh");
        }

        User verifier = findCurrentUserOrThrow();
        LocalDateTime now = LocalDateTime.now();
        Apartment apartment = contract.getApartment();
        String fromStatus = contract.getStatus().name();

        if (req != null) {
            if (req.getOwnershipPercentage() != null) {
                contract.setOwnershipPercentage(req.getOwnershipPercentage());
            }
            if (req.getAlsoResiding() != null) {
                contract.setAlsoResiding(req.getAlsoResiding());
            }
            if (req.getNote() != null && !req.getNote().isBlank()) {
                contract.setNote(req.getNote().trim());
            }
        }

        Resident signer = ensureSignerResidentForVerification(contract);
        contract.setSignerResident(signer);

        if (contract.getContractType() == ContractType.SALE) {
            linkOwnershipOnVerify(contract, apartment, signer, verifier, now);
        } else if (contract.getContractType() == ContractType.RENT) {
            linkTenancyOnVerify(contract, apartment, signer, verifier, now);
        }

        ContractStatus finalStatus = (contract.getEndDate() != null && contract.getEndDate().isBefore(LocalDate.now()))
                ? ContractStatus.EXPIRED
                : ContractStatus.ACTIVE;
        contract.setStatus(finalStatus);
        contract.setVerifiedBy(verifier);
        contract.setVerifiedAt(now);
        contract.setRejectionReason(null);
        contract.setSyncSource("HOMEHUB");
        contract = contractRepository.save(contract);

        recordHistory(contract, "VERIFY", fromStatus, finalStatus.name(), null,
                "Xác minh hợp đồng " + contract.getContractCode() + " (" + contract.getContractType() + ")", verifier);
        activityLogService.log(verifier.getId(), verifier.getUsername(), "VERIFY_CONTRACT",
                "APARTMENT_CONTRACT", contract.getId(),
                "Xác minh hợp đồng " + contract.getContractCode() + " căn hộ " + apartment.getApartmentCode());

        if (signer != null && signer.getUser() != null) {
            notificationService.notifyUser(
                    signer.getUser(),
                    "Hợp đồng " + contract.getContractCode() + " đã được xác minh",
                    "Hợp đồng căn hộ " + apartment.getApartmentCode() + " đã được Ban quản lý xác minh hiệu lực.",
                    NotificationType.CONTRACT, "APARTMENT_CONTRACT", contract.getId());
        }

        publishSyncEvent(contract.getId(), "UPSERT");
        return toDto(contract, true, getAlertThresholds());
    }

    @Transactional
    public ContractDtos.ContractResponse rejectContract(Long id, ContractDtos.ReasonRequest req) {
        ApartmentContract contract = contractRepository.findDetailById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hợp đồng"));
        if (contract.getStatus() == ContractStatus.ACTIVE || contract.getStatus() == ContractStatus.TERMINATED) {
            throw new BusinessException("Không thể từ chối hợp đồng đang có hiệu lực hoặc đã chấm dứt");
        }
        User actor = findCurrentUserOrThrow();
        String fromStatus = contract.getStatus().name();
        contract.setStatus(ContractStatus.REJECTED);
        contract.setRejectionReason(req.getReason().trim());
        contract.setSyncSource("HOMEHUB");
        contract = contractRepository.save(contract);

        recordHistory(contract, "REJECT", fromStatus, ContractStatus.REJECTED.name(), req.getReason().trim(),
                "Từ chối hợp đồng: " + req.getReason().trim(), actor);
        activityLogService.log(actor.getId(), actor.getUsername(), "REJECT_CONTRACT",
                "APARTMENT_CONTRACT", contract.getId(), "Từ chối hợp đồng " + contract.getContractCode());

        if (contract.getSignerResident() != null && contract.getSignerResident().getUser() != null) {
            notificationService.notifyUser(contract.getSignerResident().getUser(),
                    "Hợp đồng " + contract.getContractCode() + " bị từ chối",
                    "Lý do: " + req.getReason().trim(),
                    NotificationType.CONTRACT, "APARTMENT_CONTRACT", contract.getId());
        }

        publishSyncEvent(contract.getId(), "UPSERT");
        return toDto(contract, true, getAlertThresholds());
    }

    @Transactional
    public ContractDtos.ContractResponse requestMoreInfo(Long id, ContractDtos.ReasonRequest req) {
        ApartmentContract contract = contractRepository.findDetailById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hợp đồng"));
        if (contract.getStatus() == ContractStatus.ACTIVE || contract.getStatus() == ContractStatus.TERMINATED) {
            throw new BusinessException("Chỉ có thể yêu cầu bổ sung đối với hợp đồng chưa kích hoạt");
        }
        User actor = findCurrentUserOrThrow();
        String fromStatus = contract.getStatus().name();
        contract.setStatus(ContractStatus.NEED_MORE_INFO);
        contract.setRejectionReason(req.getReason().trim());
        contract.setSyncSource("HOMEHUB");
        contract = contractRepository.save(contract);

        recordHistory(contract, "REQUEST_MORE_INFO", fromStatus, ContractStatus.NEED_MORE_INFO.name(), req.getReason().trim(),
                "Yêu cầu bổ sung hồ sơ hợp đồng: " + req.getReason().trim(), actor);
        activityLogService.log(actor.getId(), actor.getUsername(), "CONTRACT_REQUEST_MORE_INFO",
                "APARTMENT_CONTRACT", contract.getId(), "Yêu cầu bổ sung hợp đồng " + contract.getContractCode());

        if (contract.getSignerResident() != null && contract.getSignerResident().getUser() != null) {
            notificationService.notifyUser(contract.getSignerResident().getUser(),
                    "Yêu cầu bổ sung hợp đồng " + contract.getContractCode(),
                    req.getReason().trim(),
                    NotificationType.CONTRACT, "APARTMENT_CONTRACT", contract.getId());
        }

        publishSyncEvent(contract.getId(), "UPSERT");
        return toDto(contract, true, getAlertThresholds());
    }

    @Transactional
    public ContractDtos.ContractResponse extendContract(Long id, ContractDtos.ExtendContractRequest req) {
        ApartmentContract contract = contractRepository.findDetailById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hợp đồng"));
        if (contract.getStatus() != ContractStatus.ACTIVE && contract.getStatus() != ContractStatus.EXPIRED) {
            throw new BusinessException("Chỉ có thể gia hạn hợp đồng đang hiệu lực hoặc vừa hết hạn");
        }
        if (req.getNewEndDate().isBefore(contract.getStartDate())) {
            throw new BusinessException("Ngày kết thúc gia hạn phải sau ngày bắt đầu hợp đồng");
        }
        if (contract.getEndDate() != null && !req.getNewEndDate().isAfter(contract.getEndDate())) {
            throw new BusinessException("Ngày gia hạn mới phải lớn hơn ngày kết thúc hiện tại");
        }

        User actor = findCurrentUserOrThrow();
        String fromStatus = contract.getStatus().name();
        contract.setEndDate(req.getNewEndDate());
        contract.setStatus(ContractStatus.ACTIVE);
        contract.setLastExpiryAlertDays(null);
        if (req.getNote() != null && !req.getNote().isBlank()) {
            contract.setNote(appendNote(contract.getNote(), "Gia hạn: " + req.getNote().trim()));
        }
        contract.setSyncSource("HOMEHUB");

        if (contract.getContractType() == ContractType.RENT && contract.getLinkedResidencyId() != null) {
            Optional<ApartmentResident> linkedOpt = apartmentResidentRepository.findById(contract.getLinkedResidencyId());
            if (linkedOpt.isPresent()) {
                ApartmentResident ar = linkedOpt.get();
                if (ar.isActive()) {
                    ar.setEndDate(req.getNewEndDate());
                    ar.setStatus(ResidencyStatus.ACTIVE);
                    apartmentResidentRepository.save(ar);
                } else if (contract.getSignerResident() != null) {
                    ApartmentResident renewed = ApartmentResident.builder()
                            .apartment(contract.getApartment())
                            .resident(contract.getSignerResident())
                            .relationshipType(RelationshipType.TENANT)
                            .startDate(LocalDate.now())
                            .endDate(req.getNewEndDate())
                            .primaryResident(true)
                            .active(true)
                            .status(ResidencyStatus.ACTIVE)
                            .approvedBy(actor)
                            .approvedAt(LocalDateTime.now())
                            .note("Gia hạn từ hợp đồng " + contract.getContractCode())
                            .build();
                    renewed = apartmentResidentRepository.save(renewed);
                    contract.setLinkedResidencyId(renewed.getId());
                    if (contract.getApartment().getStatus() == ApartmentStatus.EMPTY) {
                        contract.getApartment().setStatus(ApartmentStatus.OCCUPIED);
                        apartmentRepository.save(contract.getApartment());
                    }
                }
                recordRelationshipLog(contract.getApartment(), contract.getSignerResident(),
                        contract.getResidencyRequest() != null ? contract.getResidencyRequest().getId() : null,
                        "CONTRACT", "CONTRACT_EXTENDED", actor,
                        "Gia hạn hợp đồng thuê " + contract.getContractCode() + " đến " + req.getNewEndDate());
            }
        }

        contract = contractRepository.save(contract);
        recordHistory(contract, "EXTEND", fromStatus, ContractStatus.ACTIVE.name(), req.getNote(),
                "Gia hạn hợp đồng đến ngày " + req.getNewEndDate(), actor);
        activityLogService.log(actor.getId(), actor.getUsername(), "EXTEND_CONTRACT",
                "APARTMENT_CONTRACT", contract.getId(), "Gia hạn hợp đồng " + contract.getContractCode());

        publishSyncEvent(contract.getId(), "UPSERT");
        return toDto(contract, true, getAlertThresholds());
    }

    @Transactional
    public ContractDtos.ContractResponse terminateContract(Long id, ContractDtos.ReasonRequest req) {
        ApartmentContract contract = contractRepository.findDetailById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hợp đồng"));
        if (contract.getStatus() == ContractStatus.TERMINATED) {
            throw new ConflictException("Hợp đồng này đã được chấm dứt trước đó");
        }
        if (contract.getStatus() != ContractStatus.ACTIVE && contract.getStatus() != ContractStatus.EXPIRED) {
            throw new BusinessException("Chỉ có thể chấm dứt hợp đồng đang hiệu lực hoặc hết hạn");
        }

        User actor = findCurrentUserOrThrow();
        LocalDateTime now = LocalDateTime.now();
        String fromStatus = contract.getStatus().name();
        String reason = req.getReason().trim();

        contract.setStatus(ContractStatus.TERMINATED);
        contract.setTerminationReason(reason);
        contract.setTerminatedBy(actor);
        contract.setTerminatedAt(now);
        contract.setSyncSource("HOMEHUB");

        if (contract.getContractType() == ContractType.RENT && contract.getLinkedResidencyId() != null) {
            endLinkedTenancy(contract, ResidencyStatus.ENDED, "Chấm dứt hợp đồng " + contract.getContractCode() + ": " + reason, actor);
        }

        contract = contractRepository.save(contract);
        recordHistory(contract, "TERMINATE", fromStatus, ContractStatus.TERMINATED.name(), reason,
                "Chấm dứt hợp đồng: " + reason, actor);
        activityLogService.log(actor.getId(), actor.getUsername(), "TERMINATE_CONTRACT",
                "APARTMENT_CONTRACT", contract.getId(),
                "Chấm dứt hợp đồng " + contract.getContractCode() + ": " + reason);

        if (contract.getSignerResident() != null && contract.getSignerResident().getUser() != null) {
            notificationService.notifyUser(contract.getSignerResident().getUser(),
                    "Hợp đồng " + contract.getContractCode() + " đã chấm dứt",
                    "Lý do: " + reason,
                    NotificationType.CONTRACT, "APARTMENT_CONTRACT", contract.getId());
        }

        publishSyncEvent(contract.getId(), "UPSERT");
        return toDto(contract, true, getAlertThresholds());
    }

    @Transactional
    public int sweepExpiredAndExpiringContracts() {
        LocalDate today = LocalDate.now();
        int changed = 0;

        List<ApartmentContract> expired = contractRepository.findExpiredActiveContracts(today);
        for (ApartmentContract contract : expired) {
            String from = contract.getStatus().name();
            contract.setStatus(ContractStatus.EXPIRED);
            contract.setLastExpiryAlertDays(0);
            contract.setSyncSource("SYSTEM");
            if (contract.getContractType() == ContractType.RENT && contract.getLinkedResidencyId() != null) {
                endLinkedTenancy(contract, ResidencyStatus.EXPIRED,
                        "Hợp đồng thuê " + contract.getContractCode() + " hết hạn ngày " + contract.getEndDate(), null);
            }
            contractRepository.save(contract);
            recordHistory(contract, "AUTO_EXPIRE", from, ContractStatus.EXPIRED.name(), null,
                    "Tự động chuyển hết hạn khi quá ngày " + contract.getEndDate(), null);
            notifyManagersAndSigner(contract,
                    "Hợp đồng đã hết hạn: " + contract.getContractCode(),
                    "Hợp đồng " + contract.getContractCode() + " căn hộ " + contract.getApartment().getApartmentCode()
                            + " đã hết hạn vào ngày " + contract.getEndDate() + ".");
            publishSyncEvent(contract.getId(), "UPSERT");
            changed++;
        }

        List<Integer> thresholds = getAlertThresholds();
        if (!thresholds.isEmpty()) {
            int maxThreshold = Collections.max(thresholds);
            List<ApartmentContract> candidates = contractRepository.findExpiringActiveContracts(today, today.plusDays(maxThreshold));
            for (ApartmentContract contract : candidates) {
                long daysLeft = ChronoUnit.DAYS.between(today, contract.getEndDate());
                Integer matchedThreshold = thresholds.stream()
                        .sorted()
                        .filter(t -> daysLeft <= t)
                        .findFirst()
                        .orElse(null);
                if (matchedThreshold == null) {
                    continue;
                }
                if (contract.getLastExpiryAlertDays() != null && contract.getLastExpiryAlertDays() <= matchedThreshold) {
                    continue;
                }
                contract.setLastExpiryAlertDays(matchedThreshold);
                contractRepository.save(contract);
                notifyManagersAndSigner(contract,
                        "Cảnh báo hợp đồng sắp hết hạn (" + matchedThreshold + " ngày): " + contract.getContractCode(),
                        "Hợp đồng " + contract.getContractCode() + " (căn hộ "
                                + contract.getApartment().getApartmentCode() + ") còn " + daysLeft
                                + " ngày trước khi hết hạn (" + contract.getEndDate() + ").");
                changed++;
            }
        }
        return changed;
    }

    private void linkOwnershipOnVerify(ApartmentContract contract,
                                       Apartment apartment,
                                       Resident buyer,
                                       User verifier,
                                       LocalDateTime now) {
        BigDecimal requestedPct = contract.getOwnershipPercentage() != null
                ? contract.getOwnershipPercentage()
                : ONE_HUNDRED;

        Optional<ApartmentOwner> existingActive = apartmentOwnerRepository
                .findByApartmentIdAndResidentIdAndActiveTrue(apartment.getId(), buyer.getId());
        if (existingActive.isPresent()) {
            contract.setLinkedOwnerId(existingActive.get().getId());
        } else {
            BigDecimal currentTotal = apartmentOwnerRepository.sumActiveOwnershipPercentage(apartment.getId());
            if (currentTotal.add(requestedPct).compareTo(ONE_HUNDRED) > 0) {
                throw new ConflictException("Tổng tỷ lệ sở hữu hiện tại của căn hộ " + apartment.getApartmentCode()
                        + " đã là " + currentTotal.stripTrailingZeros().toPlainString()
                        + "%. Cần điều chỉnh tỷ lệ sở hữu hợp lệ hoặc thực hiện chuyển nhượng trước khi xác minh.");
            }
            OwnershipType ownershipType = requestedPct.compareTo(ONE_HUNDRED) < 0 ? OwnershipType.CO_OWNER : OwnershipType.SOLE;
            ApartmentOwner owner = ApartmentOwner.builder()
                    .apartment(apartment)
                    .resident(buyer)
                    .ownershipType(ownershipType)
                    .ownershipPercentage(requestedPct)
                    .startDate(contract.getStartDate())
                    .verificationStatus("APPROVED")
                    .active(true)
                    .sourceRequestId(contract.getResidencyRequest() != null ? contract.getResidencyRequest().getId() : null)
                    .approvedBy(verifier)
                    .approvedAt(now)
                    .note("Tạo từ hợp đồng mua bán " + contract.getContractCode())
                    .build();
            owner = apartmentOwnerRepository.save(owner);
            contract.setLinkedOwnerId(owner.getId());

            recordRelationshipLog(apartment, buyer, null, "OWNERSHIP", "OWNER_LINKED_BY_CONTRACT", verifier,
                    "Xác minh hợp đồng mua bán " + contract.getContractCode()
                            + " (" + requestedPct.stripTrailingZeros().toPlainString() + "%)");
        }

        if (contract.isAlsoResiding()
                && !apartmentResidentRepository.existsByApartmentIdAndResidentIdAndActiveTrue(apartment.getId(), buyer.getId())) {
            ApartmentResident resLink = ApartmentResident.builder()
                    .apartment(apartment)
                    .resident(buyer)
                    .relationshipType(RelationshipType.OWNER)
                    .startDate(contract.getStartDate())
                    .primaryResident(true)
                    .active(true)
                    .status(ResidencyStatus.ACTIVE)
                    .approvedBy(verifier)
                    .approvedAt(now)
                    .note("Cư trú theo hợp đồng mua bán " + contract.getContractCode())
                    .build();
            resLink = apartmentResidentRepository.save(resLink);
            contract.setLinkedResidencyId(resLink.getId());
            if (apartment.getStatus() == ApartmentStatus.EMPTY) {
                apartment.setStatus(ApartmentStatus.OCCUPIED);
                apartmentRepository.save(apartment);
            }
        }
    }

    private void linkTenancyOnVerify(ApartmentContract contract,
                                     Apartment apartment,
                                     Resident tenant,
                                     User verifier,
                                     LocalDateTime now) {
        // Strictly links RENT signers as TENANT (ApartmentResident) — never as ApartmentOwner.
        Optional<ApartmentResident> existing = apartmentResidentRepository
                .findByApartmentIdAndResidentIdAndActiveTrue(apartment.getId(), tenant.getId());
        if (existing.isPresent()) {
            ApartmentResident link = existing.get();
            if (link.getRelationshipType() != RelationshipType.TENANT) {
                throw new ConflictException("Cư dân này đang có quan hệ " + link.getRelationshipType()
                        + " tại căn hộ " + apartment.getApartmentCode());
            }
            contract.setLinkedResidencyId(link.getId());
        } else {
            ApartmentResident link = ApartmentResident.builder()
                    .apartment(apartment)
                    .resident(tenant)
                    .relationshipType(RelationshipType.TENANT)
                    .startDate(contract.getStartDate())
                    .endDate(contract.getEndDate())
                    .primaryResident(true)
                    .active(true)
                    .status(ResidencyStatus.ACTIVE)
                    .approvedBy(verifier)
                    .approvedAt(now)
                    .note("Tạo từ hợp đồng thuê " + contract.getContractCode())
                    .build();
            link = apartmentResidentRepository.save(link);
            contract.setLinkedResidencyId(link.getId());
            if (apartment.getStatus() == ApartmentStatus.EMPTY) {
                apartment.setStatus(ApartmentStatus.OCCUPIED);
                apartmentRepository.save(apartment);
            }
            recordRelationshipLog(apartment, tenant, null, "RESIDENCY", "TENANT_LINKED_BY_CONTRACT", verifier,
                    "Xác minh hợp đồng thuê " + contract.getContractCode() + " căn hộ " + apartment.getApartmentCode());
        }
    }

    private void endLinkedTenancy(ApartmentContract contract,
                                  ResidencyStatus targetStatus,
                                  String reasonNote,
                                  User actor) {
        if (contract.getLinkedResidencyId() == null) {
            return;
        }
        apartmentResidentRepository.findById(contract.getLinkedResidencyId()).ifPresent(ar -> {
            if (ar.isActive()) {
                ar.setActive(false);
                ar.setStatus(targetStatus);
                if (ar.getEndDate() == null || ar.getEndDate().isAfter(LocalDate.now())) {
                    ar.setEndDate(LocalDate.now());
                }
                ar.setNote(appendNote(ar.getNote(), reasonNote));
                apartmentResidentRepository.save(ar);

                Apartment apt = ar.getApartment();
                if (!apartmentResidentRepository.existsByApartmentIdAndActiveTrue(apt.getId())
                        && apt.getStatus() == ApartmentStatus.OCCUPIED) {
                    apt.setStatus(ApartmentStatus.EMPTY);
                    apartmentRepository.save(apt);
                }

                // Deactivate departed tenant vehicles if they no longer hold any active relation in this apartment
                Resident res = ar.getResident();
                if (!apartmentResidentRepository.existsByApartmentIdAndResidentIdAndActiveTrue(apt.getId(), res.getId())
                        && !apartmentOwnerRepository.existsByApartmentIdAndResidentIdAndActiveTrue(apt.getId(), res.getId())) {
                    for (Vehicle v : vehicleRepository.findByApartmentIdAndResidentIdAndStatus(
                            apt.getId(), res.getId(), VehicleStatus.ACTIVE)) {
                        v.setStatus(VehicleStatus.INACTIVE);
                        v.setNote(appendNote(v.getNote(), reasonNote));
                        vehicleRepository.save(v);
                    }
                }

                recordRelationshipLog(apt, res, null, "RESIDENCY",
                        targetStatus == ResidencyStatus.EXPIRED ? "TENANCY_EXPIRED" : "TENANCY_ENDED",
                        actor, reasonNote);
            }
        });
    }

    private Resident ensureSignerResidentForVerification(ApartmentContract contract) {
        if (contract.getSignerResident() != null) {
            return contract.getSignerResident();
        }
        Resident matched = resolveExistingResident(null, contract.getSignerPhone(), contract.getSignerEmail());
        if (matched != null) {
            return matched;
        }
        String phone = normalizePhone(contract.getSignerPhone());
        if (phone == null || phone.isBlank()) {
            phone = "099" + String.format("%07d", Math.abs(contract.getContractCode().hashCode()) % 10000000);
        }
        Resident created = Resident.builder()
                .fullName(contract.getSignerName())
                .phone(phone)
                .email(contract.getSignerEmail())
                .idCardNumber(contract.getSignerIdCard())
                .status("ACTIVE")
                .build();
        return residentRepository.save(created);
    }

    private Resident resolveExistingResident(Long residentId, String rawPhone, String rawEmail) {
        if (residentId != null) {
            return residentRepository.findByIdAndDeletedAtIsNull(residentId)
                    .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hồ sơ cư dân đã chọn"));
        }
        String phone = normalizePhone(rawPhone);
        if (phone != null) {
            Optional<Resident> byPhone = residentRepository.findFirstByPhoneAndDeletedAtIsNull(phone);
            if (byPhone.isPresent()) {
                return byPhone.get();
            }
        }
        String email = trimLower(rawEmail);
        if (email != null) {
            Optional<Resident> byEmail = residentRepository.findFirstByEmailIgnoreCaseAndDeletedAtIsNull(email);
            if (byEmail.isPresent()) {
                return byEmail.get();
            }
        }
        return null;
    }

    private ResidencyRequest resolveResidencyRequest(Long requestId) {
        if (requestId == null) {
            return null;
        }
        return residencyRequestRepository.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hồ sơ cư trú liên kết"));
    }

    private void enforceReadAccess(ApartmentContract contract) {
        if (SecurityUtils.hasAnyRole(RoleCode.ADMIN, RoleCode.MANAGER)) {
            return;
        }
        if (SecurityUtils.hasRole(RoleCode.RESIDENT)) {
            Long userId = SecurityUtils.getCurrentUserId();
            Resident resident = residentRepository.findByUserIdAndDeletedAtIsNull(userId)
                    .orElseThrow(() -> new ForbiddenException("Bạn không có quyền truy cập hợp đồng này"));
            boolean isSigner = contract.getSignerResident() != null
                    && contract.getSignerResident().getId().equals(resident.getId());
            boolean isActiveOwner = apartmentOwnerRepository.existsByApartmentIdAndResidentIdAndActiveTrue(
                    contract.getApartment().getId(), resident.getId());
            if (isSigner || isActiveOwner) {
                return;
            }
        }
        throw new ForbiddenException("Bạn không có quyền xem hoặc tải hợp đồng này");
    }

    private void validateDates(ContractType type, LocalDate startDate, LocalDate endDate) {
        if (endDate != null && endDate.isBefore(startDate)) {
            throw new BusinessException("Ngày kết thúc hợp đồng không được trước ngày bắt đầu");
        }
        if (type == ContractType.RENT && endDate == null) {
            throw new BusinessException("Hợp đồng thuê bắt buộc phải có ngày kết thúc");
        }
    }

    private List<Integer> getAlertThresholds() {
        String raw = settingService.getValue("CONTRACT_ALERT_DAYS", "30,15,7");
        List<Integer> list = new ArrayList<>();
        for (String part : raw.split(",")) {
            try {
                int v = Integer.parseInt(part.trim());
                if (v > 0) list.add(v);
            } catch (NumberFormatException ignored) {
            }
        }
        if (list.isEmpty()) {
            return List.of(30, 15, 7);
        }
        list.sort(Integer::compareTo);
        return list;
    }

    private void notifyManagersAndSigner(ApartmentContract contract, String title, String message) {
        for (User manager : userRepository.findActiveByRole(RoleCode.MANAGER)) {
            notificationService.notifyUser(manager, title, message,
                    NotificationType.CONTRACT, "APARTMENT_CONTRACT", contract.getId());
        }
        if (contract.getSignerResident() != null && contract.getSignerResident().getUser() != null) {
            notificationService.notifyUser(contract.getSignerResident().getUser(), title, message,
                    NotificationType.CONTRACT, "APARTMENT_CONTRACT", contract.getId());
        }
    }

    private void recordHistory(ApartmentContract contract,
                               String action,
                               String fromStatus,
                               String toStatus,
                               String reason,
                               String detail,
                               User actor) {
        historyRepository.save(ContractHistory.builder()
                .contract(contract)
                .action(action)
                .fromStatus(fromStatus)
                .toStatus(toStatus)
                .reason(reason)
                .detail(detail)
                .actor(actor)
                .build());
    }

    private void recordRelationshipLog(Apartment apt,
                                       Resident res,
                                       Long requestId,
                                       String targetType,
                                       String action,
                                       User actor,
                                       String detail) {
        if (apt == null || res == null) return;
        relationshipLogRepository.save(ResidencyRelationshipLog.builder()
                .apartment(apt)
                .resident(res)
                .requestId(requestId)
                .relationCategory(targetType)
                .action(action)
                .actorUser(actor)
                .details(detail != null && detail.length() > 500 ? detail.substring(0, 500) : detail)
                .build());
    }

    private void publishSyncEvent(Long contractId, String action) {
        try {
            eventPublisher.publishEvent(new SyncChangeEvent("CONTRACTS", contractId, action));
        } catch (Exception ex) {
            log.debug("Failed to publish Google Sheets sync event for contract {}: {}", contractId, ex.getMessage());
        }
    }

    private User findCurrentUserOrThrow() {
        return userRepository.findById(SecurityUtils.getCurrentUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng hiện tại"));
    }

    private String normalizePhone(String raw) {
        if (raw == null || raw.isBlank()) return null;
        return raw.replaceAll("[\\s.\\-]", "").trim();
    }

    private String trimLower(String raw) {
        if (raw == null || raw.isBlank()) return null;
        return raw.trim().toLowerCase(Locale.ROOT);
    }

    private String trimOrNull(String raw) {
        if (raw == null || raw.isBlank()) return null;
        return raw.trim();
    }

    private String appendNote(String existing, String extra) {
        if (extra == null || extra.isBlank()) return existing;
        String joined = (existing == null || existing.isBlank()) ? extra : existing + " | " + extra;
        return joined.length() > 950 ? joined.substring(0, 950) : joined;
    }

    private ContractDtos.ContractResponse toDto(ApartmentContract c, boolean includeHistory, List<Integer> thresholds) {
        Long daysRemaining = null;
        String warningLevel = null;
        LocalDate today = LocalDate.now();
        if (c.getStatus() == ContractStatus.EXPIRED) {
            warningLevel = "EXPIRED";
        } else if (c.getStatus() == ContractStatus.REJECTED) {
            warningLevel = "REJECTED";
        } else if (c.getStatus() == ContractStatus.PENDING || c.getStatus() == ContractStatus.DRAFT
                || c.getStatus() == ContractStatus.NEED_MORE_INFO) {
            warningLevel = "PENDING_VERIFY";
        } else if (c.getStatus() == ContractStatus.ACTIVE && c.getEndDate() != null) {
            daysRemaining = ChronoUnit.DAYS.between(today, c.getEndDate());
            if (daysRemaining < 0) {
                warningLevel = "EXPIRED";
            } else {
                long d = daysRemaining;
                Integer matched = thresholds.stream().sorted().filter(t -> d <= t).findFirst().orElse(null);
                if (matched != null) {
                    warningLevel = "EXPIRING_" + matched;
                }
            }
        }

        List<ContractDtos.ContractHistoryDto> histories = includeHistory
                ? historyRepository.findByContractIdWithActorOrderByCreatedAtDesc(c.getId()).stream()
                        .map(h -> ContractDtos.ContractHistoryDto.builder()
                                .id(h.getId())
                                .action(h.getAction())
                                .fromStatus(h.getFromStatus())
                                .toStatus(h.getToStatus())
                                .reason(h.getReason())
                                .detail(h.getDetail())
                                .actorName(h.getActor() != null ? h.getActor().getFullName() : "Hệ thống")
                                .createdAt(h.getCreatedAt())
                                .build())
                        .toList()
                : null;

        return ContractDtos.ContractResponse.builder()
                .id(c.getId())
                .contractCode(c.getContractCode())
                .contractType(c.getContractType())
                .apartmentId(c.getApartment().getId())
                .apartmentCode(c.getApartment().getApartmentCode())
                .buildingName(c.getApartment().getBuilding() != null ? c.getApartment().getBuilding().getName() : null)
                .signerResidentId(c.getSignerResident() != null ? c.getSignerResident().getId() : null)
                .signerName(c.getSignerName())
                .signerPhone(c.getSignerPhone())
                .signerEmail(c.getSignerEmail())
                .signerRole(c.getSignerRole())
                .signedDate(c.getSignedDate())
                .startDate(c.getStartDate())
                .endDate(c.getEndDate())
                .contractValue(c.getContractValue())
                .status(c.getStatus())
                .alsoResiding(c.isAlsoResiding())
                .ownershipPercentage(c.getOwnershipPercentage())
                .hasDocument(c.getDocumentStoredPath() != null && !c.getDocumentStoredPath().isBlank())
                .documentFileName(c.getDocumentFileName())
                .documentContentType(c.getDocumentContentType())
                .documentFileSize(c.getDocumentFileSize())
                .residencyRequestId(c.getResidencyRequest() != null ? c.getResidencyRequest().getId() : null)
                .linkedOwnerId(c.getLinkedOwnerId())
                .linkedResidencyId(c.getLinkedResidencyId())
                .rejectionReason(c.getRejectionReason())
                .terminationReason(c.getTerminationReason())
                .note(c.getNote())
                .daysRemaining(daysRemaining)
                .warningLevel(warningLevel)
                .createdByName(c.getCreatedBy() != null ? c.getCreatedBy().getFullName() : null)
                .verifiedByName(c.getVerifiedBy() != null ? c.getVerifiedBy().getFullName() : null)
                .verifiedAt(c.getVerifiedAt())
                .terminatedByName(c.getTerminatedBy() != null ? c.getTerminatedBy().getFullName() : null)
                .terminatedAt(c.getTerminatedAt())
                .version(c.getVersion())
                .syncSource(c.getSyncSource())
                .createdAt(c.getCreatedAt())
                .updatedAt(c.getUpdatedAt())
                .histories(histories)
                .build();
    }

    public record DocumentDownload(Resource resource, String fileName, String contentType) {}
}
