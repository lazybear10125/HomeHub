package com.buildingcare.service.hvac;

import com.buildingcare.common.PageResponse;
import com.buildingcare.dto.hvac.HvacDtos;
import com.buildingcare.entity.HvacEquipment;
import com.buildingcare.entity.HvacSensorData;
import com.buildingcare.entity.User;
import com.buildingcare.entity.enums.HvacEquipmentType;
import com.buildingcare.entity.enums.HvacOperatingStatus;
import com.buildingcare.entity.enums.RoleCode;
import com.buildingcare.exception.BusinessException;
import com.buildingcare.exception.ConflictException;
import com.buildingcare.exception.ForbiddenException;
import com.buildingcare.exception.ResourceNotFoundException;
import com.buildingcare.repository.*;
import com.buildingcare.security.SecurityUtils;
import com.buildingcare.service.ActivityLogService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class HvacEquipmentService {

    private final HvacEquipmentRepository equipmentRepository;
    private final HvacSensorDataRepository sensorDataRepository;
    private final HvacMaintenancePlanRepository maintenancePlanRepository;
    private final HvacMaintenanceHistoryRepository maintenanceHistoryRepository;
    private final HvacAnomalyRepository anomalyRepository;
    private final HvacAiRecommendationRepository recommendationRepository;
    private final HvacOperationHistoryRepository operationHistoryRepository;
    private final HvacSimulationRepository simulationRepository;
    private final UserRepository userRepository;
    private final ActivityLogService activityLogService;

    @Transactional(readOnly = true)
    public PageResponse<HvacDtos.EquipmentResponse> search(
            String keyword,
            HvacEquipmentType type,
            Integer floor,
            String zone,
            HvacOperatingStatus status,
            Pageable pageable) {
        Long technicianScopeId = null;
        if (SecurityUtils.hasRole(RoleCode.TECHNICIAN)
                && !SecurityUtils.hasAnyRole(RoleCode.ADMIN, RoleCode.MANAGER)) {
            technicianScopeId = SecurityUtils.getCurrentUserId();
        }
        Page<HvacEquipment> page = equipmentRepository.searchEquipment(
                keyword, type, floor, zone, status, technicianScopeId, pageable);
        return PageResponse.from(page, this::toDto);
    }

    @Transactional(readOnly = true)
    public HvacDtos.EquipmentDetailResponse getDetail(Long id) {
        HvacEquipment eq = findActiveOrThrow(id);
        enforceTechnicianEquipmentAccess(eq);
        Long simId = simulationRepository.findTopByOrderByIdAsc().map(s -> s.getId()).orElse(null);

        List<HvacDtos.SensorDataResponse> sensorHistory = sensorDataRepository
                .findByEquipmentIdOrderByRecordedAtDesc(id, PageRequest.of(0, 20))
                .stream()
                .map(HvacSimulationService::toSensorDto)
                .toList();
        if (sensorHistory.isEmpty() && simId != null) {
            sensorHistory = sensorDataRepository
                    .findBySimulationIdAndEquipmentIsNullOrderByRecordedAtDesc(simId, PageRequest.of(0, 20))
                    .stream()
                    .map(HvacSimulationService::toSensorDto)
                    .toList();
        }

        List<HvacDtos.MaintenancePlanResponse> plans = maintenancePlanRepository
                .findByEquipmentIdOrderByScheduledDateAsc(id).stream()
                .map(HvacMaintenanceService::toPlanDto)
                .toList();

        List<HvacDtos.MaintenanceHistoryResponse> history = maintenanceHistoryRepository
                .findByEquipmentIdOrderByMaintenanceDateDesc(id).stream()
                .map(HvacMaintenanceService::toHistoryDto)
                .toList();

        List<HvacDtos.AnomalyResponse> anomalies = simId == null ? List.of() : anomalyRepository
                .findBySimulationIdOrderByDetectedAtDesc(simId, PageRequest.of(0, 15))
                .getContent().stream()
                .filter(a -> a.getEquipment() == null || a.getEquipment().getId().equals(id))
                .map(HvacAnomalyService::toDto)
                .toList();

        List<HvacDtos.AiRecommendationResponse> recs = simId == null ? List.of() : recommendationRepository
                .findTop20BySimulationIdOrderByCreatedAtDesc(simId).stream()
                .limit(8)
                .map(HvacAiService::toRecommendationDto)
                .toList();

        List<HvacDtos.OperationHistoryResponse> ops = simId == null ? List.of() : operationHistoryRepository
                .findTop20BySimulationIdOrderByCreatedAtDesc(simId).stream()
                .limit(10)
                .map(HvacAiService::toOperationHistoryDto)
                .toList();

        return HvacDtos.EquipmentDetailResponse.builder()
                .equipment(toDto(eq))
                .sensorHistory(sensorHistory)
                .maintenancePlans(plans)
                .maintenanceHistory(history)
                .anomalies(anomalies)
                .recommendations(recs)
                .operationHistory(ops)
                .build();
    }

    @Transactional
    public HvacDtos.EquipmentResponse create(HvacDtos.EquipmentRequest req) {
        String code = req.getEquipmentCode().trim().toUpperCase(Locale.ROOT);
        if (equipmentRepository.existsByEquipmentCodeIgnoreCaseAndDeletedAtIsNull(code)) {
            throw new ConflictException("Mã thiết bị " + code + " đã tồn tại");
        }
        User technician = resolveTechnician(req.getAssignedTechnicianId());
        HvacEquipment eq = HvacEquipment.builder()
                .equipmentCode(code)
                .name(req.getName().trim())
                .equipmentType(req.getEquipmentType())
                .manufacturer(trimOrNull(req.getManufacturer()))
                .model(trimOrNull(req.getModel()))
                .serialNumber(trimOrNull(req.getSerialNumber()))
                .buildingName(req.getBuildingName() != null && !req.getBuildingName().isBlank()
                        ? req.getBuildingName().trim() : "Trung tâm thương mại")
                .location(trimOrNull(req.getLocation()))
                .floor(req.getFloor() != null ? req.getFloor() : 3)
                .zone(trimOrNull(req.getZone()))
                .ratedCapacity(trimOrNull(req.getRatedCapacity()))
                .installationDate(req.getInstallationDate())
                .warrantyExpiryDate(req.getWarrantyExpiryDate())
                .operatingStatus(req.getOperatingStatus() != null ? req.getOperatingStatus() : HvacOperatingStatus.RUNNING)
                .maintenanceStatus(req.getMaintenanceStatus() != null && !req.getMaintenanceStatus().isBlank()
                        ? req.getMaintenanceStatus().trim() : "UP_TO_DATE")
                .assignedTechnician(technician)
                .description(trimOrNull(req.getDescription()))
                .build();
        eq = equipmentRepository.save(eq);
        activityLogService.log(SecurityUtils.getCurrentUserId(), SecurityUtils.getCurrentUsernameOrSystem(),
                "CREATE_HVAC_EQUIPMENT", "HVAC_EQUIPMENT", eq.getId(), "Tạo thiết bị HVAC " + code);
        return toDto(eq);
    }

    @Transactional
    public HvacDtos.EquipmentResponse update(Long id, HvacDtos.EquipmentRequest req) {
        HvacEquipment eq = findActiveOrThrow(id);
        String code = req.getEquipmentCode().trim().toUpperCase(Locale.ROOT);
        if (equipmentRepository.existsByEquipmentCodeIgnoreCaseAndIdNotAndDeletedAtIsNull(code, id)) {
            throw new ConflictException("Mã thiết bị " + code + " đã tồn tại");
        }
        User technician = resolveTechnician(req.getAssignedTechnicianId());
        eq.setEquipmentCode(code);
        eq.setName(req.getName().trim());
        eq.setEquipmentType(req.getEquipmentType());
        eq.setManufacturer(trimOrNull(req.getManufacturer()));
        eq.setModel(trimOrNull(req.getModel()));
        eq.setSerialNumber(trimOrNull(req.getSerialNumber()));
        eq.setBuildingName(req.getBuildingName() != null && !req.getBuildingName().isBlank()
                ? req.getBuildingName().trim() : "Trung tâm thương mại");
        eq.setLocation(trimOrNull(req.getLocation()));
        eq.setFloor(req.getFloor() != null ? req.getFloor() : 3);
        eq.setZone(trimOrNull(req.getZone()));
        eq.setRatedCapacity(trimOrNull(req.getRatedCapacity()));
        eq.setInstallationDate(req.getInstallationDate());
        eq.setWarrantyExpiryDate(req.getWarrantyExpiryDate());
        if (req.getOperatingStatus() != null) {
            eq.setOperatingStatus(req.getOperatingStatus());
        }
        if (req.getMaintenanceStatus() != null && !req.getMaintenanceStatus().isBlank()) {
            eq.setMaintenanceStatus(req.getMaintenanceStatus().trim());
        }
        eq.setAssignedTechnician(technician);
        eq.setDescription(trimOrNull(req.getDescription()));
        eq = equipmentRepository.save(eq);
        activityLogService.log(SecurityUtils.getCurrentUserId(), SecurityUtils.getCurrentUsernameOrSystem(),
                "UPDATE_HVAC_EQUIPMENT", "HVAC_EQUIPMENT", eq.getId(), "Cập nhật thiết bị HVAC " + code);
        return toDto(eq);
    }

    @Transactional
    public HvacDtos.EquipmentResponse updateOperatingStatus(Long id, HvacOperatingStatus status, String note) {
        HvacEquipment eq = findActiveOrThrow(id);
        enforceTechnicianEquipmentAccess(eq);
        HvacOperatingStatus prev = eq.getOperatingStatus();
        eq.setOperatingStatus(status);
        eq = equipmentRepository.save(eq);
        String detail = String.format("Cập nhật trạng thái %s (%s -> %s)%s",
                eq.getEquipmentCode(), prev, status,
                (note != null && !note.isBlank()) ? " · Ghi chú: " + note.trim() : "");
        activityLogService.log(SecurityUtils.getCurrentUserId(), SecurityUtils.getCurrentUsernameOrSystem(),
                "UPDATE_HVAC_EQUIPMENT_STATUS", "HVAC_EQUIPMENT", eq.getId(), detail);
        return toDto(eq);
    }

    @Transactional
    public void delete(Long id) {
        HvacEquipment eq = findActiveOrThrow(id);
        if (maintenancePlanRepository.countByEquipmentId(id) > 0
                || maintenanceHistoryRepository.countByEquipmentId(id) > 0) {
            throw new BusinessException("Không thể xóa thiết bị đã có kế hoạch hoặc lịch sử bảo trì");
        }
        eq.setDeletedAt(LocalDateTime.now());
        eq.setOperatingStatus(HvacOperatingStatus.STOPPED);
        equipmentRepository.save(eq);
        activityLogService.log(SecurityUtils.getCurrentUserId(), SecurityUtils.getCurrentUsernameOrSystem(),
                "DELETE_HVAC_EQUIPMENT", "HVAC_EQUIPMENT", id, "Xóa mềm thiết bị HVAC " + eq.getEquipmentCode());
    }

    public HvacEquipment findActiveOrThrow(Long id) {
        return equipmentRepository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy thiết bị HVAC"));
    }

    private void enforceTechnicianEquipmentAccess(HvacEquipment eq) {
        if (SecurityUtils.hasRole(RoleCode.TECHNICIAN)
                && !SecurityUtils.hasAnyRole(RoleCode.ADMIN, RoleCode.MANAGER)) {
            Long uid = SecurityUtils.getCurrentUserId();
            if (eq.getAssignedTechnician() == null || !eq.getAssignedTechnician().getId().equals(uid)) {
                throw new ForbiddenException("Bạn chỉ được xem thiết bị HVAC được phân công");
            }
        }
    }

    private User resolveTechnician(Long techId) {
        if (techId == null) {
            return null;
        }
        User user = userRepository.findByIdWithRoles(techId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy kỹ thuật viên"));
        boolean isTech = user.getUserRoles().stream()
                .anyMatch(ur -> ur.getRole().getCode() == RoleCode.TECHNICIAN);
        if (!isTech) {
            throw new BusinessException("Tài khoản được chọn không phải kỹ thuật viên");
        }
        return user;
    }

    public HvacDtos.EquipmentResponse toDto(HvacEquipment eq) {
        HvacSensorData latestEqSensor = sensorDataRepository
                .findTopByEquipmentIdOrderByRecordedAtDesc(eq.getId())
                .orElseGet(() -> simulationRepository.findTopByOrderByIdAsc()
                        .flatMap(sim -> sensorDataRepository
                                .findTopBySimulationIdAndEquipmentIsNullOrderByRecordedAtDesc(sim.getId()))
                        .orElse(null));

        LocalDate nextMaint = maintenancePlanRepository
                .findByEquipmentIdOrderByScheduledDateAsc(eq.getId()).stream()
                .filter(p -> p.getStatus() == com.buildingcare.entity.enums.HvacMaintenanceStatus.PLANNED
                        || p.getStatus() == com.buildingcare.entity.enums.HvacMaintenanceStatus.IN_PROGRESS)
                .map(p -> p.getScheduledDate())
                .findFirst()
                .orElse(null);

        return HvacDtos.EquipmentResponse.builder()
                .id(eq.getId())
                .equipmentCode(eq.getEquipmentCode())
                .name(eq.getName())
                .equipmentType(eq.getEquipmentType())
                .manufacturer(eq.getManufacturer())
                .model(eq.getModel())
                .serialNumber(eq.getSerialNumber())
                .buildingName(eq.getBuildingName())
                .location(eq.getLocation())
                .floor(eq.getFloor())
                .zone(eq.getZone())
                .ratedCapacity(eq.getRatedCapacity())
                .installationDate(eq.getInstallationDate())
                .warrantyExpiryDate(eq.getWarrantyExpiryDate())
                .operatingStatus(eq.getOperatingStatus())
                .maintenanceStatus(eq.getMaintenanceStatus())
                .assignedTechnicianId(eq.getAssignedTechnician() != null ? eq.getAssignedTechnician().getId() : null)
                .assignedTechnicianName(eq.getAssignedTechnician() != null ? eq.getAssignedTechnician().getFullName() : null)
                .description(eq.getDescription())
                .latestTemperature(latestEqSensor != null ? latestEqSensor.getTemperature() : null)
                .latestEnergy(latestEqSensor != null ? latestEqSensor.getEnergyConsumption() : null)
                .nextMaintenanceDate(nextMaint)
                .createdAt(eq.getCreatedAt())
                .updatedAt(eq.getUpdatedAt())
                .build();
    }

    private String trimOrNull(String v) {
        return v != null && !v.isBlank() ? v.trim() : null;
    }
}
