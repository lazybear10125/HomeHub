package com.buildingcare.service;

import com.buildingcare.dto.maintenance.MaintenanceDtos;
import com.buildingcare.entity.*;
import com.buildingcare.entity.enums.NotificationType;
import com.buildingcare.entity.enums.RoleCode;
import com.buildingcare.exception.BusinessException;
import com.buildingcare.exception.ConflictException;
import com.buildingcare.exception.ResourceNotFoundException;
import com.buildingcare.repository.*;
import com.buildingcare.security.SecurityUtils;
import com.buildingcare.service.integrations.SyncChangeEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class MaintenanceService {

    private final BuildingAssetRepository assetRepository;
    private final MaintenanceScheduleRepository scheduleRepository;
    private final MaintenanceLogRepository logRepository;
    private final BuildingRepository buildingRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;
    private final ActivityLogService activityLogService;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional(readOnly = true)
    public List<MaintenanceDtos.AssetResponse> listAssets() {
        return assetRepository.findAllWithBuildingOrderByCode().stream()
                .map(this::toAssetDto)
                .toList();
    }

    @Transactional
    public MaintenanceDtos.AssetResponse createAsset(MaintenanceDtos.AssetRequest req) {
        String code = req.getCode().trim().toUpperCase();
        if (assetRepository.existsByCodeIgnoreCase(code)) {
            throw new ConflictException("Mã thiết bị " + code + " đã tồn tại");
        }
        Building building = req.getBuildingId() != null
                ? buildingRepository.findById(req.getBuildingId())
                        .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tòa nhà"))
                : null;
        BuildingAsset asset = BuildingAsset.builder()
                .code(code)
                .name(req.getName().trim())
                .category(req.getCategory().trim().toUpperCase())
                .building(building)
                .location(req.getLocation())
                .serialNumber(req.getSerialNumber())
                .status(req.getStatus() != null && !req.getStatus().isBlank() ? req.getStatus().trim().toUpperCase() : "ACTIVE")
                .installedDate(req.getInstalledDate())
                .note(req.getNote())
                .build();
        asset = assetRepository.save(asset);
        activityLogService.log(SecurityUtils.getCurrentUserId(), SecurityUtils.getCurrentUser().getUsername(),
                "CREATE_ASSET", "BUILDING_ASSET", asset.getId(), "Thêm thiết bị " + code + " - " + asset.getName());
        eventPublisher.publishEvent(new SyncChangeEvent("BUILDING_ASSETS", asset.getId(), "UPSERT"));
        return toAssetDto(asset);
    }

    @Transactional
    public MaintenanceDtos.AssetResponse updateAsset(Long id, MaintenanceDtos.AssetRequest req) {
        BuildingAsset asset = assetRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy thiết bị"));
        String code = req.getCode().trim().toUpperCase();
        if (assetRepository.existsByCodeIgnoreCaseAndIdNot(code, id)) {
            throw new ConflictException("Mã thiết bị " + code + " đã tồn tại");
        }
        Building building = req.getBuildingId() != null
                ? buildingRepository.findById(req.getBuildingId())
                        .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tòa nhà"))
                : null;
        asset.setCode(code);
        asset.setName(req.getName().trim());
        asset.setCategory(req.getCategory().trim().toUpperCase());
        asset.setBuilding(building);
        asset.setLocation(req.getLocation());
        asset.setSerialNumber(req.getSerialNumber());
        if (req.getStatus() != null && !req.getStatus().isBlank()) {
            asset.setStatus(req.getStatus().trim().toUpperCase());
        }
        asset.setInstalledDate(req.getInstalledDate());
        asset.setNote(req.getNote());
        asset = assetRepository.save(asset);
        activityLogService.log(SecurityUtils.getCurrentUserId(), SecurityUtils.getCurrentUser().getUsername(),
                "UPDATE_ASSET", "BUILDING_ASSET", asset.getId(), "Cập nhật thiết bị " + code);
        eventPublisher.publishEvent(new SyncChangeEvent("BUILDING_ASSETS", asset.getId(), "UPSERT"));
        return toAssetDto(asset);
    }

    @Transactional(readOnly = true)
    public List<MaintenanceDtos.ScheduleResponse> listSchedules() {
        return scheduleRepository.findAllWithDetailsOrderByNextDueDate().stream()
                .map(this::toScheduleDto)
                .toList();
    }

    @Transactional
    public MaintenanceDtos.ScheduleResponse saveSchedule(Long id, MaintenanceDtos.ScheduleRequest req) {
        BuildingAsset asset = assetRepository.findById(req.getAssetId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy thiết bị"));
        User technician = null;
        if (req.getAssignedTechnicianId() != null) {
            technician = userRepository.findByIdWithRoles(req.getAssignedTechnicianId())
                    .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy kỹ thuật viên"));
            boolean isTech = technician.getUserRoles().stream()
                    .anyMatch(ur -> ur.getRole().getCode() == RoleCode.TECHNICIAN);
            if (!isTech) {
                throw new BusinessException("Nhân viên được phân công phải có vai trò TECHNICIAN");
            }
        }

        MaintenanceSchedule schedule = id != null
                ? scheduleRepository.findById(id)
                        .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy lịch bảo trì"))
                : new MaintenanceSchedule();
        if (id != null && schedule.getLastCompletedAt() != null) {
            throw new BusinessException("Lịch bảo trì đã hoàn thành, không thể chỉnh sửa");
        }
        schedule.setAsset(asset);
        schedule.setTitle(req.getTitle().trim());
        schedule.setDescription(req.getDescription());
        schedule.setFrequencyDays(req.getFrequencyDays());
        schedule.setNextDueDate(req.getNextDueDate());
        schedule.setAssignedTechnician(technician);
        if (req.getActive() != null) {
            schedule.setActive(req.getActive());
        }
        schedule = scheduleRepository.save(schedule);

        if (technician != null) {
            notificationService.notifyUser(technician,
                    "Lịch bảo trì thiết bị: " + asset.getCode(),
                    "Bạn được giao lịch bảo trì \"" + schedule.getTitle() + "\" cho thiết bị "
                            + asset.getName() + " vào ngày " + schedule.getNextDueDate(),
                    NotificationType.SYSTEM, "MAINTENANCE_SCHEDULE", schedule.getId());
        }
        activityLogService.log(SecurityUtils.getCurrentUserId(), SecurityUtils.getCurrentUser().getUsername(),
                id == null ? "CREATE_MAINTENANCE_SCHEDULE" : "UPDATE_MAINTENANCE_SCHEDULE",
                "MAINTENANCE_SCHEDULE", schedule.getId(), schedule.getTitle());
        eventPublisher.publishEvent(new SyncChangeEvent("MAINTENANCE", schedule.getId(), "UPSERT"));
        return toScheduleDto(schedule);
    }

    @Transactional(readOnly = true)
    public List<MaintenanceDtos.LogResponse> listLogs(Long assetId) {
        List<MaintenanceLog> logs = assetId != null
                ? logRepository.findByAssetIdOrderByPerformedAtDesc(assetId)
                : logRepository.findAllWithDetailsOrderByPerformedAtDesc();
        return logs.stream().map(this::toLogDto).toList();
    }

    @Transactional
    public MaintenanceDtos.LogResponse recordLog(MaintenanceDtos.LogRequest req) {
        BuildingAsset asset = assetRepository.findById(req.getAssetId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy thiết bị"));
        MaintenanceSchedule schedule = null;
        if (req.getScheduleId() != null) {
            schedule = scheduleRepository.findById(req.getScheduleId())
                    .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy lịch bảo trì"));
            if (schedule.getLastCompletedAt() != null) {
                throw new BusinessException("Lịch bảo trì này đã được hoàn thành");
            }
        }
        User actor = userRepository.findById(SecurityUtils.getCurrentUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng"));

        MaintenanceLog entry = MaintenanceLog.builder()
                .asset(asset)
                .schedule(schedule)
                .performedBy(actor)
                .performedAt(LocalDateTime.now())
                .result(req.getResult().trim().toUpperCase())
                .cost(req.getCost() != null ? req.getCost() : BigDecimal.ZERO)
                .summary(req.getSummary().trim())
                .build();
        entry = logRepository.save(entry);

        if (schedule != null) {
            schedule.setLastCompletedAt(LocalDateTime.now());
            schedule.setNextDueDate(LocalDate.now().plusDays(schedule.getFrequencyDays()));
            scheduleRepository.save(schedule);
            eventPublisher.publishEvent(new SyncChangeEvent("MAINTENANCE", schedule.getId(), "UPSERT"));
        }

        if ("ISSUE_FOUND".equalsIgnoreCase(req.getResult().trim())) {
            for (User mgr : userRepository.findActiveByRole(RoleCode.MANAGER)) {
                notificationService.notifyUser(mgr,
                        "Phát hiện vấn đề bảo trì: " + asset.getCode(),
                        actor.getFullName() + " ghi nhận sự cố khi bảo trì " + asset.getName() + ": " + req.getSummary().trim(),
                        NotificationType.SYSTEM, "BUILDING_ASSET", asset.getId());
            }
        }

        activityLogService.log(actor.getId(), actor.getUsername(), "RECORD_MAINTENANCE_LOG",
                "MAINTENANCE_LOG", entry.getId(),
                "Ghi nhận bảo trì thiết bị " + asset.getCode() + " (" + entry.getResult() + ")");
        return toLogDto(entry);
    }

    private MaintenanceDtos.AssetResponse toAssetDto(BuildingAsset a) {
        return MaintenanceDtos.AssetResponse.builder()
                .id(a.getId())
                .code(a.getCode())
                .name(a.getName())
                .category(a.getCategory())
                .buildingId(a.getBuilding() != null ? a.getBuilding().getId() : null)
                .buildingName(a.getBuilding() != null ? a.getBuilding().getName() : null)
                .location(a.getLocation())
                .serialNumber(a.getSerialNumber())
                .status(a.getStatus())
                .installedDate(a.getInstalledDate())
                .note(a.getNote())
                .build();
    }

    private MaintenanceDtos.ScheduleResponse toScheduleDto(MaintenanceSchedule s) {
        return MaintenanceDtos.ScheduleResponse.builder()
                .id(s.getId())
                .assetId(s.getAsset().getId())
                .assetCode(s.getAsset().getCode())
                .assetName(s.getAsset().getName())
                .assetLocation(s.getAsset().getLocation())
                .title(s.getTitle())
                .description(s.getDescription())
                .frequencyDays(s.getFrequencyDays())
                .nextDueDate(s.getNextDueDate())
                .assignedTechnicianId(s.getAssignedTechnician() != null ? s.getAssignedTechnician().getId() : null)
                .assignedTechnicianName(s.getAssignedTechnician() != null ? s.getAssignedTechnician().getFullName() : null)
                .active(s.isActive())
                .overdue(s.isActive() && s.getNextDueDate() != null && s.getNextDueDate().isBefore(LocalDate.now()))
                .lastCompletedAt(s.getLastCompletedAt())
                .build();
    }

    private MaintenanceDtos.LogResponse toLogDto(MaintenanceLog l) {
        return MaintenanceDtos.LogResponse.builder()
                .id(l.getId())
                .assetId(l.getAsset().getId())
                .assetCode(l.getAsset().getCode())
                .assetName(l.getAsset().getName())
                .scheduleId(l.getSchedule() != null ? l.getSchedule().getId() : null)
                .scheduleTitle(l.getSchedule() != null ? l.getSchedule().getTitle() : null)
                .performedByUserId(l.getPerformedBy().getId())
                .performedByName(l.getPerformedBy().getFullName())
                .performedAt(l.getPerformedAt())
                .result(l.getResult())
                .cost(l.getCost())
                .summary(l.getSummary())
                .build();
    }
}
