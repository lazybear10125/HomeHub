package com.buildingcare.service;

import com.buildingcare.common.PageResponse;
import com.buildingcare.dto.building.BuildingDtos;
import com.buildingcare.dto.residency.ResidencyDtos;
import com.buildingcare.entity.*;
import com.buildingcare.entity.enums.*;
import com.buildingcare.event.ChatMembershipSyncEvent;
import com.buildingcare.exception.BusinessException;
import com.buildingcare.exception.ConflictException;
import com.buildingcare.exception.ForbiddenException;
import com.buildingcare.exception.ResourceNotFoundException;
import com.buildingcare.repository.*;
import com.buildingcare.security.JwtService;
import com.buildingcare.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.core.io.Resource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ResidencyVerificationService {

    private static final Pattern VN_PHONE_PATTERN = Pattern.compile("^(0|\\+84)[0-9]{8,10}$");
    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100.00");

    private final ResidencyRequestRepository requestRepository;
    private final ResidencyDocumentRepository documentRepository;
    private final ApartmentOwnerRepository apartmentOwnerRepository;
    private final ApartmentResidentRepository apartmentResidentRepository;
    private final ResidentInvitationRepository invitationRepository;
    private final ResidencyRelationshipLogRepository logRepository;
    private final ResidentRepository residentRepository;
    private final ApartmentRepository apartmentRepository;
    private final BuildingRepository buildingRepository;
    private final RoleRepository roleRepository;
    private final UserRepository userRepository;
    private final VehicleRepository vehicleRepository;
    private final FileStorageService fileStorageService;
    private final NotificationService notificationService;
    private final ActivityLogService activityLogService;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuthService authService;
    private final EmailService emailService;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional(readOnly = true)
    public List<ResidencyDtos.ApartmentDirectoryItemDto> getApartmentDirectory() {
        return apartmentRepository.findAll().stream()
                .filter(a -> a.getDeletedAt() == null)
                .filter(a -> isResidentialApartment(a))
                .sorted(Comparator.comparing(Apartment::getApartmentCode))
                .map(a -> {
                    Building b = a.getBuilding() != null ? a.getBuilding() : a.getFloor().getBuilding();
                    return ResidencyDtos.ApartmentDirectoryItemDto.builder()
                            .id(a.getId())
                            .apartmentCode(a.getApartmentCode())
                            .buildingId(b != null ? b.getId() : null)
                            .buildingCode(b != null ? b.getCode() : null)
                            .buildingName(b != null ? b.getName() : null)
                            .floorNumber(a.getFloorNumber())
                            .floorName(a.getFloor().getName())
                            .apartmentNumber(a.getApartmentNumber())
                            .status(a.getStatus())
                            .build();
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public ResidencyDtos.ApartmentLookupDto lookupApartmentByCode(String rawCode, Integer floorNumber) {
        if (rawCode == null || rawCode.isBlank()) {
            throw new BusinessException("Vui lòng nhập mã căn hộ");
        }
        String code = rawCode.trim().toUpperCase();
        Apartment apartment = apartmentRepository.findByApartmentCodeAndDeletedAtIsNull(code)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Không tìm thấy căn hộ với mã \"" + code + "\". Vui lòng kiểm tra lại mã do Ban quản lý cung cấp"));
        if (floorNumber != null && !apartment.getFloorNumber().equals(floorNumber)) {
            throw new BusinessException("Mã căn hộ " + apartment.getApartmentCode()
                    + " không thuộc tầng " + floorNumber + ". Vui lòng kiểm tra lại");
        }
        requireResidentialApartment(apartment);
        return toLookupDto(apartment);
    }

    @Transactional(readOnly = true)
    public ResidencyDtos.ApartmentLookupDto lookupApartmentByLocation(Long buildingId,
                                                                      Integer floorNumber,
                                                                      String apartmentNumber) {
        if (buildingId == null || floorNumber == null || apartmentNumber == null || apartmentNumber.isBlank()) {
            throw new BusinessException("Vui lòng chọn đầy đủ Tòa nhà, Số tầng và Số căn hộ");
        }
        if (!buildingRepository.existsById(buildingId)) {
            throw new ResourceNotFoundException("Không tìm thấy tòa nhà đã chọn");
        }
        String normalizedNumber = BuildingService.normalizeApartmentNumber(apartmentNumber);
        Apartment apartment = apartmentRepository
                .findByBuildingIdAndFloorNumberAndApartmentNumberAndDeletedAtIsNull(
                        buildingId, floorNumber, normalizedNumber)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Không tìm thấy căn hộ số " + normalizedNumber + " tại tầng " + floorNumber + " của tòa nhà đã chọn"));
        requireResidentialApartment(apartment);
        return toLookupDto(apartment);
    }

    private boolean isResidentialApartment(Apartment apartment) {
        if (apartment == null || apartment.getFloorNumber() == null) {
            return false;
        }
        FloorZoneType zone = apartment.getFloor() != null && apartment.getFloor().getZoneType() != null
                ? apartment.getFloor().getZoneType()
                : FloorZoneType.defaultZoneForFloor(apartment.getFloorNumber());
        return zone.allowsResidentialApartments()
                && apartment.getFloorNumber() >= FloorZoneType.MIN_RESIDENTIAL_FLOOR;
    }

    private void requireResidentialApartment(Apartment apartment) {
        if (!isResidentialApartment(apartment)) {
            throw new BusinessException("Tầng " + apartment.getFloorNumber()
                    + " thuộc khu thương mại và giải trí (tầng 1–4), không áp dụng cho đăng ký căn hộ cư dân");
        }
    }

    private ResidencyDtos.ApartmentLookupDto toLookupDto(Apartment apartment) {
        Building b = apartment.getBuilding() != null ? apartment.getBuilding() : apartment.getFloor().getBuilding();
        return ResidencyDtos.ApartmentLookupDto.builder()
                .id(apartment.getId())
                .apartmentCode(apartment.getApartmentCode())
                .buildingId(b != null ? b.getId() : null)
                .buildingCode(b != null ? b.getCode() : null)
                .buildingName(b != null ? b.getName() : null)
                .floorNumber(apartment.getFloorNumber())
                .floorName(apartment.getFloor().getName())
                .apartmentNumber(apartment.getApartmentNumber())
                .area(apartment.getArea())
                .roomCount(apartment.getRoomCount())
                .status(apartment.getStatus())
                .build();
    }

    @Transactional(readOnly = true)
    public List<ResidencyDtos.MyApartmentOverviewDto> getMyApartmentOverviews() {
        Resident resident = findCurrentResidentOrNull();
        if (resident == null) {
            return List.of();
        }

        List<ApartmentOwner> myOwnerships = apartmentOwnerRepository.findHistoryByResidentId(resident.getId());
        List<ApartmentResident> myResidencies = apartmentResidentRepository.findHistoryByResidentId(resident.getId());

        Map<Long, Apartment> accessibleApartments = new LinkedHashMap<>();
        for (ApartmentOwner ao : myOwnerships) {
            if (ao.isActive()) {
                accessibleApartments.putIfAbsent(ao.getApartment().getId(), ao.getApartment());
            }
        }
        for (ApartmentResident ar : myResidencies) {
            if (ar.isActive()) {
                accessibleApartments.putIfAbsent(ar.getApartment().getId(), ar.getApartment());
            }
        }

        List<ResidencyDtos.MyApartmentOverviewDto> result = new ArrayList<>();
        for (Apartment apt : accessibleApartments.values()) {
            List<ApartmentOwner> aptOwners = apartmentOwnerRepository.findHistoryByApartmentId(apt.getId()).stream()
                    .filter(ApartmentOwner::isActive)
                    .toList();
            List<ApartmentResident> aptResidents = apartmentResidentRepository.findHistoryByApartmentId(apt.getId()).stream()
                    .filter(ApartmentResident::isActive)
                    .toList();

            List<ApartmentOwner> myAptOwners = myOwnerships.stream()
                    .filter(ao -> ao.getApartment().getId().equals(apt.getId()))
                    .toList();
            List<ApartmentResident> myAptResidencies = myResidencies.stream()
                    .filter(ar -> ar.getApartment().getId().equals(apt.getId()))
                    .toList();

            boolean isActiveOwner = myAptOwners.stream().anyMatch(ApartmentOwner::isActive);
            boolean isActiveResident = myAptResidencies.stream().anyMatch(ApartmentResident::isActive);
            boolean isPrimaryResident = myAptResidencies.stream()
                    .anyMatch(ar -> ar.isActive() && ar.isPrimaryResident());

            Building b = apt.getBuilding() != null ? apt.getBuilding() : apt.getFloor().getBuilding();
            result.add(ResidencyDtos.MyApartmentOverviewDto.builder()
                    .apartmentId(apt.getId())
                    .apartmentCode(apt.getApartmentCode())
                    .buildingName(b != null ? b.getName() : null)
                    .floorId(apt.getFloor().getId())
                    .floorNumber(apt.getFloorNumber())
                    .floorName(apt.getFloor().getName())
                    .apartmentNumber(apt.getApartmentNumber())
                    .area(apt.getArea())
                    .roomCount(apt.getRoomCount())
                    .apartmentStatus(apt.getStatus())
                    .isOwner(isActiveOwner)
                    .isResident(isActiveResident)
                    .canInviteMembers(isActiveOwner || isPrimaryResident)
                    .myOwnerships(myAptOwners.stream().map(this::toOwnerDto).toList())
                    .myResidencies(myAptResidencies.stream().map(this::toResidencyDto).toList())
                    .apartmentOwners(aptOwners.stream().map(this::toOwnerDto).toList())
                    .activeResidents(aptResidents.stream().map(this::toResidencyDto).toList())
                    .build());
        }
        return result;
    }

    @Transactional
    public ResidencyDtos.ResidencyRequestResponse submitRequest(ResidencyDtos.CreateResidencyRequest req) {
        Long userId = SecurityUtils.getCurrentUserId();
        User currentUser = findUserOrThrow(userId);
        Resident resident = getOrCreateResidentForCurrentUser(currentUser);

        Apartment apartment = resolveTargetApartment(req.getApartmentId(), req.getApartmentCode(), req.getFloorNumber());

        BigDecimal ownershipPct = validateAndNormalizeRequestFields(
                req.getRequestType(),
                req.getOwnershipType(),
                req.getOwnershipPercentage(),
                req.getLandlordPhone(),
                req.getStartDate(),
                req.getEndDate(),
                req.getIdCardNumber(),
                resident,
                apartment);

        ensureNoOpenRequest(resident.getId(), apartment.getId(), req.getRequestType());
        checkNoConflictingActiveRelation(resident.getId(), apartment.getId(), req.getRequestType());

        RelationshipType relationshipType = mapRelationshipType(req.getRequestType());
        ResidencyRequest entity = ResidencyRequest.builder()
                .resident(resident)
                .apartment(apartment)
                .requestType(req.getRequestType())
                .relationshipType(relationshipType)
                .status(ResidencyRequestStatus.PENDING)
                .channel(RegistrationChannel.ONLINE)
                .createdBy(currentUser)
                .activeDedupeKey(ResidencyRequest.buildDedupeKey(resident.getId(), apartment.getId(), req.getRequestType()))
                .alsoResiding(req.getRequestType() == ResidencyRequestType.OWNERSHIP && req.isAlsoResiding())
                .ownershipType(req.getRequestType() == ResidencyRequestType.OWNERSHIP
                        ? (req.getOwnershipType() != null ? req.getOwnershipType() : OwnershipType.SOLE)
                        : null)
                .ownershipPercentage(ownershipPct)
                .ownershipCertificateNo(trimOrNull(req.getOwnershipCertificateNo()))
                .landlordName(trimOrNull(req.getLandlordName()))
                .landlordPhone(normalizePhoneOrNull(req.getLandlordPhone()))
                .sponsorName(trimOrNull(req.getSponsorName()))
                .startDate(req.getStartDate())
                .endDate(req.getEndDate())
                .idCardNumber(trimOrNull(req.getIdCardNumber()))
                .note(trimOrNull(req.getNote()))
                .submittedAt(LocalDateTime.now())
                .build();

        try {
            entity = requestRepository.saveAndFlush(entity);
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException("Yêu cầu liên kết căn hộ này đang được xử lý, không thể gửi trùng lặp");
        }

        recordLog(apartment, resident, entity.getId(), "REQUEST", "REQUEST_SUBMITTED", currentUser,
                null, ResidencyRequestStatus.PENDING.name(), null,
                "Gửi yêu cầu trực tuyến " + req.getRequestType().name() + " cho căn hộ " + apartment.getApartmentCode());

        notifyManagers("Yêu cầu xác minh căn hộ mới",
                resident.getFullName() + " đã gửi hồ sơ " + req.getRequestType().name()
                        + " cho căn hộ " + apartment.getApartmentCode(),
                entity.getId());

        return toRequestResponse(entity, false);
    }

    @Transactional
    public ResidencyDtos.ResidencyRequestResponse createOfflineRequest(ResidencyDtos.OfflineResidencyRequest req) {
        User staff = findUserOrThrow(SecurityUtils.getCurrentUserId());
        Apartment apartment = resolveOfflineApartment(req);

        String normalizedPhone = normalizePhone(req.getPhone());
        if (!VN_PHONE_PATTERN.matcher(normalizedPhone).matches()) {
            throw new BusinessException("Số điện thoại cư dân không hợp lệ (VD: 0901234567)");
        }
        String normalizedEmail = trimLowerOrNull(req.getEmail());
        String fullName = req.getFullName().trim();
        String idCard = trimOrNull(req.getIdCardNumber());

        Resident resident = resolveOrCreateOfflineResident(fullName, normalizedEmail, normalizedPhone, idCard);

        BigDecimal ownershipPct = validateAndNormalizeRequestFields(
                req.getRequestType(),
                req.getOwnershipType(),
                req.getOwnershipPercentage(),
                req.getLandlordPhone(),
                req.getStartDate(),
                req.getEndDate(),
                idCard,
                resident,
                apartment);

        ensureNoOpenRequest(resident.getId(), apartment.getId(), req.getRequestType());
        checkNoConflictingActiveRelation(resident.getId(), apartment.getId(), req.getRequestType());

        RelationshipType relationshipType = mapRelationshipType(req.getRequestType());
        ResidencyRequest entity = ResidencyRequest.builder()
                .resident(resident)
                .apartment(apartment)
                .requestType(req.getRequestType())
                .relationshipType(relationshipType)
                .status(ResidencyRequestStatus.PENDING)
                .channel(RegistrationChannel.OFFLINE)
                .createdBy(staff)
                .activeDedupeKey(ResidencyRequest.buildDedupeKey(resident.getId(), apartment.getId(), req.getRequestType()))
                .alsoResiding(req.getRequestType() == ResidencyRequestType.OWNERSHIP && req.isAlsoResiding())
                .ownershipType(req.getRequestType() == ResidencyRequestType.OWNERSHIP
                        ? (req.getOwnershipType() != null ? req.getOwnershipType() : OwnershipType.SOLE)
                        : null)
                .ownershipPercentage(ownershipPct)
                .ownershipCertificateNo(trimOrNull(req.getOwnershipCertificateNo()))
                .landlordName(trimOrNull(req.getLandlordName()))
                .landlordPhone(normalizePhoneOrNull(req.getLandlordPhone()))
                .sponsorName(trimOrNull(req.getSponsorName()))
                .startDate(req.getStartDate())
                .endDate(req.getEndDate())
                .idCardNumber(idCard)
                .note(trimOrNull(req.getNote()))
                .submittedAt(LocalDateTime.now())
                .build();

        try {
            entity = requestRepository.saveAndFlush(entity);
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException("Đã có hồ sơ đang chờ xử lý cho cư dân và căn hộ này");
        }

        recordLog(apartment, resident, entity.getId(), "REQUEST", "OFFLINE_INTAKE_SUBMITTED", staff,
                null, ResidencyRequestStatus.PENDING.name(), "Tiếp nhận trực tiếp tại văn phòng BQL",
                staff.getFullName() + " tiếp nhận hồ sơ trực tiếp cho " + resident.getFullName()
                        + " tại căn hộ " + apartment.getApartmentCode());

        activityLogService.log(staff.getId(), staff.getUsername(), "OFFLINE_RESIDENCY_INTAKE",
                "RESIDENCY_REQUEST", entity.getId(),
                "Tiếp nhận trực tiếp hồ sơ căn hộ " + apartment.getApartmentCode() + " cho " + resident.getFullName());

        return toRequestResponse(entity, true);
    }

    @Transactional
    public ResidencyDtos.ResidencyDocumentDto uploadDocument(Long requestId, DocumentType documentType, MultipartFile file) {
        if (documentType == null) {
            throw new BusinessException("Vui lòng chọn loại tài liệu xác minh");
        }
        ResidencyRequest req = findRequestOrThrow(requestId);
        enforceRequestReadOrUploadAccess(req);

        if (req.getStatus() != ResidencyRequestStatus.PENDING
                && req.getStatus() != ResidencyRequestStatus.REJECTED
                && req.getStatus() != ResidencyRequestStatus.NEED_MORE_INFO) {
            throw new BusinessException("Chỉ có thể tải lên tài liệu cho hồ sơ đang chờ duyệt hoặc cần bổ sung");
        }

        User uploader = findUserOrThrow(SecurityUtils.getCurrentUserId());
        FileStorageService.StoredProtectedFile stored = fileStorageService.storeProtectedResidencyDocument(file);

        ResidencyDocument doc = ResidencyDocument.builder()
                .request(req)
                .documentType(documentType)
                .fileName(stored.fileName())
                .storedPath(stored.storedPath())
                .contentType(stored.contentType())
                .fileSize(stored.size())
                .uploadedBy(uploader)
                .verificationStatus(DocumentVerificationStatus.PENDING)
                .build();
        doc = documentRepository.save(doc);

        recordLog(req.getApartment(), req.getResident(), req.getId(), "REQUEST", "DOCUMENT_UPLOADED", uploader,
                "Tải lên tài liệu " + documentType.name() + ": " + stored.fileName());

        return toDocumentDto(doc);
    }

    @Transactional(readOnly = true)
    public DocumentDownload downloadDocument(Long documentId) {
        ResidencyDocument doc = documentRepository.findByIdWithRequest(documentId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài liệu"));
        enforceRequestReadOrUploadAccess(doc.getRequest());
        Resource resource = fileStorageService.loadProtectedResidencyDocument(doc.getStoredPath());
        return new DocumentDownload(resource, doc.getFileName(), doc.getContentType());
    }

    @Transactional
    public ResidencyDtos.ResidencyRequestResponse resubmitRequest(Long requestId, ResidencyDtos.ResubmitResidencyRequest dto) {
        ResidencyRequest req = findRequestOrThrow(requestId);
        enforceOwnerOnly(req);

        if (req.getStatus() != ResidencyRequestStatus.REJECTED
                && req.getStatus() != ResidencyRequestStatus.NEED_MORE_INFO) {
            throw new BusinessException("Chỉ có thể gửi lại hồ sơ đã bị từ chối hoặc đang yêu cầu bổ sung thông tin");
        }

        String fromStatus = req.getStatus().name();
        if (requestRepository.existsByResidentIdAndApartmentIdAndRequestTypeAndStatus(
                req.getResident().getId(), req.getApartment().getId(), req.getRequestType(), ResidencyRequestStatus.PENDING)) {
            throw new ConflictException("Đã có một yêu cầu khác đang chờ duyệt cho căn hộ này");
        }

        BigDecimal ownershipPct = validateAndNormalizeRequestFields(
                req.getRequestType(),
                dto.getOwnershipType() != null ? dto.getOwnershipType() : req.getOwnershipType(),
                dto.getOwnershipPercentage() != null ? dto.getOwnershipPercentage() : req.getOwnershipPercentage(),
                dto.getLandlordPhone(),
                dto.getStartDate(),
                dto.getEndDate(),
                dto.getIdCardNumber(),
                req.getResident(),
                req.getApartment());

        req.setAlsoResiding(req.getRequestType() == ResidencyRequestType.OWNERSHIP && dto.isAlsoResiding());
        if (req.getRequestType() == ResidencyRequestType.OWNERSHIP && dto.getOwnershipType() != null) {
            req.setOwnershipType(dto.getOwnershipType());
        }
        req.setOwnershipPercentage(ownershipPct);
        req.setOwnershipCertificateNo(trimOrNull(dto.getOwnershipCertificateNo()));
        req.setLandlordName(trimOrNull(dto.getLandlordName()));
        req.setLandlordPhone(normalizePhoneOrNull(dto.getLandlordPhone()));
        req.setSponsorName(trimOrNull(dto.getSponsorName()));
        req.setStartDate(dto.getStartDate());
        req.setEndDate(dto.getEndDate());
        req.setIdCardNumber(trimOrNull(dto.getIdCardNumber()));
        req.setNote(trimOrNull(dto.getNote()));
        req.setStatus(ResidencyRequestStatus.PENDING);
        req.setActiveDedupeKey(ResidencyRequest.buildDedupeKey(
                req.getResident().getId(), req.getApartment().getId(), req.getRequestType()));
        req.setRejectionReason(null);
        req.setReviewedBy(null);
        req.setReviewedAt(null);
        req.setSubmittedAt(LocalDateTime.now());
        req.setResubmittedCount(req.getResubmittedCount() + 1);

        try {
            req = requestRepository.saveAndFlush(req);
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException("Đã tồn tại yêu cầu chờ duyệt trùng lặp");
        }

        User actor = findUserOrThrow(SecurityUtils.getCurrentUserId());
        recordLog(req.getApartment(), req.getResident(), req.getId(), "REQUEST", "REQUEST_RESUBMITTED", actor,
                fromStatus, ResidencyRequestStatus.PENDING.name(), null,
                "Bổ sung và gửi lại hồ sơ lần " + req.getResubmittedCount());

        notifyManagers("Hồ sơ xác minh được gửi lại",
                req.getResident().getFullName() + " đã bổ sung hồ sơ căn hộ " + req.getApartment().getApartmentCode(),
                req.getId());

        return toRequestResponse(req, true);
    }

    @Transactional
    public ResidencyDtos.ResidencyRequestResponse cancelRequest(Long requestId) {
        ResidencyRequest req = findRequestOrThrow(requestId);
        enforceOwnerOnly(req);

        if (req.getStatus() != ResidencyRequestStatus.PENDING
                && req.getStatus() != ResidencyRequestStatus.NEED_MORE_INFO) {
            throw new BusinessException("Chỉ có thể hủy yêu cầu đang ở trạng thái chờ xử lý hoặc cần bổ sung");
        }

        String fromStatus = req.getStatus().name();
        req.setStatus(ResidencyRequestStatus.CANCELLED);
        req.setActiveDedupeKey(null);
        req = requestRepository.save(req);

        User actor = findUserOrThrow(SecurityUtils.getCurrentUserId());
        recordLog(req.getApartment(), req.getResident(), req.getId(), "REQUEST", "REQUEST_CANCELLED", actor,
                fromStatus, ResidencyRequestStatus.CANCELLED.name(), null,
                "Cư dân tự hủy yêu cầu liên kết căn hộ");

        return toRequestResponse(req, true);
    }

    @Transactional(readOnly = true)
    public List<ResidencyDtos.ResidencyRequestResponse> getMyRequests() {
        Resident resident = findCurrentResidentOrNull();
        if (resident == null) {
            return List.of();
        }
        List<ResidencyRequest> list = requestRepository.findByResidentIdWithDetails(resident.getId());
        if (list.isEmpty()) {
            return List.of();
        }
        List<Long> ids = list.stream().map(ResidencyRequest::getId).toList();
        Map<Long, List<ResidencyDocumentDtoHolder>> docsByReq = documentRepository.findByRequestIdInOrderByUploadedAtAsc(ids)
                .stream()
                .collect(Collectors.groupingBy(d -> d.getRequest().getId(),
                        Collectors.mapping(d -> new ResidencyDocumentDtoHolder(toDocumentDto(d)), Collectors.toList())));

        return list.stream().map(req -> {
            ResidencyDtos.ResidencyRequestResponse dto = toRequestResponse(req, false);
            dto.setDocuments(docsByReq.getOrDefault(req.getId(), List.of()).stream()
                    .map(ResidencyDocumentDtoHolder::dto).toList());
            return dto;
        }).toList();
    }

    @Transactional(readOnly = true)
    public ResidencyDtos.ResidencyRequestResponse getRequestDetail(Long requestId) {
        ResidencyRequest req = findRequestOrThrow(requestId);
        enforceRequestReadOrUploadAccess(req);
        return toRequestResponse(req, true);
    }

    @Transactional(readOnly = true)
    public PageResponse<ResidencyDtos.ResidencyRequestResponse> searchRequestsForManager(
            String keyword, ResidencyRequestType requestType, ResidencyRequestStatus status, Pageable pageable) {
        String kw = (keyword == null || keyword.isBlank()) ? null : keyword.trim();
        Page<ResidencyRequest> page = requestRepository.searchRequests(kw, requestType, status, pageable);
        List<Long> ids = page.getContent().stream().map(ResidencyRequest::getId).toList();
        Map<Long, List<ResidencyDtos.ResidencyDocumentDto>> docsMap = ids.isEmpty()
                ? Map.of()
                : documentRepository.findByRequestIdInOrderByUploadedAtAsc(ids).stream()
                        .collect(Collectors.groupingBy(d -> d.getRequest().getId(),
                                Collectors.mapping(this::toDocumentDto, Collectors.toList())));

        return PageResponse.from(page, req -> {
            ResidencyDtos.ResidencyRequestResponse dto = toRequestResponse(req, false);
            dto.setDocuments(docsMap.getOrDefault(req.getId(), List.of()));
            return dto;
        });
    }

    @Transactional
    public ResidencyDtos.ResidencyRequestResponse approveRequest(Long requestId) {
        ResidencyRequest req = requestRepository.findByIdForUpdate(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hồ sơ cư trú"));
        if (req.getStatus() != ResidencyRequestStatus.PENDING) {
            throw new ConflictException("Yêu cầu này đã được xử lý trước đó");
        }

        User manager = findUserOrThrow(SecurityUtils.getCurrentUserId());
        LocalDateTime now = LocalDateTime.now();
        Resident resident = req.getResident();
        Apartment apartment = req.getApartment();

        if (req.getIdCardNumber() != null && !req.getIdCardNumber().isBlank()) {
            String idCard = req.getIdCardNumber().trim();
            if (!idCard.equalsIgnoreCase(resident.getIdCardNumber())) {
                if (residentRepository.existsByIdCardNumberAndDeletedAtIsNull(idCard)) {
                    throw new ConflictException("Số CCCD/CMND trong hồ sơ đã thuộc về cư dân khác");
                }
                resident.setIdCardNumber(idCard);
                residentRepository.save(resident);
            }
        }

        checkNoConflictingActiveRelation(resident.getId(), apartment.getId(), req.getRequestType());

        BigDecimal ownershipPct = null;
        if (req.getRequestType() == ResidencyRequestType.OWNERSHIP) {
            OwnershipType oType = req.getOwnershipType() != null ? req.getOwnershipType() : OwnershipType.SOLE;
            ownershipPct = req.getOwnershipPercentage() != null
                    ? req.getOwnershipPercentage()
                    : (oType == OwnershipType.SOLE ? ONE_HUNDRED : BigDecimal.ZERO);
            validateOwnershipPercentageCapacity(apartment, ownershipPct);
        }

        String fromStatus = req.getStatus().name();
        req.setStatus(ResidencyRequestStatus.APPROVED);
        req.setActiveDedupeKey(null);
        req.setReviewedBy(manager);
        req.setReviewedAt(now);
        req.setRejectionReason(null);
        req = requestRepository.save(req);

        List<ResidencyDocument> docs = documentRepository.findByRequestIdOrderByUploadedAtAsc(req.getId());
        for (ResidencyDocument doc : docs) {
            if (doc.getVerificationStatus() == DocumentVerificationStatus.PENDING) {
                doc.setVerificationStatus(DocumentVerificationStatus.APPROVED);
                doc.setVerifiedBy(manager);
                doc.setVerifiedAt(now);
            }
        }
        documentRepository.saveAll(docs);

        if (req.getRequestType() == ResidencyRequestType.OWNERSHIP) {
            ApartmentOwner owner = ApartmentOwner.builder()
                    .apartment(apartment)
                    .resident(resident)
                    .ownershipType(req.getOwnershipType() != null ? req.getOwnershipType() : OwnershipType.SOLE)
                    .ownershipPercentage(ownershipPct)
                    .ownershipCertificateNo(req.getOwnershipCertificateNo())
                    .startDate(req.getStartDate())
                    .verificationStatus("APPROVED")
                    .active(true)
                    .sourceRequestId(req.getId())
                    .approvedBy(manager)
                    .approvedAt(now)
                    .note(req.getNote())
                    .build();
            apartmentOwnerRepository.save(owner);
            recordLog(apartment, resident, req.getId(), "OWNERSHIP", "OWNERSHIP_CREATED", manager,
                    fromStatus, ResidencyRequestStatus.APPROVED.name(), null,
                    "Xác minh quyền sở hữu căn hộ " + apartment.getApartmentCode()
                            + " (" + ownershipPct.stripTrailingZeros().toPlainString() + "%)");

            if (req.isAlsoResiding()) {
                createResidencyRecord(apartment, resident, RelationshipType.OWNER, req.getStartDate(), null,
                        true, null, null, req.getId(), manager, now, req.getNote());
            }
        } else if (req.getRequestType() == ResidencyRequestType.TENANCY) {
            createResidencyRecord(apartment, resident, RelationshipType.TENANT, req.getStartDate(), req.getEndDate(),
                    true, req.getLandlordName(), req.getLandlordPhone(), req.getId(), manager, now, req.getNote());
        } else {
            createResidencyRecord(apartment, resident, RelationshipType.MEMBER, req.getStartDate(), null,
                    false, null, null, req.getId(), manager, now,
                    req.getSponsorName() != null
                            ? appendNote("Bảo lãnh: " + req.getSponsorName(), req.getNote())
                            : req.getNote());
        }

        recordLog(apartment, resident, req.getId(), "REQUEST", "REQUEST_APPROVED", manager,
                fromStatus, ResidencyRequestStatus.APPROVED.name(), null,
                "Phê duyệt hồ sơ " + req.getRequestType().name() + " cho căn hộ " + apartment.getApartmentCode());

        activityLogService.log(manager.getId(), manager.getUsername(), "APPROVE_RESIDENCY_REQUEST",
                "RESIDENCY_REQUEST", req.getId(),
                "Phê duyệt yêu cầu căn hộ " + apartment.getApartmentCode() + " cho " + resident.getFullName());

        notificationService.notifyUser(
                resident.getUser(),
                "Hồ sơ căn hộ " + apartment.getApartmentCode() + " đã được duyệt",
                "Ban quản lý đã phê duyệt yêu cầu " + req.getRequestType().name() + " cho căn hộ "
                        + apartment.getApartmentCode() + ".",
                NotificationType.RESIDENCY,
                "RESIDENCY_REQUEST",
                req.getId());

        if (resident.getUser() != null) {
            eventPublisher.publishEvent(new ChatMembershipSyncEvent(resident.getUser().getId()));
        }

        return toRequestResponse(req, true);
    }

    @Transactional
    public ResidencyDtos.ResidencyRequestResponse requestMoreInfo(Long requestId, ResidencyDtos.RequestMoreInfoRequest dto) {
        ResidencyRequest req = findRequestOrThrow(requestId);
        if (req.getStatus() != ResidencyRequestStatus.PENDING) {
            throw new ConflictException("Chỉ có thể yêu cầu bổ sung đối với hồ sơ đang chờ xử lý");
        }

        User manager = findUserOrThrow(SecurityUtils.getCurrentUserId());
        LocalDateTime now = LocalDateTime.now();
        String reason = dto.getReason().trim();
        String fromStatus = req.getStatus().name();

        req.setStatus(ResidencyRequestStatus.NEED_MORE_INFO);
        req.setReviewedBy(manager);
        req.setReviewedAt(now);
        req.setRejectionReason(reason);
        req = requestRepository.save(req);

        recordLog(req.getApartment(), req.getResident(), req.getId(), "REQUEST", "REQUEST_MORE_INFO", manager,
                fromStatus, ResidencyRequestStatus.NEED_MORE_INFO.name(), reason,
                "Yêu cầu bổ sung thông tin/tài liệu: " + reason);

        activityLogService.log(manager.getId(), manager.getUsername(), "REQUEST_MORE_INFO_RESIDENCY",
                "RESIDENCY_REQUEST", req.getId(),
                "Yêu cầu bổ sung hồ sơ căn hộ " + req.getApartment().getApartmentCode() + ": " + reason);

        notificationService.notifyUser(
                req.getResident().getUser(),
                "Hồ sơ căn hộ " + req.getApartment().getApartmentCode() + " cần bổ sung thông tin",
                "Yêu cầu từ Ban quản lý: " + reason + ". Vui lòng cập nhật và gửi lại hồ sơ.",
                NotificationType.RESIDENCY,
                "RESIDENCY_REQUEST",
                req.getId());

        return toRequestResponse(req, true);
    }

    @Transactional
    public ResidencyDtos.ResidencyRequestResponse rejectRequest(Long requestId, ResidencyDtos.RejectResidencyRequest dto) {
        ResidencyRequest req = requestRepository.findByIdForUpdate(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hồ sơ cư trú"));
        if (req.getStatus() != ResidencyRequestStatus.PENDING
                && req.getStatus() != ResidencyRequestStatus.NEED_MORE_INFO) {
            throw new ConflictException("Yêu cầu này đã được xử lý trước đó");
        }

        User manager = findUserOrThrow(SecurityUtils.getCurrentUserId());
        LocalDateTime now = LocalDateTime.now();
        String reason = dto.getRejectionReason().trim();
        String fromStatus = req.getStatus().name();

        req.setStatus(ResidencyRequestStatus.REJECTED);
        req.setActiveDedupeKey(null);
        req.setReviewedBy(manager);
        req.setReviewedAt(now);
        req.setRejectionReason(reason);
        req = requestRepository.save(req);

        List<ResidencyDocument> docs = documentRepository.findByRequestIdOrderByUploadedAtAsc(req.getId());
        for (ResidencyDocument doc : docs) {
            if (doc.getVerificationStatus() == DocumentVerificationStatus.PENDING) {
                doc.setVerificationStatus(DocumentVerificationStatus.REJECTED);
                doc.setVerifiedBy(manager);
                doc.setVerifiedAt(now);
                doc.setRejectionReason(reason);
            }
        }
        documentRepository.saveAll(docs);

        recordLog(req.getApartment(), req.getResident(), req.getId(), "REQUEST", "REQUEST_REJECTED", manager,
                fromStatus, ResidencyRequestStatus.REJECTED.name(), reason,
                "Từ chối hồ sơ: " + reason);

        activityLogService.log(manager.getId(), manager.getUsername(), "REJECT_RESIDENCY_REQUEST",
                "RESIDENCY_REQUEST", req.getId(),
                "Từ chối yêu cầu căn hộ " + req.getApartment().getApartmentCode() + ": " + reason);

        notificationService.notifyUser(
                req.getResident().getUser(),
                "Hồ sơ căn hộ " + req.getApartment().getApartmentCode() + " bị từ chối",
                "Lý do: " + reason + ". Bạn có thể bổ sung tài liệu và gửi lại hồ sơ.",
                NotificationType.RESIDENCY,
                "RESIDENCY_REQUEST",
                req.getId());

        return toRequestResponse(req, true);
    }

    // --- Family / Member Invitations ---

    @Transactional
    public ResidencyDtos.InvitationResponse createInvitation(ResidencyDtos.CreateInvitationRequest req) {
        Long currentUserId = SecurityUtils.getCurrentUserId();
        User actor = findUserOrThrow(currentUserId);
        Apartment apartment = resolveTargetApartment(req.getApartmentId(), req.getApartmentCode(), null);

        boolean isManagerOrAdmin = SecurityUtils.hasAnyRole(RoleCode.ADMIN, RoleCode.MANAGER);
        if (!isManagerOrAdmin) {
            Resident currentResident = getResidentByUserIdOrThrow(currentUserId);
            boolean isOwner = apartmentOwnerRepository.existsByApartmentIdAndResidentIdAndActiveTrue(
                    apartment.getId(), currentResident.getId());
            boolean isPrimaryResident = apartmentResidentRepository
                    .findByApartmentIdAndResidentIdAndActiveTrue(apartment.getId(), currentResident.getId())
                    .map(ApartmentResident::isPrimaryResident)
                    .orElse(false);
            if (!isOwner && !isPrimaryResident) {
                throw new ForbiddenException("Chỉ chủ sở hữu hoặc chủ hộ đã xác minh mới có quyền mời thành viên");
            }
        }

        String phone = normalizePhone(req.getInviteePhone());
        if (!VN_PHONE_PATTERN.matcher(phone).matches()) {
            throw new BusinessException("Số điện thoại thành viên không hợp lệ");
        }
        String email = trimLowerOrNull(req.getInviteeEmail());

        if (invitationRepository.existsByApartmentIdAndInviteePhoneAndStatus(
                apartment.getId(), phone, InvitationStatus.PENDING)) {
            throw new ConflictException("Đã có lời mời đang chờ cho số điện thoại này tại căn hộ " + apartment.getApartmentCode());
        }

        Resident matchedResident = findMatchingResident(email, phone);
        if (matchedResident != null && apartmentResidentRepository.existsByApartmentIdAndResidentIdAndActiveTrue(
                apartment.getId(), matchedResident.getId())) {
            throw new ConflictException("Người này hiện đã là thành viên cư trú tại căn hộ " + apartment.getApartmentCode());
        }

        RelationshipType relType = req.getRelationshipType() != null && req.getRelationshipType() != RelationshipType.OWNER
                ? req.getRelationshipType()
                : RelationshipType.MEMBER;
        LocalDate startDate = req.getStartDate() != null ? req.getStartDate() : LocalDate.now();
        String rawToken = jwtService.generateOpaqueRefreshToken();

        ResidentInvitation invitation = ResidentInvitation.builder()
                .apartment(apartment)
                .invitedByUser(actor)
                .inviteeResident(matchedResident)
                .inviteeName(req.getInviteeName().trim())
                .inviteeEmail(email)
                .inviteePhone(phone)
                .relationshipType(relType)
                .invitationTokenHash(jwtService.hashToken(rawToken))
                .status(InvitationStatus.PENDING)
                .startDate(startDate)
                .expiresAt(LocalDateTime.now().plusDays(7))
                .note(trimOrNull(req.getNote()))
                .build();
        invitation = invitationRepository.save(invitation);

        if (matchedResident != null) {
            recordLog(apartment, matchedResident, null, "INVITATION", "INVITATION_SENT", actor,
                    "Mời tham gia căn hộ " + apartment.getApartmentCode() + " với vai trò " + relType.name());
            notificationService.notifyUser(
                    matchedResident.getUser(),
                    "Lời mời tham gia căn hộ " + apartment.getApartmentCode(),
                    actor.getFullName() + " đã mời bạn tham gia căn hộ " + apartment.getApartmentCode()
                            + ". Vui lòng xác nhận để gửi Ban quản lý phê duyệt.",
                    NotificationType.RESIDENCY,
                    "INVITATION",
                    invitation.getId());
        }

        return toInvitationDto(invitation, currentUserId, findCurrentResidentOrNull());
    }

    @Transactional(readOnly = true)
    public List<ResidencyDtos.InvitationResponse> getMyInvitations() {
        Long userId = SecurityUtils.getCurrentUserId();
        User currentUser = findUserOrThrow(userId);
        Resident resident = findCurrentResidentOrNull();
        Long residentId = resident != null ? resident.getId() : -1L;
        String email = currentUser.getEmail();
        String phone = currentUser.getPhone();

        return invitationRepository.findMyInvitations(userId, residentId, email, phone).stream()
                .map(inv -> toInvitationDto(inv, userId, resident))
                .toList();
    }

    @Transactional
    public ResidencyDtos.ResidencyRequestResponse acceptInvitation(Long invitationId) {
        Long userId = SecurityUtils.getCurrentUserId();
        User currentUser = findUserOrThrow(userId);
        Resident resident = getOrCreateResidentForCurrentUser(currentUser);

        ResidentInvitation invitation = invitationRepository.findByIdWithDetails(invitationId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy lời mời"));
        if (invitation.getStatus() != InvitationStatus.PENDING) {
            throw new ConflictException("Lời mời này không còn hiệu lực");
        }
        if (invitation.getExpiresAt().isBefore(LocalDateTime.now())) {
            invitation.setStatus(InvitationStatus.EXPIRED);
            invitationRepository.save(invitation);
            throw new BusinessException("Lời mời đã hết hạn");
        }

        if (!matchesInvitee(invitation, currentUser, resident)) {
            throw new ForbiddenException("Bạn không phải người được mời của lời mời này");
        }

        if (apartmentResidentRepository.existsByApartmentIdAndResidentIdAndActiveTrue(
                invitation.getApartment().getId(), resident.getId())) {
            throw new ConflictException("Bạn đã là thành viên cư trú tại căn hộ này");
        }

        if (requestRepository.existsByResidentIdAndApartmentIdAndRequestTypeAndStatus(
                resident.getId(), invitation.getApartment().getId(),
                ResidencyRequestType.FAMILY_MEMBER, ResidencyRequestStatus.PENDING)) {
            throw new ConflictException("Bạn đã có yêu cầu đang chờ duyệt cho căn hộ này");
        }

        ResidencyRequest req = ResidencyRequest.builder()
                .resident(resident)
                .apartment(invitation.getApartment())
                .requestType(ResidencyRequestType.FAMILY_MEMBER)
                .relationshipType(invitation.getRelationshipType())
                .status(ResidencyRequestStatus.PENDING)
                .activeDedupeKey(ResidencyRequest.buildDedupeKey(
                        resident.getId(), invitation.getApartment().getId(), ResidencyRequestType.FAMILY_MEMBER))
                .startDate(invitation.getStartDate())
                .note("Xác nhận lời mời từ " + invitation.getInvitedByUser().getFullName()
                        + (invitation.getNote() != null ? " — " + invitation.getNote() : ""))
                .submittedAt(LocalDateTime.now())
                .build();

        try {
            req = requestRepository.saveAndFlush(req);
        } catch (DataIntegrityViolationException ex) {
            throw new ConflictException("Đã có yêu cầu đang chờ duyệt cho căn hộ này");
        }

        invitation.setInviteeResident(resident);
        invitation.setStatus(InvitationStatus.ACCEPTED);
        invitation.setAcceptedAt(LocalDateTime.now());
        invitation.setResidencyRequestId(req.getId());
        invitationRepository.save(invitation);

        recordLog(invitation.getApartment(), resident, req.getId(), "INVITATION", "INVITATION_ACCEPTED", currentUser,
                "Chấp nhận lời mời và gửi hồ sơ chờ Ban quản lý phê duyệt");

        notifyManagers("Yêu cầu thành viên từ lời mời",
                resident.getFullName() + " đã xác nhận lời mời tham gia căn hộ "
                        + invitation.getApartment().getApartmentCode(),
                req.getId());

        return toRequestResponse(req, true);
    }

    @Transactional
    public void cancelInvitation(Long invitationId) {
        Long userId = SecurityUtils.getCurrentUserId();
        ResidentInvitation invitation = invitationRepository.findByIdWithDetails(invitationId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy lời mời"));
        boolean isManagerOrAdmin = SecurityUtils.hasAnyRole(RoleCode.ADMIN, RoleCode.MANAGER);
        if (!isManagerOrAdmin && !invitation.getInvitedByUser().getId().equals(userId)) {
            throw new ForbiddenException("Bạn không có quyền hủy lời mời này");
        }
        if (invitation.getStatus() != InvitationStatus.PENDING) {
            throw new BusinessException("Chỉ có thể hủy lời mời đang chờ xác nhận");
        }
        invitation.setStatus(InvitationStatus.CANCELLED);
        invitationRepository.save(invitation);
    }

    // --- Tenancy Expiration, Renewal & Ownership Termination ---

    @Scheduled(cron = "0 5 0 * * *", zone = "Asia/Ho_Chi_Minh")
    @Transactional
    public int expireOverdueTenancies() {
        LocalDate today = LocalDate.now();
        List<ApartmentResident> overdue = apartmentResidentRepository.findExpiredActiveTenancies(
                RelationshipType.TENANT, today);
        if (overdue.isEmpty()) {
            return 0;
        }
        for (ApartmentResident link : overdue) {
            link.setActive(false);
            link.setStatus(ResidencyStatus.EXPIRED);
            link.setNote(appendNote(link.getNote(), "Hợp đồng thuê hết hạn ngày " + link.getEndDate()));
            apartmentResidentRepository.save(link);

            refreshApartmentOccupancy(link.getApartment());
            deactivateResidentVehiclesIfNoActiveRelation(link.getApartment(), link.getResident(),
                    "Tự động ngừng xe do hợp đồng thuê hết hạn ngày " + link.getEndDate());
            recordLog(link.getApartment(), link.getResident(), link.getSourceRequestId(), "RESIDENCY",
                    "TENANCY_EXPIRED", null,
                    "Hợp đồng thuê căn hộ " + link.getApartment().getApartmentCode() + " hết hạn");

            notificationService.notifyUser(
                    link.getResident().getUser(),
                    "Hợp đồng thuê căn hộ " + link.getApartment().getApartmentCode() + " đã hết hạn",
                    "Quan hệ thuê căn hộ " + link.getApartment().getApartmentCode()
                            + " đã chuyển sang trạng thái hết hạn. Vui lòng liên hệ Ban quản lý nếu gia hạn.",
                    NotificationType.RESIDENCY,
                    "APARTMENT_RESIDENT",
                    link.getId());
            if (link.getResident().getUser() != null) {
                eventPublisher.publishEvent(new ChatMembershipSyncEvent(link.getResident().getUser().getId()));
            }
        }
        return overdue.size();
    }

    @Transactional
    public BuildingDtos.ResidencyItemDto renewTenancy(Long residencyId, ResidencyDtos.RenewTenancyRequest dto) {
        ApartmentResident current = apartmentResidentRepository.findById(residencyId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bản ghi thuê căn hộ"));
        if (current.getRelationshipType() != RelationshipType.TENANT) {
            throw new BusinessException("Chỉ áp dụng gia hạn cho quan hệ thuê căn hộ");
        }
        if (dto.getNewEndDate().isBefore(dto.getNewStartDate())) {
            throw new BusinessException("Ngày kết thúc gia hạn phải sau ngày bắt đầu");
        }

        User manager = findUserOrThrow(SecurityUtils.getCurrentUserId());
        LocalDateTime now = LocalDateTime.now();

        if (current.isActive()) {
            current.setActive(false);
            current.setStatus(ResidencyStatus.ENDED);
            if (current.getEndDate() == null || current.getEndDate().isAfter(dto.getNewStartDate())) {
                current.setEndDate(dto.getNewStartDate());
            }
            current.setNote(appendNote(current.getNote(), "Gia hạn sang kỳ mới"));
            apartmentResidentRepository.save(current);
        }

        ApartmentResident renewed = ApartmentResident.builder()
                .apartment(current.getApartment())
                .resident(current.getResident())
                .relationshipType(RelationshipType.TENANT)
                .startDate(dto.getNewStartDate())
                .endDate(dto.getNewEndDate())
                .primaryResident(current.isPrimaryResident())
                .active(true)
                .status(ResidencyStatus.ACTIVE)
                .landlordName(current.getLandlordName())
                .landlordPhone(current.getLandlordPhone())
                .sourceRequestId(current.getSourceRequestId())
                .approvedBy(manager)
                .approvedAt(now)
                .note(trimOrNull(dto.getNote()) != null ? dto.getNote().trim() : "Gia hạn hợp đồng thuê")
                .build();
        renewed = apartmentResidentRepository.save(renewed);

        if (current.getApartment().getStatus() == ApartmentStatus.EMPTY) {
            current.getApartment().setStatus(ApartmentStatus.OCCUPIED);
            apartmentRepository.save(current.getApartment());
        }

        recordLog(current.getApartment(), current.getResident(), current.getSourceRequestId(), "RESIDENCY",
                "TENANCY_EXTENDED", manager,
                "Gia hạn hợp đồng thuê đến ngày " + dto.getNewEndDate());

        notificationService.notifyUser(
                current.getResident().getUser(),
                "Gia hạn thuê căn hộ " + current.getApartment().getApartmentCode(),
                "Hợp đồng thuê căn hộ " + current.getApartment().getApartmentCode()
                        + " đã được gia hạn đến ngày " + dto.getNewEndDate() + ".",
                NotificationType.RESIDENCY,
                "APARTMENT_RESIDENT",
                renewed.getId());

        if (current.getResident().getUser() != null) {
            eventPublisher.publishEvent(new ChatMembershipSyncEvent(current.getResident().getUser().getId()));
        }

        return toResidencyDto(renewed);
    }

    @Transactional
    public ResidencyDtos.ApartmentOwnerDto endOwnership(Long ownerId, ResidencyDtos.EndOwnershipRequest dto) {
        ApartmentOwner owner = apartmentOwnerRepository.findById(ownerId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bản ghi chủ sở hữu"));
        if (!owner.isActive()) {
            throw new BusinessException("Quan hệ sở hữu này đã kết thúc trước đó");
        }
        if (dto.getEndDate().isBefore(owner.getStartDate())) {
            throw new BusinessException("Ngày kết thúc không thể trước ngày bắt đầu sở hữu");
        }
        User manager = findUserOrThrow(SecurityUtils.getCurrentUserId());
        owner.setActive(false);
        owner.setVerificationStatus("ENDED");
        owner.setEndDate(dto.getEndDate());
        if (dto.getNote() != null && !dto.getNote().isBlank()) {
            owner.setNote(dto.getNote().trim());
        }
        owner = apartmentOwnerRepository.save(owner);
        deactivateResidentVehiclesIfNoActiveRelation(owner.getApartment(), owner.getResident(),
                "Tự động ngừng xe do kết thúc quyền sở hữu căn hộ " + owner.getApartment().getApartmentCode());

        recordLog(owner.getApartment(), owner.getResident(), owner.getSourceRequestId(), "OWNERSHIP",
                "OWNERSHIP_ENDED", manager,
                "Kết thúc quyền sở hữu căn hộ " + owner.getApartment().getApartmentCode());

        if (owner.getResident().getUser() != null) {
            eventPublisher.publishEvent(new ChatMembershipSyncEvent(owner.getResident().getUser().getId()));
        }

        return toOwnerDto(owner);
    }

    private void deactivateResidentVehiclesIfNoActiveRelation(Apartment apartment, Resident resident, String reason) {
        boolean stillResident = apartmentResidentRepository.existsByApartmentIdAndResidentIdAndActiveTrue(
                apartment.getId(), resident.getId());
        boolean stillOwner = apartmentOwnerRepository.existsByApartmentIdAndResidentIdAndActiveTrue(
                apartment.getId(), resident.getId());
        if (stillResident || stillOwner) {
            return;
        }
        List<Vehicle> activeVehicles = vehicleRepository.findByApartmentIdAndResidentIdAndStatus(
                apartment.getId(), resident.getId(), VehicleStatus.ACTIVE);
        if (activeVehicles.isEmpty()) {
            return;
        }
        LocalDate today = LocalDate.now();
        for (Vehicle vehicle : activeVehicles) {
            vehicle.setStatus(VehicleStatus.INACTIVE);
            vehicle.setDeactivatedAt(today);
            vehicle.setNote(reason);
            vehicleRepository.save(vehicle);
            activityLogService.log(null, "SYSTEM", "AUTO_DEACTIVATE_VEHICLE",
                    "VEHICLE", vehicle.getId(),
                    "Ngừng xe " + vehicle.getLicensePlate() + ": " + reason);
        }
    }

    // --- Internal Helpers ---

    private void createResidencyRecord(Apartment apartment, Resident resident, RelationshipType relType,
                                       LocalDate startDate, LocalDate endDate, boolean primary,
                                       String landlordName, String landlordPhone, Long sourceRequestId,
                                       User approvedBy, LocalDateTime approvedAt, String note) {
        if (apartmentResidentRepository.existsByApartmentIdAndResidentIdAndActiveTrue(apartment.getId(), resident.getId())) {
            throw new ConflictException("Cư dân đã có quan hệ cư trú đang hoạt động tại căn hộ này");
        }
        ApartmentResident link = ApartmentResident.builder()
                .apartment(apartment)
                .resident(resident)
                .relationshipType(relType)
                .startDate(startDate)
                .endDate(endDate)
                .primaryResident(primary)
                .active(true)
                .status(ResidencyStatus.ACTIVE)
                .landlordName(landlordName)
                .landlordPhone(landlordPhone)
                .sourceRequestId(sourceRequestId)
                .approvedBy(approvedBy)
                .approvedAt(approvedAt)
                .note(note)
                .build();
        apartmentResidentRepository.save(link);

        if (apartment.getStatus() == ApartmentStatus.EMPTY) {
            apartment.setStatus(ApartmentStatus.OCCUPIED);
            apartmentRepository.save(apartment);
        }

        recordLog(apartment, resident, sourceRequestId, "RESIDENCY", "RESIDENCY_CREATED", approvedBy,
                "Kích hoạt quan hệ cư trú (" + relType.name() + ") tại căn hộ " + apartment.getApartmentCode());
    }

    private void ensureNoOpenRequest(Long residentId, Long apartmentId, ResidencyRequestType type) {
        if (requestRepository.existsByResidentIdAndApartmentIdAndRequestTypeAndStatus(
                residentId, apartmentId, type, ResidencyRequestStatus.PENDING)
                || requestRepository.existsByResidentIdAndApartmentIdAndRequestTypeAndStatus(
                        residentId, apartmentId, type, ResidencyRequestStatus.NEED_MORE_INFO)) {
            throw new ConflictException("Đã có yêu cầu đang chờ duyệt hoặc cần bổ sung cho căn hộ và loại quan hệ này");
        }
    }

    private void checkNoConflictingActiveRelation(Long residentId, Long apartmentId, ResidencyRequestType type) {
        if (type == ResidencyRequestType.OWNERSHIP
                && apartmentOwnerRepository.existsByApartmentIdAndResidentIdAndActiveTrue(apartmentId, residentId)) {
            throw new ConflictException("Bạn đã được xác minh là chủ sở hữu của căn hộ này");
        }
        if ((type == ResidencyRequestType.TENANCY || type == ResidencyRequestType.FAMILY_MEMBER)
                && apartmentResidentRepository.existsByApartmentIdAndResidentIdAndActiveTrue(apartmentId, residentId)) {
            throw new ConflictException("Bạn hiện đang có quan hệ cư trú đang hoạt động tại căn hộ này");
        }
    }

    private BigDecimal validateAndNormalizeRequestFields(ResidencyRequestType type,
                                                           OwnershipType ownershipType,
                                                           BigDecimal ownershipPercentage,
                                                           String landlordPhone,
                                                           LocalDate startDate,
                                                           LocalDate endDate,
                                                           String idCardNumber,
                                                           Resident currentResident,
                                                           Apartment apartment) {
        if (startDate == null) {
            throw new BusinessException("Ngày bắt đầu không được để trống");
        }
        BigDecimal normalizedPct = null;
        if (type == ResidencyRequestType.OWNERSHIP) {
            OwnershipType effectiveType = ownershipType != null ? ownershipType : OwnershipType.SOLE;
            if (effectiveType == OwnershipType.SOLE) {
                normalizedPct = ownershipPercentage != null ? ownershipPercentage : ONE_HUNDRED;
            } else {
                if (ownershipPercentage == null) {
                    throw new BusinessException("Vui lòng nhập tỷ lệ sở hữu (%) đối với hình thức đồng sở hữu");
                }
                normalizedPct = ownershipPercentage;
            }
            if (normalizedPct.compareTo(BigDecimal.ZERO) <= 0 || normalizedPct.compareTo(ONE_HUNDRED) > 0) {
                throw new BusinessException("Tỷ lệ sở hữu phải lớn hơn 0% và tối đa 100%");
            }
            validateOwnershipPercentageCapacity(apartment, normalizedPct);
        }
        if (type == ResidencyRequestType.TENANCY) {
            if (endDate == null) {
                throw new BusinessException("Vui lòng nhập ngày kết thúc hợp đồng thuê");
            }
            if (endDate.isBefore(startDate)) {
                throw new BusinessException("Ngày kết thúc thuê không thể trước ngày bắt đầu thuê");
            }
            if (landlordPhone != null && !landlordPhone.isBlank()) {
                String normalized = normalizePhone(landlordPhone);
                if (!VN_PHONE_PATTERN.matcher(normalized).matches()) {
                    throw new BusinessException("Số điện thoại bên cho thuê không hợp lệ");
                }
            }
        }
        if (idCardNumber != null && !idCardNumber.isBlank()) {
            String trimmedId = idCardNumber.trim();
            if (currentResident == null || !trimmedId.equalsIgnoreCase(currentResident.getIdCardNumber())) {
                if (residentRepository.existsByIdCardNumberAndDeletedAtIsNull(trimmedId)) {
                    throw new ConflictException("Số CCCD/CMND đã được sử dụng bởi hồ sơ cư dân khác");
                }
            }
        }
        return normalizedPct;
    }

    private void validateOwnershipPercentageCapacity(Apartment apartment, BigDecimal newPct) {
        BigDecimal currentTotal = apartmentOwnerRepository.sumActiveOwnershipPercentage(apartment.getId());
        if (currentTotal == null) {
            currentTotal = BigDecimal.ZERO;
        }
        if (currentTotal.add(newPct).compareTo(ONE_HUNDRED) > 0) {
            throw new ConflictException("Tổng tỷ lệ sở hữu của căn hộ " + apartment.getApartmentCode()
                    + " hiện là " + currentTotal.stripTrailingZeros().toPlainString()
                    + "%, cộng thêm " + newPct.stripTrailingZeros().toPlainString() + "% sẽ vượt quá 100%");
        }
    }

    private Apartment resolveTargetApartment(Long apartmentId, String apartmentCode, Integer floorNumber) {
        if (apartmentCode != null && !apartmentCode.isBlank()) {
            String code = apartmentCode.trim().toUpperCase();
            Apartment apt = apartmentRepository.findByApartmentCodeAndDeletedAtIsNull(code)
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Không tìm thấy căn hộ với mã \"" + code + "\". Vui lòng kiểm tra lại mã do Ban quản lý cung cấp"));
            if (floorNumber != null && !apt.getFloorNumber().equals(floorNumber)) {
                throw new BusinessException("Mã căn hộ " + apt.getApartmentCode()
                        + " không thuộc tầng " + floorNumber + ". Vui lòng kiểm tra lại");
            }
            return apt;
        }
        if (apartmentId != null) {
            Apartment apt = apartmentRepository.findByIdAndDeletedAtIsNull(apartmentId)
                    .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy căn hộ"));
            if (floorNumber != null && !apt.getFloorNumber().equals(floorNumber)) {
                throw new BusinessException("Căn hộ đã chọn không thuộc tầng " + floorNumber);
            }
            return apt;
        }
        throw new BusinessException("Vui lòng nhập mã căn hộ");
    }

    private Apartment resolveOfflineApartment(ResidencyDtos.OfflineResidencyRequest req) {
        if ((req.getApartmentCode() != null && !req.getApartmentCode().isBlank()) || req.getApartmentId() != null) {
            return resolveTargetApartment(req.getApartmentId(), req.getApartmentCode(), req.getFloorNumber());
        }
        if (req.getBuildingId() != null && req.getFloorNumber() != null
                && req.getApartmentNumber() != null && !req.getApartmentNumber().isBlank()) {
            String normalizedNum = BuildingService.normalizeApartmentNumber(req.getApartmentNumber());
            return apartmentRepository
                    .findByBuildingIdAndFloorNumberAndApartmentNumberAndDeletedAtIsNull(
                            req.getBuildingId(), req.getFloorNumber(), normalizedNum)
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "Không tìm thấy căn hộ số " + normalizedNum + " tại tầng " + req.getFloorNumber()));
        }
        throw new BusinessException("Vui lòng nhập mã căn hộ hoặc chọn Tòa nhà + Tầng + Số căn hộ");
    }

    private Resident resolveOrCreateOfflineResident(String fullName, String email, String phone, String idCard) {
        if (idCard != null) {
            Optional<Resident> byIdCard = residentRepository.findFirstByIdCardNumberAndDeletedAtIsNull(idCard);
            if (byIdCard.isPresent()) {
                return ensureUserLinkedToResident(byIdCard.get(), fullName, email, phone);
            }
        }
        if (email != null) {
            Optional<User> existingUser = userRepository.findByEmailWithRoles(email);
            if (existingUser.isPresent()) {
                User u = existingUser.get();
                return residentRepository.findByUserIdAndDeletedAtIsNull(u.getId())
                        .orElseGet(() -> residentRepository.save(Resident.builder()
                                .user(u)
                                .fullName(fullName)
                                .phone(phone)
                                .email(email)
                                .idCardNumber(idCard)
                                .status("ACTIVE")
                                .build()));
            }
        }
        Optional<User> userByPhone = userRepository.findByPhoneWithRoles(phone);
        if (userByPhone.isPresent()) {
            User u = userByPhone.get();
            return residentRepository.findByUserIdAndDeletedAtIsNull(u.getId())
                    .orElseGet(() -> residentRepository.save(Resident.builder()
                            .user(u)
                            .fullName(fullName)
                            .phone(phone)
                            .email(email != null ? email : u.getEmail())
                            .idCardNumber(idCard)
                            .status("ACTIVE")
                            .build()));
        }
        Optional<Resident> orphanResident = residentRepository.findFirstByPhoneAndUserIsNullAndDeletedAtIsNull(phone);
        if (orphanResident.isEmpty() && email != null) {
            orphanResident = residentRepository.findFirstByEmailIgnoreCaseAndUserIsNullAndDeletedAtIsNull(email);
        }
        if (orphanResident.isPresent()) {
            Resident existing = orphanResident.get();
            if (idCard != null && (existing.getIdCardNumber() == null || existing.getIdCardNumber().isBlank())) {
                existing.setIdCardNumber(idCard);
                residentRepository.save(existing);
            }
            return ensureUserLinkedToResident(existing, fullName, email, phone);
        }

        User newUser = createOfflineResidentUser(fullName, email, phone);
        return residentRepository.save(Resident.builder()
                .user(newUser)
                .fullName(fullName)
                .phone(phone)
                .email(email != null ? email : newUser.getEmail())
                .idCardNumber(idCard)
                .status("ACTIVE")
                .build());
    }

    private Resident ensureUserLinkedToResident(Resident resident, String fullName, String email, String phone) {
        if (resident.getUser() != null) {
            return resident;
        }
        User user = createOfflineResidentUser(
                fullName,
                email != null ? email : trimLowerOrNull(resident.getEmail()),
                phone != null ? phone : resident.getPhone());
        resident.setUser(user);
        return residentRepository.save(resident);
    }

    private User createOfflineResidentUser(String fullName, String email, String phone) {
        String baseUsername = email != null
                ? email.split("@")[0].replaceAll("[^a-zA-Z0-9._-]", "")
                : "res_" + phone.replaceAll("\\D", "");
        if (baseUsername.isBlank()) {
            baseUsername = "resident";
        }
        String candidate = baseUsername;
        int suffix = 1;
        while (userRepository.existsByUsernameAndDeletedAtIsNull(candidate)) {
            candidate = baseUsername + suffix++;
        }
        if (email != null && userRepository.existsByEmailAndDeletedAtIsNull(email)) {
            throw new ConflictException("Email " + email + " đã thuộc về một tài khoản khác");
        }
        if (phone != null && userRepository.existsByPhoneAndDeletedAtIsNull(phone)) {
            throw new ConflictException("Số điện thoại " + phone + " đã thuộc về một tài khoản khác");
        }
        Role residentRole = roleRepository.findByCode(RoleCode.RESIDENT)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy vai trò RESIDENT"));
        String randomSecret = UUID.randomUUID().toString();
        User user = User.builder()
                .username(candidate)
                .passwordHash(passwordEncoder.encode(randomSecret))
                .fullName(fullName)
                .email(email)
                .phone(phone)
                .status(UserStatus.ACTIVE)
                .build();
        user.getUserRoles().add(UserRole.builder().user(user).role(residentRole).build());
        User saved = userRepository.save(user);
        try {
            if (email != null && emailService.isSmtpConfigured()) {
                authService.createAndEmailResetLink(saved, false);
            }
        } catch (RuntimeException ex) {
            log.warn("Could not dispatch activation email for offline resident {}: {}", candidate, ex.getMessage());
        }
        return saved;
    }

    @Transactional
    public Map<String, Object> issueResidentActivation(Long residentId) {
        Resident resident = residentRepository.findByIdAndDeletedAtIsNull(residentId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy cư dân"));
        User user = resident.getUser();
        if (user == null) {
            throw new BusinessException("Cư dân chưa được liên kết với tài khoản đăng nhập");
        }
        AuthService.ResetLinkDispatch dispatch = authService.createAndEmailResetLink(user, false);
        User actor = findUserOrThrow(SecurityUtils.getCurrentUserId());
        activityLogService.log(actor.getId(), actor.getUsername(), "ISSUE_ACTIVATION",
                "RESIDENT", resident.getId(),
                "Cấp liên kết kích hoạt tài khoản cho cư dân " + resident.getFullName());
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("username", user.getUsername());
        result.put("emailSent", dispatch.emailDelivered());
        if (!dispatch.emailDelivered()) {
            result.put("activationLink", dispatch.resetLink());
        }
        return result;
    }

    private RelationshipType mapRelationshipType(ResidencyRequestType type) {
        return switch (type) {
            case OWNERSHIP -> RelationshipType.OWNER;
            case TENANCY -> RelationshipType.TENANT;
            case FAMILY_MEMBER -> RelationshipType.MEMBER;
        };
    }

    private void refreshApartmentOccupancy(Apartment apartment) {
        if (apartment.getStatus() == ApartmentStatus.MAINTENANCE) {
            return;
        }
        boolean hasResidents = apartmentResidentRepository.existsByApartmentIdAndActiveTrue(apartment.getId());
        apartment.setStatus(hasResidents ? ApartmentStatus.OCCUPIED : ApartmentStatus.EMPTY);
        apartmentRepository.save(apartment);
    }

    private Resident getOrCreateResidentForCurrentUser(User user) {
        return residentRepository.findByUserIdAndDeletedAtIsNull(user.getId())
                .orElseGet(() -> residentRepository.save(Resident.builder()
                        .user(user)
                        .fullName(user.getFullName())
                        .phone(user.getPhone() != null ? user.getPhone() : "")
                        .email(user.getEmail())
                        .status("ACTIVE")
                        .build()));
    }

    private Resident findCurrentResidentOrNull() {
        return residentRepository.findByUserIdAndDeletedAtIsNull(SecurityUtils.getCurrentUserId()).orElse(null);
    }

    private Resident getResidentByUserIdOrThrow(Long userId) {
        return residentRepository.findByUserIdAndDeletedAtIsNull(userId)
                .orElseThrow(() -> new ForbiddenException("Tài khoản chưa có hồ sơ cư dân"));
    }

    private Resident findMatchingResident(String email, String phone) {
        if (email != null && !email.isBlank()) {
            Optional<User> userByEmail = userRepository.findByEmailWithRoles(email);
            if (userByEmail.isPresent()) {
                Optional<Resident> r = residentRepository.findByUserIdAndDeletedAtIsNull(userByEmail.get().getId());
                if (r.isPresent()) {
                    return r.get();
                }
            }
            Optional<Resident> rByEmail = residentRepository.findFirstByEmailIgnoreCaseAndUserIsNullAndDeletedAtIsNull(email);
            if (rByEmail.isPresent()) {
                return rByEmail.get();
            }
        }
        if (phone != null && !phone.isBlank()) {
            return residentRepository.findFirstByPhoneAndUserIsNullAndDeletedAtIsNull(phone).orElse(null);
        }
        return null;
    }

    private boolean matchesInvitee(ResidentInvitation inv, User user, Resident resident) {
        if (inv.getInviteeResident() != null && inv.getInviteeResident().getId().equals(resident.getId())) {
            return true;
        }
        if (inv.getInviteeEmail() != null && user.getEmail() != null
                && inv.getInviteeEmail().equalsIgnoreCase(user.getEmail())) {
            return true;
        }
        return inv.getInviteePhone() != null && user.getPhone() != null
                && normalizePhone(inv.getInviteePhone()).equals(normalizePhone(user.getPhone()));
    }

    private void enforceRequestReadOrUploadAccess(ResidencyRequest req) {
        if (SecurityUtils.hasAnyRole(RoleCode.ADMIN, RoleCode.MANAGER)) {
            return;
        }
        enforceOwnerOnly(req);
    }

    private void enforceOwnerOnly(ResidencyRequest req) {
        Long userId = SecurityUtils.getCurrentUserId();
        User ownerUser = req.getResident().getUser();
        if (ownerUser == null || !ownerUser.getId().equals(userId)) {
            throw new ForbiddenException("Bạn không có quyền truy cập hồ sơ xác minh của người khác");
        }
    }

    private ResidencyRequest findRequestOrThrow(Long requestId) {
        return requestRepository.findByIdWithDetails(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy yêu cầu liên kết căn hộ"));
    }

    private User findUserOrThrow(Long userId) {
        return userRepository.findByIdWithRoles(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài khoản"));
    }

    private void notifyManagers(String title, String content, Long requestId) {
        Set<Long> notifiedIds = new HashSet<>();
        for (RoleCode roleCode : List.of(RoleCode.MANAGER, RoleCode.ADMIN)) {
            for (User u : userRepository.findActiveByRole(roleCode)) {
                if (notifiedIds.add(u.getId())) {
                    notificationService.notifyUser(u, title, content, NotificationType.RESIDENCY,
                            "RESIDENCY_REQUEST", requestId);
                }
            }
        }
    }

    private void recordLog(Apartment apartment, Resident resident, Long requestId,
                           String category, String action, User actor, String details) {
        recordLog(apartment, resident, requestId, category, action, actor, null, null, null, details);
    }

    private void recordLog(Apartment apartment, Resident resident, Long requestId,
                           String category, String action, User actor,
                           String fromStatus, String toStatus, String reason, String details) {
        logRepository.save(ResidencyRelationshipLog.builder()
                .apartment(apartment)
                .resident(resident)
                .requestId(requestId)
                .relationCategory(category)
                .action(action)
                .fromStatus(fromStatus)
                .toStatus(toStatus)
                .reason(reason)
                .actorUser(actor)
                .details(details)
                .build());
    }

    private ResidencyDtos.ResidencyRequestResponse toRequestResponse(ResidencyRequest req, boolean includeLogsAndDocs) {
        List<ResidencyDtos.ResidencyDocumentDto> docs = includeLogsAndDocs
                ? documentRepository.findByRequestIdOrderByUploadedAtAsc(req.getId()).stream()
                        .map(this::toDocumentDto).toList()
                : List.of();
        List<ResidencyDtos.ResidencyRelationshipLogDto> logs = includeLogsAndDocs
                ? logRepository.findByRequestIdWithDetails(req.getId()).stream()
                        .map(this::toLogDto).toList()
                : List.of();
        Building b = req.getApartment().getBuilding() != null
                ? req.getApartment().getBuilding()
                : req.getApartment().getFloor().getBuilding();

        return ResidencyDtos.ResidencyRequestResponse.builder()
                .id(req.getId())
                .residentId(req.getResident().getId())
                .residentName(req.getResident().getFullName())
                .residentPhone(req.getResident().getPhone())
                .residentEmail(req.getResident().getEmail())
                .residentIdCardNumber(req.getResident().getIdCardNumber())
                .apartmentId(req.getApartment().getId())
                .apartmentCode(req.getApartment().getApartmentCode())
                .buildingName(b != null ? b.getName() : null)
                .floorNumber(req.getApartment().getFloorNumber())
                .apartmentNumber(req.getApartment().getApartmentNumber())
                .floorName(req.getApartment().getFloor().getName())
                .requestType(req.getRequestType())
                .relationshipType(req.getRelationshipType())
                .status(req.getStatus())
                .channel(req.getChannel())
                .createdByName(req.getCreatedBy() != null ? req.getCreatedBy().getFullName() : null)
                .alsoResiding(req.isAlsoResiding())
                .ownershipType(req.getOwnershipType())
                .ownershipPercentage(req.getOwnershipPercentage())
                .ownershipCertificateNo(req.getOwnershipCertificateNo())
                .landlordName(req.getLandlordName())
                .landlordPhone(req.getLandlordPhone())
                .sponsorName(req.getSponsorName())
                .startDate(req.getStartDate())
                .endDate(req.getEndDate())
                .idCardNumber(req.getIdCardNumber())
                .note(req.getNote())
                .submittedAt(req.getSubmittedAt())
                .reviewedByName(req.getReviewedBy() != null ? req.getReviewedBy().getFullName() : null)
                .reviewedAt(req.getReviewedAt())
                .rejectionReason(req.getRejectionReason())
                .resubmittedCount(req.getResubmittedCount())
                .documents(docs)
                .logs(logs)
                .build();
    }

    private ResidencyDtos.ResidencyDocumentDto toDocumentDto(ResidencyDocument d) {
        return ResidencyDtos.ResidencyDocumentDto.builder()
                .id(d.getId())
                .requestId(d.getRequest().getId())
                .documentType(d.getDocumentType())
                .fileName(d.getFileName())
                .downloadUrl("/api/residency-documents/" + d.getId() + "/download")
                .contentType(d.getContentType())
                .fileSize(d.getFileSize())
                .uploadedAt(d.getUploadedAt())
                .verificationStatus(d.getVerificationStatus())
                .verifiedByName(d.getVerifiedBy() != null ? d.getVerifiedBy().getFullName() : null)
                .verifiedAt(d.getVerifiedAt())
                .rejectionReason(d.getRejectionReason())
                .build();
    }

    private ResidencyDtos.ResidencyRelationshipLogDto toLogDto(ResidencyRelationshipLog l) {
        return ResidencyDtos.ResidencyRelationshipLogDto.builder()
                .id(l.getId())
                .apartmentId(l.getApartment().getId())
                .apartmentCode(l.getApartment().getApartmentCode())
                .residentId(l.getResident().getId())
                .residentName(l.getResident().getFullName())
                .requestId(l.getRequestId())
                .relationCategory(l.getRelationCategory())
                .action(l.getAction())
                .fromStatus(l.getFromStatus())
                .toStatus(l.getToStatus())
                .reason(l.getReason())
                .actorName(l.getActorUser() != null ? l.getActorUser().getFullName() : "Hệ thống")
                .details(l.getDetails())
                .createdAt(l.getCreatedAt())
                .build();
    }

    private ResidencyDtos.ApartmentOwnerDto toOwnerDto(ApartmentOwner ao) {
        Building b = ao.getApartment().getBuilding();
        return ResidencyDtos.ApartmentOwnerDto.builder()
                .id(ao.getId())
                .apartmentId(ao.getApartment().getId())
                .apartmentCode(ao.getApartment().getApartmentCode())
                .buildingName(b != null ? b.getName() : null)
                .floorNumber(ao.getApartment().getFloorNumber())
                .floorName(ao.getApartment().getFloor().getName())
                .residentId(ao.getResident().getId())
                .residentName(ao.getResident().getFullName())
                .residentPhone(ao.getResident().getPhone())
                .ownershipType(ao.getOwnershipType())
                .ownershipPercentage(ao.getOwnershipPercentage())
                .ownershipCertificateNo(ao.getOwnershipCertificateNo())
                .startDate(ao.getStartDate())
                .endDate(ao.getEndDate())
                .verificationStatus(ao.getVerificationStatus())
                .active(ao.isActive())
                .note(ao.getNote())
                .build();
    }

    private BuildingDtos.ResidencyItemDto toResidencyDto(ApartmentResident ar) {
        Building b = ar.getApartment().getBuilding();
        return BuildingDtos.ResidencyItemDto.builder()
                .id(ar.getId())
                .apartmentId(ar.getApartment().getId())
                .apartmentCode(ar.getApartment().getApartmentCode())
                .buildingName(b != null ? b.getName() : null)
                .floorNumber(ar.getApartment().getFloorNumber())
                .floorName(ar.getApartment().getFloor().getName())
                .residentId(ar.getResident().getId())
                .residentName(ar.getResident().getFullName())
                .residentPhone(ar.getResident().getPhone())
                .relationshipType(ar.getRelationshipType())
                .startDate(ar.getStartDate())
                .endDate(ar.getEndDate())
                .primaryResident(ar.isPrimaryResident())
                .active(ar.isActive())
                .status(ar.getStatus())
                .landlordName(ar.getLandlordName())
                .landlordPhone(ar.getLandlordPhone())
                .note(ar.getNote())
                .build();
    }

    private ResidencyDtos.InvitationResponse toInvitationDto(ResidentInvitation inv, Long currentUserId, Resident currentResident) {
        boolean incoming = !inv.getInvitedByUser().getId().equals(currentUserId)
                && (currentResident != null && inv.getInviteeResident() != null
                        && inv.getInviteeResident().getId().equals(currentResident.getId())
                || (currentResident != null && inv.getInviteeEmail() != null
                        && inv.getInviteeEmail().equalsIgnoreCase(currentResident.getEmail()))
                || (currentResident != null && inv.getInviteePhone() != null
                        && inv.getInviteePhone().equals(currentResident.getPhone())));

        return ResidencyDtos.InvitationResponse.builder()
                .id(inv.getId())
                .apartmentId(inv.getApartment().getId())
                .apartmentCode(inv.getApartment().getApartmentCode())
                .floorName(inv.getApartment().getFloor().getName())
                .invitedByUserId(inv.getInvitedByUser().getId())
                .invitedByName(inv.getInvitedByUser().getFullName())
                .inviteeResidentId(inv.getInviteeResident() != null ? inv.getInviteeResident().getId() : null)
                .inviteeName(inv.getInviteeName())
                .inviteeEmail(inv.getInviteeEmail())
                .inviteePhone(inv.getInviteePhone())
                .relationshipType(inv.getRelationshipType())
                .status(inv.getStatus())
                .residencyRequestId(inv.getResidencyRequestId())
                .startDate(inv.getStartDate())
                .expiresAt(inv.getExpiresAt())
                .acceptedAt(inv.getAcceptedAt())
                .note(inv.getNote())
                .createdAt(inv.getCreatedAt())
                .incomingForCurrentUser(incoming)
                .build();
    }

    private String trimOrNull(String val) {
        return (val == null || val.isBlank()) ? null : val.trim();
    }

    private String trimLowerOrNull(String val) {
        return (val == null || val.isBlank()) ? null : val.trim().toLowerCase();
    }

    private String normalizePhone(String phone) {
        return phone.trim().replaceAll("[\\s.-]", "");
    }

    private String normalizePhoneOrNull(String phone) {
        return (phone == null || phone.isBlank()) ? null : normalizePhone(phone);
    }

    private String appendNote(String existing, String addition) {
        if (existing == null || existing.isBlank()) {
            return addition;
        }
        return existing + " | " + addition;
    }

    private record ResidencyDocumentDtoHolder(ResidencyDtos.ResidencyDocumentDto dto) {}

    public record DocumentDownload(Resource resource, String fileName, String contentType) {}
}
