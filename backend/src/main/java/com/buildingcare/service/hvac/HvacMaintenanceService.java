package com.buildingcare.service.hvac;

import com.buildingcare.common.PageResponse;
import com.buildingcare.dto.hvac.HvacDtos;
import com.buildingcare.entity.HvacEquipment;
import com.buildingcare.entity.HvacMaintenanceHistory;
import com.buildingcare.entity.HvacMaintenancePlan;
import com.buildingcare.entity.User;
import com.buildingcare.entity.enums.HvacMaintenancePriority;
import com.buildingcare.entity.enums.HvacMaintenanceStatus;
import com.buildingcare.entity.enums.HvacOperatingStatus;
import com.buildingcare.entity.enums.RoleCode;
import com.buildingcare.exception.BusinessException;
import com.buildingcare.exception.ForbiddenException;
import com.buildingcare.exception.ResourceNotFoundException;
import com.buildingcare.repository.HvacEquipmentRepository;
import com.buildingcare.repository.HvacMaintenanceHistoryRepository;
import com.buildingcare.repository.HvacMaintenancePlanRepository;
import com.buildingcare.repository.UserRepository;
import com.buildingcare.security.SecurityUtils;
import com.buildingcare.service.ActivityLogService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class HvacMaintenanceService {

    private final HvacMaintenancePlanRepository planRepository;
    private final HvacMaintenanceHistoryRepository historyRepository;
    private final HvacEquipmentRepository equipmentRepository;
    private final UserRepository userRepository;
    private final ActivityLogService activityLogService;

    @Transactional(readOnly = true)
    public PageResponse<HvacDtos.MaintenancePlanResponse> searchPlans(
            Long equipmentId,
            HvacMaintenanceStatus status,
            LocalDate fromDate,
            LocalDate toDate,
            Pageable pageable) {
        Long techScopeId = null;
        if (SecurityUtils.hasRole(RoleCode.TECHNICIAN)
                && !SecurityUtils.hasAnyRole(RoleCode.ADMIN, RoleCode.MANAGER, RoleCode.ACCOUNTANT)) {
            techScopeId = SecurityUtils.getCurrentUserId();
        }
        Page<HvacMaintenancePlan> page = planRepository.searchPlans(
                equipmentId, status, techScopeId, fromDate, toDate, pageable);
        return PageResponse.from(page, HvacMaintenanceService::toPlanDto);
    }

    @Transactional(readOnly = true)
    public List<HvacDtos.MaintenancePlanResponse> listDueAlerts() {
        LocalDate threshold = LocalDate.now().plusDays(7);
        return planRepository.findDueOrUpcoming(threshold).stream()
                .map(HvacMaintenanceService::toPlanDto)
                .toList();
    }

    @Transactional
    public HvacDtos.MaintenancePlanResponse createPlan(HvacDtos.MaintenancePlanRequest req) {
        HvacEquipment eq = equipmentRepository.findByIdAndDeletedAtIsNull(req.getEquipmentId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy thiết bị HVAC"));
        User tech = resolveTechnician(req.getAssignedTechnicianId());
        User creator = userRepository.findById(SecurityUtils.getCurrentUserId()).orElse(null);

        HvacMaintenancePlan plan = HvacMaintenancePlan.builder()
                .equipment(eq)
                .assignedTechnician(tech)
                .maintenanceType(req.getMaintenanceType())
                .scheduledDate(req.getScheduledDate())
                .status(req.getStatus() != null ? req.getStatus() : HvacMaintenanceStatus.PLANNED)
                .priority(req.getPriority() != null ? req.getPriority() : HvacMaintenancePriority.MEDIUM)
                .description(req.getDescription().trim())
                .createdBy(creator)
                .build();
        plan = planRepository.save(plan);
        refreshEquipmentMaintenanceFlag(eq);
        activityLogService.log(SecurityUtils.getCurrentUserId(), SecurityUtils.getCurrentUsernameOrSystem(),
                "CREATE_HVAC_MAINTENANCE", "HVAC_MAINTENANCE", plan.getId(),
                "Tạo kế hoạch bảo trì " + eq.getEquipmentCode());
        return toPlanDto(plan);
    }

    @Transactional
    public HvacDtos.MaintenancePlanResponse updatePlan(Long id, HvacDtos.MaintenancePlanRequest req) {
        HvacMaintenancePlan plan = planRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy kế hoạch bảo trì"));

        boolean isTechOnly = SecurityUtils.hasRole(RoleCode.TECHNICIAN)
                && !SecurityUtils.hasAnyRole(RoleCode.ADMIN, RoleCode.MANAGER);
        if (isTechOnly) {
            if (plan.getAssignedTechnician() == null
                    || !plan.getAssignedTechnician().getId().equals(SecurityUtils.getCurrentUserId())) {
                throw new ForbiddenException("Bạn chỉ được cập nhật kế hoạch bảo trì được phân công cho mình");
            }
            if (req.getStatus() != null) {
                plan.setStatus(req.getStatus());
            }
            if (req.getDescription() != null && !req.getDescription().isBlank()) {
                plan.setDescription(req.getDescription().trim());
            }
        } else {
            HvacEquipment eq = equipmentRepository.findByIdAndDeletedAtIsNull(req.getEquipmentId())
                    .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy thiết bị HVAC"));
            plan.setEquipment(eq);
            plan.setAssignedTechnician(resolveTechnician(req.getAssignedTechnicianId()));
            plan.setMaintenanceType(req.getMaintenanceType());
            plan.setScheduledDate(req.getScheduledDate());
            if (req.getStatus() != null) {
                plan.setStatus(req.getStatus());
            }
            if (req.getPriority() != null) {
                plan.setPriority(req.getPriority());
            }
            plan.setDescription(req.getDescription().trim());
        }
        plan = planRepository.save(plan);
        refreshEquipmentMaintenanceFlag(plan.getEquipment());
        activityLogService.log(SecurityUtils.getCurrentUserId(), SecurityUtils.getCurrentUsernameOrSystem(),
                "UPDATE_HVAC_MAINTENANCE", "HVAC_MAINTENANCE", plan.getId(),
                "Cập nhật kế hoạch bảo trì " + plan.getEquipment().getEquipmentCode());
        return toPlanDto(plan);
    }

    @Transactional
    public void cancelPlan(Long id) {
        HvacMaintenancePlan plan = planRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy kế hoạch bảo trì"));
        if (plan.getStatus() == HvacMaintenanceStatus.COMPLETED) {
            throw new BusinessException("Không thể hủy kế hoạch bảo trì đã hoàn thành");
        }
        plan.setStatus(HvacMaintenanceStatus.CANCELLED);
        planRepository.save(plan);
        refreshEquipmentMaintenanceFlag(plan.getEquipment());
        activityLogService.log(SecurityUtils.getCurrentUserId(), SecurityUtils.getCurrentUsernameOrSystem(),
                "CANCEL_HVAC_MAINTENANCE", "HVAC_MAINTENANCE", id,
                "Hủy kế hoạch bảo trì " + plan.getEquipment().getEquipmentCode());
    }

    @Transactional
    public HvacDtos.MaintenanceHistoryResponse recordResult(HvacDtos.RecordMaintenanceResultRequest req) {
        HvacEquipment eq = equipmentRepository.findByIdAndDeletedAtIsNull(req.getEquipmentId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy thiết bị HVAC"));

        HvacMaintenancePlan plan = null;
        if (req.getPlanId() != null) {
            plan = planRepository.findById(req.getPlanId())
                    .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy kế hoạch bảo trì"));
        }

        boolean isTechOnly = SecurityUtils.hasRole(RoleCode.TECHNICIAN)
                && !SecurityUtils.hasAnyRole(RoleCode.ADMIN, RoleCode.MANAGER);
        if (isTechOnly && plan != null && plan.getAssignedTechnician() != null
                && !plan.getAssignedTechnician().getId().equals(SecurityUtils.getCurrentUserId())) {
            throw new ForbiddenException("Bạn chỉ được ghi nhận kết quả cho kế hoạch được giao");
        }

        Long techId = req.getTechnicianId() != null ? req.getTechnicianId() : SecurityUtils.getCurrentUserId();
        User technician = techId != null ? userRepository.findById(techId).orElse(null) : null;

        HvacMaintenanceHistory history = HvacMaintenanceHistory.builder()
                .equipment(eq)
                .technician(technician)
                .plan(plan)
                .maintenanceDate(LocalDateTime.now())
                .description(req.getDescription().trim())
                .result(req.getResult().trim().toUpperCase())
                .cost(req.getCost() != null ? req.getCost() : BigDecimal.ZERO)
                .duration(req.getDuration())
                .notes(req.getNotes())
                .build();
        history = historyRepository.save(history);

        if (plan != null) {
            plan.setStatus(HvacMaintenanceStatus.COMPLETED);
            planRepository.save(plan);
        }

        if ("ISSUE_FOUND".equalsIgnoreCase(req.getResult())) {
            eq.setOperatingStatus(HvacOperatingStatus.WARNING);
            eq.setMaintenanceStatus("NEEDS_ATTENTION");
        } else {
            if (eq.getOperatingStatus() == HvacOperatingStatus.MAINTENANCE) {
                eq.setOperatingStatus(HvacOperatingStatus.RUNNING);
            }
            eq.setMaintenanceStatus("UP_TO_DATE");
        }
        equipmentRepository.save(eq);
        refreshEquipmentMaintenanceFlag(eq);

        activityLogService.log(SecurityUtils.getCurrentUserId(), SecurityUtils.getCurrentUsernameOrSystem(),
                "RECORD_HVAC_MAINTENANCE", "HVAC_MAINTENANCE", history.getId(),
                "Ghi nhận kết quả bảo trì " + eq.getEquipmentCode() + " (" + history.getResult() + ")");
        return toHistoryDto(history);
    }

    @Transactional(readOnly = true)
    public PageResponse<HvacDtos.MaintenanceHistoryResponse> listHistory(Long equipmentId, Pageable pageable) {
        Page<HvacMaintenanceHistory> page = equipmentId != null
                ? historyRepository.findByEquipmentIdOrderByMaintenanceDateDesc(equipmentId, pageable)
                : historyRepository.findAllByOrderByMaintenanceDateDesc(pageable);
        return PageResponse.from(page, HvacMaintenanceService::toHistoryDto);
    }

    private void refreshEquipmentMaintenanceFlag(HvacEquipment eq) {
        List<HvacMaintenancePlan> activePlans = planRepository.findByEquipmentIdOrderByScheduledDateAsc(eq.getId()).stream()
                .filter(p -> p.getStatus() == HvacMaintenanceStatus.PLANNED
                        || p.getStatus() == HvacMaintenanceStatus.IN_PROGRESS)
                .toList();
        LocalDate today = LocalDate.now();
        boolean overdue = activePlans.stream().anyMatch(p -> p.getScheduledDate().isBefore(today));
        boolean dueSoon = activePlans.stream().anyMatch(p -> !p.getScheduledDate().isAfter(today.plusDays(7)));
        if (overdue) {
            eq.setMaintenanceStatus("OVERDUE");
        } else if (dueSoon) {
            eq.setMaintenanceStatus("DUE_SOON");
        } else if (!"NEEDS_ATTENTION".equals(eq.getMaintenanceStatus())) {
            eq.setMaintenanceStatus("UP_TO_DATE");
        }
        equipmentRepository.save(eq);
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

    public static HvacDtos.MaintenancePlanResponse toPlanDto(HvacMaintenancePlan p) {
        LocalDate today = LocalDate.now();
        boolean active = p.getStatus() == HvacMaintenanceStatus.PLANNED
                || p.getStatus() == HvacMaintenanceStatus.IN_PROGRESS;
        return HvacDtos.MaintenancePlanResponse.builder()
                .id(p.getId())
                .equipmentId(p.getEquipment().getId())
                .equipmentCode(p.getEquipment().getEquipmentCode())
                .equipmentName(p.getEquipment().getName())
                .assignedTechnicianId(p.getAssignedTechnician() != null ? p.getAssignedTechnician().getId() : null)
                .assignedTechnicianName(p.getAssignedTechnician() != null ? p.getAssignedTechnician().getFullName() : null)
                .maintenanceType(p.getMaintenanceType())
                .scheduledDate(p.getScheduledDate())
                .status(p.getStatus())
                .priority(p.getPriority())
                .description(p.getDescription())
                .createdByName(p.getCreatedBy() != null ? p.getCreatedBy().getFullName() : null)
                .overdue(active && p.getScheduledDate().isBefore(today))
                .dueSoon(active && !p.getScheduledDate().isBefore(today) && !p.getScheduledDate().isAfter(today.plusDays(7)))
                .createdAt(p.getCreatedAt())
                .updatedAt(p.getUpdatedAt())
                .build();
    }

    public static HvacDtos.MaintenanceHistoryResponse toHistoryDto(HvacMaintenanceHistory h) {
        return HvacDtos.MaintenanceHistoryResponse.builder()
                .id(h.getId())
                .equipmentId(h.getEquipment().getId())
                .equipmentCode(h.getEquipment().getEquipmentCode())
                .equipmentName(h.getEquipment().getName())
                .technicianId(h.getTechnician() != null ? h.getTechnician().getId() : null)
                .technicianName(h.getTechnician() != null ? h.getTechnician().getFullName() : null)
                .planId(h.getPlan() != null ? h.getPlan().getId() : null)
                .maintenanceDate(h.getMaintenanceDate())
                .description(h.getDescription())
                .result(h.getResult())
                .cost(h.getCost())
                .duration(h.getDuration())
                .notes(h.getNotes())
                .createdAt(h.getCreatedAt())
                .build();
    }
}
