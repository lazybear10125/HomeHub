package com.buildingcare.service;

import com.buildingcare.dto.building.BuildingDtos;
import com.buildingcare.entity.Building;
import com.buildingcare.entity.Floor;
import com.buildingcare.entity.enums.FloorZoneType;
import com.buildingcare.exception.BusinessException;
import com.buildingcare.exception.ConflictException;
import com.buildingcare.exception.ResourceNotFoundException;
import com.buildingcare.repository.ApartmentRepository;
import com.buildingcare.repository.BuildingRepository;
import com.buildingcare.repository.FloorRepository;
import com.buildingcare.security.SecurityUtils;
import com.buildingcare.service.integrations.SyncChangeEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Manages buildings, floors, and mixed-use floor zone validation
 * (Floors 1-4 COMMERCIAL, Floors 5+ RESIDENTIAL).
 */
@Service
@RequiredArgsConstructor
public class BuildingFloorService {

    private final BuildingRepository buildingRepository;
    private final FloorRepository floorRepository;
    private final ApartmentRepository apartmentRepository;
    private final ActivityLogService activityLogService;
    private final ApplicationEventPublisher eventPublisher;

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

    public Building resolveBuilding(Long buildingId) {
        if (buildingId != null) {
            return buildingRepository.findById(buildingId)
                    .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tòa nhà"));
        }
        return ensureDefaultBuilding();
    }

    public Building ensureDefaultBuilding() {
        return buildingRepository.findByCodeIgnoreCase("A")
                .orElseGet(() -> buildingRepository.findAllByOrderByCodeAsc().stream().findFirst()
                        .orElseGet(() -> buildingRepository.save(Building.builder()
                                .code("A")
                                .name("Tòa A")
                                .description("Tòa nhà mặc định")
                                .status("ACTIVE")
                                .build())));
    }

    public FloorZoneType resolveAndValidateFloorZone(int floorNumber, FloorZoneType requestedZone) {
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

    public BuildingDtos.BuildingResponse toBuildingDto(Building b) {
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

    public BuildingDtos.FloorResponse toFloorDto(Floor floor) {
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
}
