package com.buildingcare.service;

import com.buildingcare.common.PageResponse;
import com.buildingcare.dto.building.BuildingDtos;
import com.buildingcare.dto.residency.ResidencyDtos;
import com.buildingcare.entity.*;
import com.buildingcare.entity.enums.ApartmentStatus;
import com.buildingcare.entity.enums.FloorZoneType;
import com.buildingcare.entity.enums.OwnershipType;
import com.buildingcare.entity.enums.RelationshipType;
import com.buildingcare.entity.enums.ResidencyRequestStatus;
import com.buildingcare.entity.enums.ResidencyStatus;
import com.buildingcare.entity.enums.RoleCode;
import com.buildingcare.entity.enums.VehicleStatus;
import com.buildingcare.event.ChatMembershipSyncEvent;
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
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class BuildingService {

    private final BuildingRepository buildingRepository;
    private final FloorRepository floorRepository;
    private final ApartmentRepository apartmentRepository;
    private final ResidentRepository residentRepository;
    private final ApartmentResidentRepository apartmentResidentRepository;
    private final ApartmentOwnerRepository apartmentOwnerRepository;
    private final ResidencyRequestRepository residencyRequestRepository;
    private final ResidencyRelationshipLogRepository residencyRelationshipLogRepository;
    private final VehicleRepository vehicleRepository;
    private final InvoiceRepository invoiceRepository;
    private final ComplaintRepository complaintRepository;
    private final UserRepository userRepository;
    private final ActivityLogService activityLogService;
    private final ApplicationEventPublisher eventPublisher;

    // --- Buildings ---

    @Transactional(readOnly = true)
    public List<BuildingDtos.BuildingResponse> getAllBuildings() {
        return buildingRepository.findAllByOrderByCodeAsc().stream()
                .map(this::toBuildingDto)
                .toList();
    }

    @Transactional
    public BuildingDtos.BuildingResponse createBuilding(BuildingDtos.BuildingRequest req) {
        String code = req.getCode().trim().toUpperCase();
        if (buildingRepository.existsByCodeIgnoreCase(code)) {
            throw new ConflictException("Mã tòa nhà " + code + " đã tồn tại");
        }
        Building building = Building.builder()
                .code(code)
                .name(req.getName().trim())
                .address(req.getAddress())
                .description(req.getDescription())
                .status(req.getStatus() != null && !req.getStatus().isBlank() ? req.getStatus().trim() : "ACTIVE")
                .build();
        building = buildingRepository.save(building);
        activityLogService.log(SecurityUtils.getCurrentUserId(), SecurityUtils.getCurrentUser().getUsername(),
                "CREATE_BUILDING", "BUILDING", building.getId(), "Tạo tòa nhà " + code);
        eventPublisher.publishEvent(new SyncChangeEvent("BUILDINGS", building.getId(), "UPSERT"));
        return toBuildingDto(building);
    }

    @Transactional
    public BuildingDtos.BuildingResponse updateBuilding(Long id, BuildingDtos.BuildingRequest req) {
        Building building = buildingRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tòa nhà"));
        String code = req.getCode().trim().toUpperCase();
        if (!building.getCode().equalsIgnoreCase(code)) {
            if (buildingRepository.existsByCodeIgnoreCase(code)) {
                throw new ConflictException("Mã tòa nhà " + code + " đã tồn tại");
            }
            if (!floorRepository.findByBuildingIdOrderByFloorNumberAsc(id).isEmpty()) {
                throw new BusinessException("Không thể đổi mã tòa nhà khi đã có tầng hoặc căn hộ trực thuộc");
            }
            building.setCode(code);
        }
        building.setName(req.getName().trim());
        building.setAddress(req.getAddress());
        building.setDescription(req.getDescription());
        if (req.getStatus() != null && !req.getStatus().isBlank()) {
            building.setStatus(req.getStatus().trim());
        }
        Building saved = buildingRepository.save(building);
        eventPublisher.publishEvent(new SyncChangeEvent("BUILDINGS", saved.getId(), "UPSERT"));
        return toBuildingDto(saved);
    }

    @Transactional
    public void deleteBuilding(Long id) {
        Building building = buildingRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tòa nhà"));
        if (!floorRepository.findByBuildingIdOrderByFloorNumberAsc(id).isEmpty()) {
            throw new BusinessException("Không thể xóa tòa nhà đang có tầng hoặc căn hộ trực thuộc");
        }
        buildingRepository.delete(building);
        activityLogService.log(SecurityUtils.getCurrentUserId(), SecurityUtils.getCurrentUser().getUsername(),
                "DELETE_BUILDING", "BUILDING", id, "Xóa tòa nhà " + building.getCode());
    }

    // --- Floors ---

    @Transactional(readOnly = true)
    public List<BuildingDtos.FloorResponse> getAllFloors() {
        return getAllFloors(null);
    }

    @Transactional(readOnly = true)
    public List<BuildingDtos.FloorResponse> getAllFloors(Long buildingId) {
        List<Floor> floors = buildingId != null
                ? floorRepository.findByBuildingIdOrderByFloorNumberAsc(buildingId)
                : floorRepository.findAllByOrderByFloorNumberAsc();
        return floors.stream()
                .map(this::toFloorDto)
                .toList();
    }

    @Transactional
    public BuildingDtos.FloorResponse createFloor(BuildingDtos.FloorRequest req) {
        Building building = resolveBuilding(req.getBuildingId());
        if (floorRepository.existsByBuildingIdAndFloorNumber(building.getId(), req.getFloorNumber())) {
            throw new ConflictException("Tầng " + req.getFloorNumber() + " đã tồn tại trong " + building.getName());
        }
        FloorZoneType zoneType = resolveAndValidateFloorZone(req.getFloorNumber(), req.getZoneType());
        Floor floor = Floor.builder()
                .building(building)
                .floorNumber(req.getFloorNumber())
                .name(req.getName().trim())
                .description(req.getDescription())
                .zoneType(zoneType)
                .status(req.getStatus() != null && !req.getStatus().isBlank() ? req.getStatus().trim() : "ACTIVE")
                .build();
        floor = floorRepository.save(floor);
        eventPublisher.publishEvent(new SyncChangeEvent("FLOORS", floor.getId(), "UPSERT"));
        return toFloorDto(floor);
    }

    @Transactional
    public BuildingDtos.FloorResponse updateFloor(Long id, BuildingDtos.FloorRequest req) {
        Floor floor = floorRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tầng"));
        Building building = req.getBuildingId() != null
                ? resolveBuilding(req.getBuildingId())
                : (floor.getBuilding() != null ? floor.getBuilding() : ensureDefaultBuilding());
        boolean changedLocation = !floor.getFloorNumber().equals(req.getFloorNumber())
                || floor.getBuilding() == null
                || !floor.getBuilding().getId().equals(building.getId());
        if (changedLocation && floorRepository.existsByBuildingIdAndFloorNumber(building.getId(), req.getFloorNumber())) {
            throw new ConflictException("Tầng " + req.getFloorNumber() + " đã tồn tại trong " + building.getName());
        }
        FloorZoneType zoneType = resolveAndValidateFloorZone(req.getFloorNumber(), req.getZoneType());
        long aptCount = apartmentRepository.countByFloorIdAndDeletedAtIsNull(id);
        if (changedLocation && aptCount > 0) {
            throw new BusinessException("Không thể thay đổi tòa nhà hoặc số tầng khi tầng đã có căn hộ");
        }
        if (!zoneType.allowsResidentialApartments() && aptCount > 0) {
            throw new BusinessException("Không thể chuyển tầng đang có căn hộ cư dân sang khu thương mại");
        }
        floor.setBuilding(building);
        floor.setFloorNumber(req.getFloorNumber());
        floor.setName(req.getName().trim());
        floor.setDescription(req.getDescription());
        floor.setZoneType(zoneType);
        if (req.getStatus() != null && !req.getStatus().isBlank()) {
            floor.setStatus(req.getStatus().trim());
        }
        Floor saved = floorRepository.save(floor);
        eventPublisher.publishEvent(new SyncChangeEvent("FLOORS", saved.getId(), "UPSERT"));
        return toFloorDto(saved);
    }

    @Transactional
    public void deleteFloor(Long id) {
        Floor floor = floorRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tầng"));
        if (apartmentRepository.countByFloorIdAndDeletedAtIsNull(id) > 0) {
            throw new BusinessException("Không thể xóa tầng đang có căn hộ trực thuộc");
        }
        floorRepository.delete(floor);
        activityLogService.log(SecurityUtils.getCurrentUserId(), SecurityUtils.getCurrentUser().getUsername(),
                "DELETE_FLOOR", "FLOOR", id, "Xóa tầng " + floor.getName());
    }

    @Transactional(readOnly = true)
    public List<BuildingDtos.ApartmentResponse> getApartmentsByFloor(Long floorId) {
        if (!floorRepository.existsById(floorId)) {
            throw new ResourceNotFoundException("Không tìm thấy tầng");
        }
        return apartmentRepository.findByFloorIdAndDeletedAtIsNullOrderByApartmentCodeAsc(floorId).stream()
                .map(a -> toApartmentDto(a, false))
                .toList();
    }

    // --- Apartments ---

    @Transactional(readOnly = true)
    public PageResponse<BuildingDtos.ApartmentResponse> searchApartments(String keyword,
                                                                       Long buildingId,
                                                                       Long floorId,
                                                                       Integer floorNumber,
                                                                       ApartmentStatus status,
                                                                       Pageable pageable) {
        String kw = (keyword == null || keyword.isBlank()) ? null : keyword.trim();
        Page<Apartment> page = apartmentRepository.searchApartments(kw, buildingId, floorId, floorNumber, status, pageable);
        return PageResponse.from(page, a -> toApartmentDto(a, false));
    }

    @Transactional(readOnly = true)
    public BuildingDtos.ApartmentResponse getApartmentById(Long id) {
        Apartment apartment = apartmentRepository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy căn hộ"));
        if (SecurityUtils.hasRole(RoleCode.RESIDENT) && !SecurityUtils.hasAnyRole(RoleCode.ADMIN, RoleCode.MANAGER, RoleCode.ACCOUNTANT)) {
            requireResidentApartmentAccess(SecurityUtils.getCurrentUserId(), id);
        }
        return toApartmentDto(apartment, true);
    }

    @Transactional
    public BuildingDtos.ApartmentResponse createApartment(BuildingDtos.ApartmentRequest req) {
        ResolvedApartmentLocation loc = resolveApartmentLocation(req);
        if (apartmentRepository.existsByBuildingIdAndFloorNumberAndApartmentNumberAndDeletedAtIsNull(
                loc.building().getId(), loc.floorNumber(), loc.apartmentNumber())) {
            throw new ConflictException("Căn hộ số " + loc.apartmentNumber() + " tại tầng "
                    + loc.floorNumber() + " (" + loc.building().getName() + ") đã tồn tại");
        }
        if (apartmentRepository.existsByApartmentCodeAndDeletedAtIsNull(loc.apartmentCode())) {
            throw new ConflictException("Mã căn hộ " + loc.apartmentCode() + " đã tồn tại");
        }
        Apartment apartment = Apartment.builder()
                .building(loc.building())
                .floor(loc.floor())
                .floorNumber(loc.floorNumber())
                .apartmentNumber(loc.apartmentNumber())
                .apartmentCode(loc.apartmentCode())
                .area(req.getArea())
                .roomCount(req.getRoomCount())
                .status(req.getStatus() != null ? req.getStatus() : ApartmentStatus.EMPTY)
                .note(req.getNote())
                .build();
        apartment = apartmentRepository.save(apartment);
        activityLogService.log(SecurityUtils.getCurrentUserId(), SecurityUtils.getCurrentUser().getUsername(),
                "CREATE_APARTMENT", "APARTMENT", apartment.getId(), "Tạo căn hộ " + loc.apartmentCode());
        eventPublisher.publishEvent(new SyncChangeEvent("APARTMENTS", apartment.getId(), "UPSERT"));
        return toApartmentDto(apartment, false);
    }

    @Transactional
    public BuildingDtos.ApartmentResponse updateApartment(Long id, BuildingDtos.ApartmentRequest req) {
        Apartment apartment = apartmentRepository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy căn hộ"));
        String previousCode = apartment.getApartmentCode();
        ResolvedApartmentLocation loc = resolveApartmentLocation(req);

        boolean locationChanged = !apartment.getBuilding().getId().equals(loc.building().getId())
                || !apartment.getFloorNumber().equals(loc.floorNumber())
                || !apartment.getApartmentNumber().equalsIgnoreCase(loc.apartmentNumber())
                || !previousCode.equalsIgnoreCase(loc.apartmentCode());

        if (locationChanged && hasApartmentUsageHistory(id)) {
            throw new BusinessException("Căn hộ " + previousCode
                    + " đã có dữ liệu liên kết (cư dân, chủ sở hữu, yêu cầu, phương tiện, hóa đơn hoặc phản ánh), "
                    + "không được phép thay đổi Tòa nhà / Tầng / Số căn hộ / Mã căn hộ");
        }

        if (locationChanged) {
            if (apartmentRepository.existsByBuildingIdAndFloorNumberAndApartmentNumberAndIdNotAndDeletedAtIsNull(
                    loc.building().getId(), loc.floorNumber(), loc.apartmentNumber(), id)) {
                throw new ConflictException("Căn hộ số " + loc.apartmentNumber() + " tại tầng "
                        + loc.floorNumber() + " (" + loc.building().getName() + ") đã tồn tại");
            }
            if (!previousCode.equalsIgnoreCase(loc.apartmentCode())
                    && apartmentRepository.existsByApartmentCodeAndIdNotAndDeletedAtIsNull(loc.apartmentCode(), id)) {
                throw new ConflictException("Mã căn hộ " + loc.apartmentCode() + " đã tồn tại");
            }
            apartment.setBuilding(loc.building());
            apartment.setFloor(loc.floor());
            apartment.setFloorNumber(loc.floorNumber());
            apartment.setApartmentNumber(loc.apartmentNumber());
            apartment.setApartmentCode(loc.apartmentCode());
        }

        apartment.setArea(req.getArea());
        apartment.setRoomCount(req.getRoomCount());
        if (req.getStatus() != null) {
            apartment.setStatus(req.getStatus());
        }
        apartment.setNote(req.getNote());
        apartment = apartmentRepository.save(apartment);
        activityLogService.log(SecurityUtils.getCurrentUserId(), SecurityUtils.getCurrentUser().getUsername(),
                "UPDATE_APARTMENT", "APARTMENT", apartment.getId(),
                "Cập nhật căn hộ " + previousCode + " -> " + apartment.getApartmentCode());
        eventPublisher.publishEvent(new SyncChangeEvent("APARTMENTS", apartment.getId(), "UPSERT"));
        return toApartmentDto(apartment, false);
    }

    @Transactional
    public void deleteApartment(Long id) {
        Apartment apartment = apartmentRepository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy căn hộ"));
        if (apartmentResidentRepository.existsByApartmentIdAndActiveTrue(id)) {
            throw new BusinessException("Không thể xóa căn hộ đang có cư dân sinh sống");
        }
        if (apartmentOwnerRepository.existsByApartmentIdAndActiveTrue(id)) {
            throw new BusinessException("Không thể xóa căn hộ đang có chủ sở hữu được xác minh");
        }
        if (residencyRequestRepository.existsByApartmentIdAndStatus(id, ResidencyRequestStatus.PENDING)
                || residencyRequestRepository.existsByApartmentIdAndStatus(id, ResidencyRequestStatus.NEED_MORE_INFO)) {
            throw new BusinessException("Không thể xóa căn hộ đang có yêu cầu liên kết chờ xử lý");
        }
        if (vehicleRepository.existsByApartmentId(id)
                || invoiceRepository.existsByApartmentId(id)
                || complaintRepository.existsByApartmentId(id)) {
            throw new BusinessException("Không thể xóa căn hộ đã phát sinh dữ liệu phương tiện, hóa đơn hoặc phản ánh");
        }
        apartment.setDeletedAt(LocalDateTime.now());
        apartmentRepository.save(apartment);
    }

    // --- Residents & Residency History ---

    @Transactional(readOnly = true)
    public PageResponse<BuildingDtos.ResidentResponse> searchResidents(String keyword, String status, Pageable pageable) {
        String kw = (keyword == null || keyword.isBlank()) ? null : keyword.trim();
        String st = (status == null || status.isBlank()) ? null : status.trim();
        Page<Resident> page = residentRepository.searchResidents(kw, st, pageable);
        return PageResponse.from(page, r -> toResidentDto(r, true));
    }

    @Transactional(readOnly = true)
    public BuildingDtos.ResidentResponse getResidentById(Long id) {
        Resident resident = residentRepository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy cư dân"));
        if (SecurityUtils.hasRole(RoleCode.RESIDENT) && !SecurityUtils.hasAnyRole(RoleCode.ADMIN, RoleCode.MANAGER)) {
            if (resident.getUser() == null || !resident.getUser().getId().equals(SecurityUtils.getCurrentUserId())) {
                throw new ForbiddenException("Bạn không có quyền xem thông tin cư dân khác");
            }
        }
        return toResidentDto(resident, true);
    }

    @Transactional
    public BuildingDtos.ResidentResponse createResident(BuildingDtos.ResidentRequest req) {
        String idCard = (req.getIdCardNumber() != null && !req.getIdCardNumber().isBlank())
                ? req.getIdCardNumber().trim()
                : null;
        if (idCard != null && residentRepository.existsByIdCardNumberAndDeletedAtIsNull(idCard)) {
            throw new ConflictException("Số CCCD/CMND đã tồn tại trong hệ thống");
        }
        User linkedUser = resolveLinkedUser(req.getUserId(), null);
        Resident resident = Resident.builder()
                .user(linkedUser)
                .fullName(req.getFullName().trim())
                .idCardNumber(idCard)
                .dateOfBirth(req.getDateOfBirth())
                .gender(req.getGender())
                .phone(req.getPhone().trim())
                .email(req.getEmail() != null ? req.getEmail().trim() : null)
                .hometown(req.getHometown())
                .status(req.getStatus() != null && !req.getStatus().isBlank() ? req.getStatus().trim() : "ACTIVE")
                .build();
        resident = residentRepository.save(resident);
        activityLogService.log(SecurityUtils.getCurrentUserId(), SecurityUtils.getCurrentUser().getUsername(),
                "CREATE_RESIDENT", "RESIDENT", resident.getId(), "Thêm cư dân " + resident.getFullName());
        eventPublisher.publishEvent(new SyncChangeEvent("RESIDENTS", resident.getId(), "UPSERT"));
        return toResidentDto(resident, false);
    }

    @Transactional
    public BuildingDtos.ResidentResponse updateResident(Long id, BuildingDtos.ResidentRequest req) {
        Resident resident = residentRepository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy cư dân"));
        String idCard = (req.getIdCardNumber() != null && !req.getIdCardNumber().isBlank())
                ? req.getIdCardNumber().trim()
                : null;
        if (idCard != null
                && (resident.getIdCardNumber() == null || !resident.getIdCardNumber().equalsIgnoreCase(idCard))
                && residentRepository.existsByIdCardNumberAndDeletedAtIsNull(idCard)) {
            throw new ConflictException("Số CCCD/CMND đã tồn tại trong hệ thống");
        }
        User linkedUser = resolveLinkedUser(req.getUserId(), resident.getId());
        resident.setUser(linkedUser);
        resident.setFullName(req.getFullName().trim());
        resident.setIdCardNumber(idCard);
        resident.setDateOfBirth(req.getDateOfBirth());
        resident.setGender(req.getGender());
        resident.setPhone(req.getPhone().trim());
        resident.setEmail(req.getEmail() != null ? req.getEmail().trim() : null);
        resident.setHometown(req.getHometown());
        if (req.getStatus() != null && !req.getStatus().isBlank()) {
            resident.setStatus(req.getStatus().trim());
        }
        resident = residentRepository.save(resident);
        eventPublisher.publishEvent(new SyncChangeEvent("RESIDENTS", resident.getId(), "UPSERT"));
        return toResidentDto(resident, true);
    }

    @Transactional
    public BuildingDtos.ResidencyItemDto assignResidentToApartment(BuildingDtos.AssignResidentRequest req) {
        Apartment apartment = apartmentRepository.findByIdAndDeletedAtIsNull(req.getApartmentId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy căn hộ"));
        Resident resident = residentRepository.findByIdAndDeletedAtIsNull(req.getResidentId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy cư dân"));

        if (apartmentResidentRepository.existsByApartmentIdAndResidentIdAndActiveTrue(apartment.getId(), resident.getId())) {
            throw new ConflictException("Cư dân hiện đang cư trú tại căn hộ này");
        }

        User actor = userRepository.findById(SecurityUtils.getCurrentUserId()).orElse(null);

        ApartmentResident link = ApartmentResident.builder()
                .apartment(apartment)
                .resident(resident)
                .relationshipType(req.getRelationshipType())
                .startDate(req.getStartDate())
                .primaryResident(req.isPrimaryResident())
                .active(true)
                .note(req.getNote())
                .build();
        link = apartmentResidentRepository.save(link);

        if (req.getRelationshipType() == RelationshipType.OWNER
                && !apartmentOwnerRepository.existsByApartmentIdAndResidentIdAndActiveTrue(apartment.getId(), resident.getId())) {
            boolean hasExistingOwner = apartmentOwnerRepository.existsByApartmentIdAndActiveTrue(apartment.getId());
            OwnershipType ownershipType = hasExistingOwner ? OwnershipType.CO_OWNER : OwnershipType.SOLE;
            BigDecimal percentage = hasExistingOwner ? BigDecimal.ZERO : new BigDecimal("100.00");
            ApartmentOwner owner = ApartmentOwner.builder()
                    .apartment(apartment)
                    .resident(resident)
                    .ownershipType(ownershipType)
                    .ownershipPercentage(percentage)
                    .startDate(req.getStartDate())
                    .active(true)
                    .note(req.getNote())
                    .approvedBy(actor)
                    .approvedAt(LocalDateTime.now())
                    .build();
            apartmentOwnerRepository.save(owner);

            residencyRelationshipLogRepository.save(ResidencyRelationshipLog.builder()
                    .apartment(apartment)
                    .resident(resident)
                    .relationCategory("OWNERSHIP")
                    .action("ASSIGNED_BY_STAFF")
                    .toStatus("ACTIVE")
                    .actorUser(actor)
                    .details("Ghi nhận chủ sở hữu " + resident.getFullName() + " cho căn hộ " + apartment.getApartmentCode())
                    .build());
        }

        residencyRelationshipLogRepository.save(ResidencyRelationshipLog.builder()
                .apartment(apartment)
                .resident(resident)
                .relationCategory("RESIDENCY")
                .action("ASSIGNED_BY_STAFF")
                .toStatus("ACTIVE")
                .actorUser(actor)
                .details("Gán cư dân " + resident.getFullName() + " (" + req.getRelationshipType().name()
                        + ") vào căn hộ " + apartment.getApartmentCode())
                .build());

        if (apartment.getStatus() == ApartmentStatus.EMPTY) {
            apartment.setStatus(ApartmentStatus.OCCUPIED);
            apartmentRepository.save(apartment);
        }

        activityLogService.log(SecurityUtils.getCurrentUserId(), SecurityUtils.getCurrentUser().getUsername(),
                "ASSIGN_RESIDENT", "APARTMENT", apartment.getId(),
                "Gán cư dân " + resident.getFullName() + " vào căn hộ " + apartment.getApartmentCode());
        eventPublisher.publishEvent(new SyncChangeEvent("APARTMENT_RELATIONSHIPS", link.getId(), "UPSERT"));
        eventPublisher.publishEvent(new SyncChangeEvent("APARTMENTS", apartment.getId(), "UPSERT"));
        if (resident.getUser() != null) {
            eventPublisher.publishEvent(new ChatMembershipSyncEvent(resident.getUser().getId()));
        }
        return toResidencyDto(link);
    }

    @Transactional
    public BuildingDtos.ResidencyItemDto endResidency(Long residencyId, BuildingDtos.EndResidencyRequest req) {
        ApartmentResident link = apartmentResidentRepository.findById(residencyId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bản ghi cư trú"));
        if (!link.isActive()) {
            throw new BusinessException("Quan hệ cư trú này đã kết thúc trước đó");
        }
        if (req.getEndDate().isBefore(link.getStartDate())) {
            throw new BusinessException("Ngày kết thúc không thể trước ngày bắt đầu cư trú");
        }
        link.setActive(false);
        link.setStatus(ResidencyStatus.ENDED);
        link.setEndDate(req.getEndDate());
        if (req.getNote() != null && !req.getNote().isBlank()) {
            link.setNote(req.getNote());
        }
        link = apartmentResidentRepository.save(link);

        refreshApartmentOccupancy(link.getApartment());
        deactivateResidentVehiclesIfNoActiveRelation(link.getApartment(), link.getResident(),
                "Tự động ngừng đăng ký xe do kết thúc cư trú tại " + link.getApartment().getApartmentCode());
        eventPublisher.publishEvent(new SyncChangeEvent("APARTMENT_RELATIONSHIPS", link.getId(), "UPSERT"));
        eventPublisher.publishEvent(new SyncChangeEvent("APARTMENTS", link.getApartment().getId(), "UPSERT"));
        if (link.getResident().getUser() != null) {
            eventPublisher.publishEvent(new ChatMembershipSyncEvent(link.getResident().getUser().getId()));
        }
        return toResidencyDto(link);
    }

    @Transactional
    public BuildingDtos.ResidencyItemDto moveApartment(Long residencyId, BuildingDtos.MoveApartmentRequest req) {
        ApartmentResident currentLink = apartmentResidentRepository.findById(residencyId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy bản ghi cư trú"));
        if (!currentLink.isActive()) {
            throw new BusinessException("Bản ghi cư trú hiện tại đã kết thúc");
        }
        if (currentLink.getApartment().getId().equals(req.getNewApartmentId())) {
            throw new BusinessException("Căn hộ mới phải khác căn hộ hiện tại");
        }
        if (req.getMoveDate().isBefore(currentLink.getStartDate())) {
            throw new BusinessException("Ngày chuyển căn hộ không hợp lệ");
        }

        Apartment newApartment = apartmentRepository.findByIdAndDeletedAtIsNull(req.getNewApartmentId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy căn hộ mới"));

        currentLink.setActive(false);
        currentLink.setStatus(ResidencyStatus.ENDED);
        currentLink.setEndDate(req.getMoveDate());
        currentLink.setNote("Chuyển sang căn hộ " + newApartment.getApartmentCode());
        apartmentResidentRepository.save(currentLink);
        refreshApartmentOccupancy(currentLink.getApartment());
        deactivateResidentVehiclesIfNoActiveRelation(currentLink.getApartment(), currentLink.getResident(),
                "Tự động ngừng đăng ký xe do chuyển khỏi căn hộ " + currentLink.getApartment().getApartmentCode());

        ApartmentResident newLink = ApartmentResident.builder()
                .apartment(newApartment)
                .resident(currentLink.getResident())
                .relationshipType(req.getRelationshipType())
                .startDate(req.getMoveDate())
                .primaryResident(req.isPrimaryResident())
                .active(true)
                .note(req.getNote() != null ? req.getNote() : "Chuyển từ căn hộ " + currentLink.getApartment().getApartmentCode())
                .build();
        newLink = apartmentResidentRepository.save(newLink);

        if (newApartment.getStatus() == ApartmentStatus.EMPTY) {
            newApartment.setStatus(ApartmentStatus.OCCUPIED);
            apartmentRepository.save(newApartment);
        }
        if (currentLink.getResident().getUser() != null) {
            eventPublisher.publishEvent(new ChatMembershipSyncEvent(currentLink.getResident().getUser().getId()));
        }
        return toResidencyDto(newLink);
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

    // --- Resident Access Helpers (Shared across services) ---

    @Transactional(readOnly = true)
    public Optional<Resident> findResidentByUserId(Long userId) {
        return residentRepository.findByUserIdAndDeletedAtIsNull(userId);
    }

    @Transactional(readOnly = true)
    public Resident getResidentByUserIdOrThrow(Long userId) {
        return residentRepository.findByUserIdAndDeletedAtIsNull(userId)
                .orElseThrow(() -> new ForbiddenException("Tài khoản chưa được liên kết với hồ sơ cư dân"));
    }

    @Transactional(readOnly = true)
    public List<Long> getResidentActiveApartmentIds(Long userId) {
        return findResidentByUserId(userId)
                .map(resident -> {
                    Set<Long> ids = new LinkedHashSet<>();
                    apartmentOwnerRepository.findByResidentIdAndActiveTrue(resident.getId())
                            .forEach(ao -> ids.add(ao.getApartment().getId()));
                    apartmentResidentRepository.findByResidentIdAndActiveTrue(resident.getId())
                            .forEach(ar -> ids.add(ar.getApartment().getId()));
                    return List.copyOf(ids);
                })
                .orElse(List.of());
    }

    @Transactional(readOnly = true)
    public void requireResidentApartmentAccess(Long userId, Long apartmentId) {
        Resident resident = getResidentByUserIdOrThrow(userId);
        boolean hasResidency = apartmentResidentRepository
                .existsByApartmentIdAndResidentIdAndActiveTrue(apartmentId, resident.getId());
        boolean hasOwnership = apartmentOwnerRepository
                .existsByApartmentIdAndResidentIdAndActiveTrue(apartmentId, resident.getId());
        if (!hasResidency && !hasOwnership) {
            throw new ForbiddenException("Bạn không có quyền truy cập dữ liệu của căn hộ khác");
        }
    }

    @Transactional(readOnly = true)
    public List<BuildingDtos.ApartmentResponse> getMyApartments() {
        return findResidentByUserId(SecurityUtils.getCurrentUserId())
                .map(resident -> {
                    java.util.Map<Long, Apartment> map = new java.util.LinkedHashMap<>();
                    apartmentOwnerRepository.findHistoryByResidentId(resident.getId()).stream()
                            .filter(ao -> ao.isActive() && ao.getApartment() != null && ao.getApartment().getDeletedAt() == null)
                            .forEach(ao -> map.putIfAbsent(ao.getApartment().getId(), ao.getApartment()));
                    apartmentResidentRepository.findHistoryByResidentId(resident.getId()).stream()
                            .filter(ar -> ar.isActive() && ar.getApartment() != null && ar.getApartment().getDeletedAt() == null)
                            .forEach(ar -> map.putIfAbsent(ar.getApartment().getId(), ar.getApartment()));
                    return map.values().stream()
                            .map(apt -> toApartmentDto(apt, true))
                            .toList();
                })
                .orElse(List.of());
    }

    @Transactional(readOnly = true)
    public BuildingDtos.ResidentResponse getMyResidentProfile() {
        return findResidentByUserId(SecurityUtils.getCurrentUserId())
                .map(resident -> toResidentDto(resident, true))
                .orElse(null);
    }

    private void refreshApartmentOccupancy(Apartment apartment) {
        if (apartment.getStatus() == ApartmentStatus.MAINTENANCE) {
            return;
        }
        boolean hasResidents = apartmentResidentRepository.existsByApartmentIdAndActiveTrue(apartment.getId());
        apartment.setStatus(hasResidents ? ApartmentStatus.OCCUPIED : ApartmentStatus.EMPTY);
        apartmentRepository.save(apartment);
    }

    private User resolveLinkedUser(Long userId, Long currentResidentId) {
        if (userId == null) {
            return null;
        }
        User user = userRepository.findByIdWithRoles(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tài khoản liên kết"));
        residentRepository.findByUserIdAndDeletedAtIsNull(userId).ifPresent(existing -> {
            if (currentResidentId == null || !existing.getId().equals(currentResidentId)) {
                throw new ConflictException("Tài khoản này đã được liên kết với cư dân khác");
            }
        });
        return user;
    }

    private Building resolveBuilding(Long buildingId) {
        if (buildingId != null) {
            return buildingRepository.findById(buildingId)
                    .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tòa nhà"));
        }
        return ensureDefaultBuilding();
    }

    private Building ensureDefaultBuilding() {
        return buildingRepository.findByCodeIgnoreCase("A")
                .orElseGet(() -> buildingRepository.findAllByOrderByCodeAsc().stream().findFirst()
                        .orElseGet(() -> buildingRepository.save(Building.builder()
                                .code("A")
                                .name("Tòa A")
                                .description("Tòa nhà mặc định")
                                .status("ACTIVE")
                                .build())));
    }

    private ResolvedApartmentLocation resolveApartmentLocation(BuildingDtos.ApartmentRequest req) {
        Floor floor = null;
        Building building;
        Integer floorNumber;

        if (req.getFloorId() != null) {
            floor = floorRepository.findById(req.getFloorId())
                    .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tầng"));
            if (req.getBuildingId() != null) {
                building = resolveBuilding(req.getBuildingId());
                if (floor.getBuilding() != null && !floor.getBuilding().getId().equals(building.getId())) {
                    throw new BusinessException("Tầng đã chọn không thuộc tòa nhà " + building.getName());
                }
            } else {
                building = floor.getBuilding() != null ? floor.getBuilding() : ensureDefaultBuilding();
            }
            if (req.getFloorNumber() != null && !req.getFloorNumber().equals(floor.getFloorNumber())) {
                throw new BusinessException("Số tầng không khớp với tầng đã chọn");
            }
            floorNumber = floor.getFloorNumber();
        } else {
            building = resolveBuilding(req.getBuildingId());
            if (req.getFloorNumber() == null) {
                throw new BusinessException("Vui lòng chọn tầng hoặc nhập số tầng");
            }
            floorNumber = req.getFloorNumber();
            floor = floorRepository.findByBuildingIdAndFloorNumber(building.getId(), floorNumber)
                    .orElseGet(() -> floorRepository.save(Floor.builder()
                            .building(building)
                            .floorNumber(floorNumber)
                            .name("Tầng " + floorNumber)
                            .status("ACTIVE")
                            .build()));
        }

        FloorZoneType effectiveZone = floor.getZoneType() != null
                ? floor.getZoneType()
                : FloorZoneType.defaultZoneForFloor(floorNumber);
        if (!effectiveZone.allowsResidentialApartments() || floorNumber < FloorZoneType.MIN_RESIDENTIAL_FLOOR) {
            throw new BusinessException("Tầng " + floorNumber
                    + " thuộc khu thương mại và giải trí (tầng 1–4), không thể tạo căn hộ cư dân. Chỉ được tạo căn hộ từ tầng "
                    + FloorZoneType.MIN_RESIDENTIAL_FLOOR + " trở lên.");
        }

        String normalizedNumber = normalizeApartmentNumber(req.getApartmentNumber());
        String generatedCode = generateApartmentCode(building.getCode(), floorNumber, normalizedNumber);
        return new ResolvedApartmentLocation(building, floor, floorNumber, normalizedNumber, generatedCode);
    }

    private FloorZoneType resolveAndValidateFloorZone(int floorNumber, FloorZoneType requestedZone) {
        FloorZoneType expectedZone = FloorZoneType.defaultZoneForFloor(floorNumber);
        if (requestedZone == null) {
            return expectedZone;
        }
        if (requestedZone != expectedZone) {
            if (floorNumber < FloorZoneType.MIN_RESIDENTIAL_FLOOR) {
                throw new BusinessException("Tầng 1 đến tầng 4 thuộc khu thương mại và giải trí (COMMERCIAL), không thể đặt là khu căn hộ cư dân");
            }
            throw new BusinessException("Từ tầng " + FloorZoneType.MIN_RESIDENTIAL_FLOOR
                    + " trở lên thuộc khu căn hộ cư dân (RESIDENTIAL), không thể đặt là khu thương mại");
        }
        return expectedZone;
    }

    public static String normalizeApartmentNumber(String rawNumber) {
        if (rawNumber == null || rawNumber.isBlank()) {
            throw new BusinessException("Số căn hộ không được để trống");
        }
        String trimmed = rawNumber.trim().toUpperCase();
        if (trimmed.matches("^\\d+$")) {
            int parsed = Integer.parseInt(trimmed);
            if (parsed <= 0) {
                throw new BusinessException("Số căn hộ phải lớn hơn 0");
            }
            return parsed < 10 ? "0" + parsed : String.valueOf(parsed);
        }
        return trimmed;
    }

    public static String generateApartmentCode(String buildingCode, int floorNumber, String normalizedApartmentNumber) {
        String bCode = buildingCode.trim().toUpperCase();
        String floorPart = floorNumber < 10 ? "0" + floorNumber : String.valueOf(floorNumber);
        return bCode + floorPart + normalizedApartmentNumber;
    }

    private boolean hasApartmentUsageHistory(Long apartmentId) {
        return apartmentOwnerRepository.existsByApartmentId(apartmentId)
                || apartmentResidentRepository.existsByApartmentId(apartmentId)
                || residencyRequestRepository.existsByApartmentId(apartmentId)
                || vehicleRepository.existsByApartmentId(apartmentId)
                || invoiceRepository.existsByApartmentId(apartmentId)
                || complaintRepository.existsByApartmentId(apartmentId);
    }

    private record ResolvedApartmentLocation(
            Building building,
            Floor floor,
            Integer floorNumber,
            String apartmentNumber,
            String apartmentCode) {}

    private BuildingDtos.BuildingResponse toBuildingDto(Building b) {
        List<Floor> floors = floorRepository.findByBuildingIdOrderByFloorNumberAsc(b.getId());
        long aptCount = floors.stream()
                .filter(f -> FloorZoneType.defaultZoneForFloor(f.getFloorNumber()).allowsResidentialApartments())
                .mapToLong(f -> apartmentRepository.countByFloorIdAndDeletedAtIsNull(f.getId()))
                .sum();
        return BuildingDtos.BuildingResponse.builder()
                .id(b.getId())
                .code(b.getCode())
                .name(b.getName())
                .address(b.getAddress())
                .description(b.getDescription())
                .status(b.getStatus())
                .floorCount(floors.size())
                .apartmentCount(aptCount)
                .build();
    }

    private BuildingDtos.FloorResponse toFloorDto(Floor floor) {
        Building b = floor.getBuilding();
        FloorZoneType zoneType = FloorZoneType.defaultZoneForFloor(floor.getFloorNumber());
        long aptCount = zoneType.allowsResidentialApartments()
                ? apartmentRepository.countByFloorIdAndDeletedAtIsNull(floor.getId())
                : 0L;
        return BuildingDtos.FloorResponse.builder()
                .id(floor.getId())
                .buildingId(b != null ? b.getId() : null)
                .buildingCode(b != null ? b.getCode() : null)
                .buildingName(b != null ? b.getName() : null)
                .floorNumber(floor.getFloorNumber())
                .name(floor.getName())
                .description(floor.getDescription())
                .zoneType(zoneType)
                .zoneLabel(zoneType.getLabel())
                .status(floor.getStatus())
                .apartmentCount(aptCount)
                .build();
    }

    private BuildingDtos.ApartmentResponse toApartmentDto(Apartment a, boolean includeDetails) {
        List<ApartmentResident> activeLinks = apartmentResidentRepository.findHistoryByApartmentId(a.getId());
        List<BuildingDtos.ResidencyItemDto> activeOnly = activeLinks.stream()
                .filter(ApartmentResident::isActive)
                .map(this::toResidencyDto)
                .toList();
        List<ApartmentOwner> ownerLinks = apartmentOwnerRepository.findHistoryByApartmentId(a.getId());
        List<ResidencyDtos.ApartmentOwnerDto> activeOwners = ownerLinks.stream()
                .filter(ApartmentOwner::isActive)
                .map(this::toOwnerDto)
                .toList();
        Building b = a.getBuilding() != null ? a.getBuilding() : a.getFloor().getBuilding();
        List<ResidencyDtos.ResidencyRequestResponse> pendingRequests = includeDetails
                ? residencyRequestRepository.findByApartmentIdAndStatusInWithDetails(
                                a.getId(),
                                List.of(ResidencyRequestStatus.PENDING, ResidencyRequestStatus.NEED_MORE_INFO))
                        .stream()
                        .map(rr -> ResidencyDtos.ResidencyRequestResponse.builder()
                                .id(rr.getId())
                                .residentId(rr.getResident().getId())
                                .residentName(rr.getResident().getFullName())
                                .residentPhone(rr.getResident().getPhone())
                                .apartmentId(a.getId())
                                .apartmentCode(a.getApartmentCode())
                                .buildingName(b != null ? b.getName() : null)
                                .floorNumber(a.getFloorNumber())
                                .floorName(a.getFloor().getName())
                                .requestType(rr.getRequestType())
                                .relationshipType(rr.getRelationshipType())
                                .status(rr.getStatus())
                                .channel(rr.getChannel())
                                .ownershipType(rr.getOwnershipType())
                                .ownershipPercentage(rr.getOwnershipPercentage())
                                .sponsorName(rr.getSponsorName())
                                .submittedAt(rr.getSubmittedAt())
                                .note(rr.getNote())
                                .build())
                        .toList()
                : List.of();
        List<ResidencyDtos.ResidencyRelationshipLogDto> logs = includeDetails
                ? residencyRelationshipLogRepository.findByApartmentIdWithDetails(a.getId()).stream()
                        .map(l -> ResidencyDtos.ResidencyRelationshipLogDto.builder()
                                .id(l.getId())
                                .apartmentId(a.getId())
                                .apartmentCode(a.getApartmentCode())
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
                                .build())
                        .toList()
                : List.of();

        return BuildingDtos.ApartmentResponse.builder()
                .id(a.getId())
                .buildingId(b != null ? b.getId() : null)
                .buildingCode(b != null ? b.getCode() : null)
                .buildingName(b != null ? b.getName() : null)
                .floorId(a.getFloor().getId())
                .floorNumber(a.getFloorNumber())
                .floorName(a.getFloor().getName())
                .apartmentNumber(a.getApartmentNumber())
                .apartmentCode(a.getApartmentCode())
                .area(a.getArea())
                .roomCount(a.getRoomCount())
                .status(a.getStatus())
                .note(a.getNote())
                .codeLocked(hasApartmentUsageHistory(a.getId()))
                .activeResidentCount(activeOnly.size())
                .activeOwnerCount(activeOwners.size())
                .activeResidents(includeDetails ? activeLinks.stream().map(this::toResidencyDto).toList() : activeOnly)
                .owners(includeDetails ? ownerLinks.stream().map(this::toOwnerDto).toList() : activeOwners)
                .pendingRequests(pendingRequests)
                .relationshipLogs(logs)
                .createdAt(a.getCreatedAt())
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

    private BuildingDtos.ResidentResponse toResidentDto(Resident r, boolean includeHistory) {
        List<BuildingDtos.ResidencyItemDto> residencies = includeHistory
                ? apartmentResidentRepository.findHistoryByResidentId(r.getId()).stream()
                        .map(this::toResidencyDto)
                        .toList()
                : List.of();
        List<ResidencyDtos.ApartmentOwnerDto> ownerships = includeHistory
                ? apartmentOwnerRepository.findHistoryByResidentId(r.getId()).stream()
                        .map(ao -> ResidencyDtos.ApartmentOwnerDto.builder()
                                .id(ao.getId())
                                .apartmentId(ao.getApartment().getId())
                                .apartmentCode(ao.getApartment().getApartmentCode())
                                .residentId(r.getId())
                                .residentName(r.getFullName())
                                .ownershipType(ao.getOwnershipType())
                                .ownershipPercentage(ao.getOwnershipPercentage())
                                .ownershipCertificateNo(ao.getOwnershipCertificateNo())
                                .startDate(ao.getStartDate())
                                .endDate(ao.getEndDate())
                                .verificationStatus(ao.getVerificationStatus())
                                .active(ao.isActive())
                                .note(ao.getNote())
                                .build())
                        .toList()
                : List.of();
        return BuildingDtos.ResidentResponse.builder()
                .id(r.getId())
                .userId(r.getUser() != null ? r.getUser().getId() : null)
                .username(r.getUser() != null ? r.getUser().getUsername() : null)
                .fullName(r.getFullName())
                .idCardNumber(r.getIdCardNumber())
                .dateOfBirth(r.getDateOfBirth())
                .gender(r.getGender())
                .phone(r.getPhone())
                .email(r.getEmail())
                .hometown(r.getHometown())
                .status(r.getStatus())
                .residencies(residencies)
                .ownerships(ownerships)
                .createdAt(r.getCreatedAt())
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
}
