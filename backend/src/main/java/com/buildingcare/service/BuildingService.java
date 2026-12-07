package com.buildingcare.service;

import com.buildingcare.common.PageResponse;
import com.buildingcare.dto.building.BuildingDtos;
import com.buildingcare.entity.*;
import com.buildingcare.entity.enums.ApartmentStatus;
import com.buildingcare.entity.enums.RoleCode;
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

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class BuildingService {

    private final FloorRepository floorRepository;
    private final ApartmentRepository apartmentRepository;
    private final ResidentRepository residentRepository;
    private final ApartmentResidentRepository apartmentResidentRepository;
    private final UserRepository userRepository;
    private final ActivityLogService activityLogService;

    // --- Floors ---

    @Transactional(readOnly = true)
    public List<BuildingDtos.FloorResponse> getAllFloors() {
        return floorRepository.findAllByOrderByFloorNumberAsc().stream()
                .map(this::toFloorDto)
                .toList();
    }

    @Transactional
    public BuildingDtos.FloorResponse createFloor(BuildingDtos.FloorRequest req) {
        if (floorRepository.existsByFloorNumber(req.getFloorNumber())) {
            throw new ConflictException("Số tầng " + req.getFloorNumber() + " đã tồn tại");
        }
        Floor floor = Floor.builder()
                .floorNumber(req.getFloorNumber())
                .name(req.getName().trim())
                .description(req.getDescription())
                .status(req.getStatus() != null && !req.getStatus().isBlank() ? req.getStatus().trim() : "ACTIVE")
                .build();
        floor = floorRepository.save(floor);
        return toFloorDto(floor);
    }

    @Transactional
    public BuildingDtos.FloorResponse updateFloor(Long id, BuildingDtos.FloorRequest req) {
        Floor floor = floorRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tầng"));
        if (!floor.getFloorNumber().equals(req.getFloorNumber())
                && floorRepository.existsByFloorNumber(req.getFloorNumber())) {
            throw new ConflictException("Số tầng " + req.getFloorNumber() + " đã tồn tại");
        }
        floor.setFloorNumber(req.getFloorNumber());
        floor.setName(req.getName().trim());
        floor.setDescription(req.getDescription());
        if (req.getStatus() != null && !req.getStatus().isBlank()) {
            floor.setStatus(req.getStatus().trim());
        }
        return toFloorDto(floorRepository.save(floor));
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
                                                                       Long floorId,
                                                                       ApartmentStatus status,
                                                                       Pageable pageable) {
        String kw = (keyword == null || keyword.isBlank()) ? null : keyword.trim();
        Page<Apartment> page = apartmentRepository.searchApartments(kw, floorId, status, pageable);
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
        String code = req.getApartmentCode().trim().toUpperCase();
        if (apartmentRepository.existsByApartmentCodeAndDeletedAtIsNull(code)) {
            throw new ConflictException("Mã căn hộ " + code + " đã tồn tại");
        }
        Floor floor = floorRepository.findById(req.getFloorId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tầng"));
        Apartment apartment = Apartment.builder()
                .floor(floor)
                .apartmentCode(code)
                .area(req.getArea())
                .roomCount(req.getRoomCount())
                .status(req.getStatus() != null ? req.getStatus() : ApartmentStatus.EMPTY)
                .note(req.getNote())
                .build();
        apartment = apartmentRepository.save(apartment);
        activityLogService.log(SecurityUtils.getCurrentUserId(), SecurityUtils.getCurrentUser().getUsername(),
                "CREATE_APARTMENT", "APARTMENT", apartment.getId(), "Tạo căn hộ " + code);
        return toApartmentDto(apartment, false);
    }

    @Transactional
    public BuildingDtos.ApartmentResponse updateApartment(Long id, BuildingDtos.ApartmentRequest req) {
        Apartment apartment = apartmentRepository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy căn hộ"));
        String code = req.getApartmentCode().trim().toUpperCase();
        if (!apartment.getApartmentCode().equalsIgnoreCase(code)
                && apartmentRepository.existsByApartmentCodeAndDeletedAtIsNull(code)) {
            throw new ConflictException("Mã căn hộ " + code + " đã tồn tại");
        }
        Floor floor = floorRepository.findById(req.getFloorId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tầng"));
        apartment.setFloor(floor);
        apartment.setApartmentCode(code);
        apartment.setArea(req.getArea());
        apartment.setRoomCount(req.getRoomCount());
        if (req.getStatus() != null) {
            apartment.setStatus(req.getStatus());
        }
        apartment.setNote(req.getNote());
        apartment = apartmentRepository.save(apartment);
        return toApartmentDto(apartment, false);
    }

    @Transactional
    public void deleteApartment(Long id) {
        Apartment apartment = apartmentRepository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy căn hộ"));
        if (apartmentResidentRepository.existsByApartmentIdAndActiveTrue(id)) {
            throw new BusinessException("Không thể xóa căn hộ đang có cư dân sinh sống");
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
        String idCard = req.getIdCardNumber().trim();
        if (residentRepository.existsByIdCardNumberAndDeletedAtIsNull(idCard)) {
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
        return toResidentDto(resident, false);
    }

    @Transactional
    public BuildingDtos.ResidentResponse updateResident(Long id, BuildingDtos.ResidentRequest req) {
        Resident resident = residentRepository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy cư dân"));
        String idCard = req.getIdCardNumber().trim();
        if (!resident.getIdCardNumber().equalsIgnoreCase(idCard)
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

        if (apartment.getStatus() == ApartmentStatus.EMPTY) {
            apartment.setStatus(ApartmentStatus.OCCUPIED);
            apartmentRepository.save(apartment);
        }

        activityLogService.log(SecurityUtils.getCurrentUserId(), SecurityUtils.getCurrentUser().getUsername(),
                "ASSIGN_RESIDENT", "APARTMENT", apartment.getId(),
                "Gán cư dân " + resident.getFullName() + " vào căn hộ " + apartment.getApartmentCode());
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
        link.setEndDate(req.getEndDate());
        if (req.getNote() != null && !req.getNote().isBlank()) {
            link.setNote(req.getNote());
        }
        link = apartmentResidentRepository.save(link);

        refreshApartmentOccupancy(link.getApartment());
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
        currentLink.setEndDate(req.getMoveDate());
        currentLink.setNote("Chuyển sang căn hộ " + newApartment.getApartmentCode());
        apartmentResidentRepository.save(currentLink);
        refreshApartmentOccupancy(currentLink.getApartment());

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
        return toResidencyDto(newLink);
    }

    // --- Resident Access Helpers (Shared across services) ---

    @Transactional(readOnly = true)
    public Resident getResidentByUserIdOrThrow(Long userId) {
        return residentRepository.findByUserIdAndDeletedAtIsNull(userId)
                .orElseThrow(() -> new ForbiddenException("Tài khoản chưa được liên kết với hồ sơ cư dân"));
    }

    @Transactional(readOnly = true)
    public List<Long> getResidentActiveApartmentIds(Long userId) {
        Resident resident = getResidentByUserIdOrThrow(userId);
        return apartmentResidentRepository.findByResidentIdAndActiveTrue(resident.getId()).stream()
                .map(ar -> ar.getApartment().getId())
                .distinct()
                .toList();
    }

    @Transactional(readOnly = true)
    public void requireResidentApartmentAccess(Long userId, Long apartmentId) {
        Resident resident = getResidentByUserIdOrThrow(userId);
        boolean hasAccess = apartmentResidentRepository
                .existsByApartmentIdAndResidentIdAndActiveTrue(apartmentId, resident.getId());
        if (!hasAccess) {
            throw new ForbiddenException("Bạn không có quyền truy cập dữ liệu của căn hộ khác");
        }
    }

    @Transactional(readOnly = true)
    public List<BuildingDtos.ApartmentResponse> getMyApartments() {
        Resident resident = getResidentByUserIdOrThrow(SecurityUtils.getCurrentUserId());
        return apartmentResidentRepository.findHistoryByResidentId(resident.getId()).stream()
                .filter(ApartmentResident::isActive)
                .map(ar -> toApartmentDto(ar.getApartment(), true))
                .toList();
    }

    @Transactional(readOnly = true)
    public BuildingDtos.ResidentResponse getMyResidentProfile() {
        Resident resident = getResidentByUserIdOrThrow(SecurityUtils.getCurrentUserId());
        return toResidentDto(resident, true);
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

    private BuildingDtos.FloorResponse toFloorDto(Floor floor) {
        return BuildingDtos.FloorResponse.builder()
                .id(floor.getId())
                .floorNumber(floor.getFloorNumber())
                .name(floor.getName())
                .description(floor.getDescription())
                .status(floor.getStatus())
                .apartmentCount(apartmentRepository.countByFloorIdAndDeletedAtIsNull(floor.getId()))
                .build();
    }

    private BuildingDtos.ApartmentResponse toApartmentDto(Apartment a, boolean includeResidents) {
        List<ApartmentResident> activeLinks = apartmentResidentRepository.findHistoryByApartmentId(a.getId());
        List<BuildingDtos.ResidencyItemDto> activeOnly = activeLinks.stream()
                .filter(ApartmentResident::isActive)
                .map(this::toResidencyDto)
                .toList();

        return BuildingDtos.ApartmentResponse.builder()
                .id(a.getId())
                .floorId(a.getFloor().getId())
                .floorNumber(a.getFloor().getFloorNumber())
                .floorName(a.getFloor().getName())
                .apartmentCode(a.getApartmentCode())
                .area(a.getArea())
                .roomCount(a.getRoomCount())
                .status(a.getStatus())
                .note(a.getNote())
                .activeResidentCount(activeOnly.size())
                .activeResidents(includeResidents ? activeLinks.stream().map(this::toResidencyDto).toList() : activeOnly)
                .createdAt(a.getCreatedAt())
                .build();
    }

    private BuildingDtos.ResidentResponse toResidentDto(Resident r, boolean includeHistory) {
        List<BuildingDtos.ResidencyItemDto> residencies = includeHistory
                ? apartmentResidentRepository.findHistoryByResidentId(r.getId()).stream()
                        .map(this::toResidencyDto)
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
                .createdAt(r.getCreatedAt())
                .build();
    }

    private BuildingDtos.ResidencyItemDto toResidencyDto(ApartmentResident ar) {
        return BuildingDtos.ResidencyItemDto.builder()
                .id(ar.getId())
                .apartmentId(ar.getApartment().getId())
                .apartmentCode(ar.getApartment().getApartmentCode())
                .floorName(ar.getApartment().getFloor().getName())
                .residentId(ar.getResident().getId())
                .residentName(ar.getResident().getFullName())
                .residentPhone(ar.getResident().getPhone())
                .relationshipType(ar.getRelationshipType())
                .startDate(ar.getStartDate())
                .endDate(ar.getEndDate())
                .primaryResident(ar.isPrimaryResident())
                .active(ar.isActive())
                .note(ar.getNote())
                .build();
    }
}
