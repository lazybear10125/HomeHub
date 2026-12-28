package com.buildingcare.service;

import com.buildingcare.entity.Complaint;
import com.buildingcare.entity.MaintenanceSchedule;
import com.buildingcare.entity.User;
import com.buildingcare.entity.UtilityBillingPeriod;
import com.buildingcare.entity.enums.ComplaintPriority;
import com.buildingcare.entity.enums.ComplaintStatus;
import com.buildingcare.entity.enums.NotificationType;
import com.buildingcare.entity.enums.RoleCode;
import com.buildingcare.entity.enums.UtilityPeriodStatus;
import com.buildingcare.repository.ComplaintAssignmentRepository;
import com.buildingcare.repository.ComplaintRepository;
import com.buildingcare.repository.MaintenanceScheduleRepository;
import com.buildingcare.repository.NotificationRepository;
import com.buildingcare.repository.UserRepository;
import com.buildingcare.repository.UtilityBillingPeriodRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class ScheduledOperationsService {

    private final FinanceService financeService;
    private final ComplaintRepository complaintRepository;
    private final ComplaintAssignmentRepository assignmentRepository;
    private final MaintenanceScheduleRepository maintenanceScheduleRepository;
    private final NotificationRepository notificationRepository;
    private final NotificationService notificationService;
    private final UserRepository userRepository;
    private final ActivityLogService activityLogService;
    private final ContractService contractService;
    private final UtilityMeterService utilityMeterService;
    private final UtilityBillingPeriodRepository utilityBillingPeriodRepository;

    @Scheduled(cron = "${app.jobs.utility-period-cron:0 0 6 1 * *}", zone = "Asia/Ho_Chi_Minh")
    @Transactional
    public int runMonthlyUtilityPeriodGeneration() {
        int created = utilityMeterService.autoGenerateMonthlyPeriods(LocalDate.now());
        if (created > 0) {
            log.info("Scheduled utility period generator created {} period(s).", created);
        }
        return created;
    }

    @Scheduled(cron = "${app.jobs.utility-reminder-lock-cron:0 0 8 * * *}", zone = "Asia/Ho_Chi_Minh")
    @Transactional
    public int processUtilityPeriodRemindersAndLocks() {
        LocalDateTime now = LocalDateTime.now();
        List<UtilityBillingPeriod> openPeriods = utilityBillingPeriodRepository.findByStatus(UtilityPeriodStatus.OPEN);
        int actions = 0;
        for (UtilityBillingPeriod period : openPeriods) {
            if (!period.isReminderSent() && period.getReminderAt() != null && !period.getReminderAt().isAfter(now)) {
                String title = "Nhắc ghi chỉ số " + period.getUtilityType().name()
                        + " kỳ " + period.getBillingMonth() + "/" + period.getBillingYear();
                String msg = "Kỳ ghi chỉ số kết thúc ngày " + period.getEndDate() + ". Vui lòng hoàn tất ghi và xác nhận.";
                if (period.getAssignedUser() != null) {
                    notificationService.notifyUser(period.getAssignedUser(), title, msg,
                            NotificationType.SYSTEM, "UTILITY_PERIOD", period.getId());
                }
                for (User mgr : userRepository.findActiveByRole(RoleCode.MANAGER)) {
                    notificationService.notifyUser(mgr, title, msg,
                            NotificationType.SYSTEM, "UTILITY_PERIOD", period.getId());
                }
                period.setReminderSent(true);
                utilityBillingPeriodRepository.save(period);
                actions++;
            }
            if (period.getLockAt() != null && !period.getLockAt().isAfter(now)) {
                period.setStatus(UtilityPeriodStatus.LOCKED);
                utilityBillingPeriodRepository.save(period);
                actions++;
            }
        }
        return actions;
    }

    @Scheduled(cron = "${app.jobs.invoice-overdue-cron:0 15 0 * * *}", zone = "Asia/Ho_Chi_Minh")
    @Transactional
    public int runOverdueInvoiceSweep() {
        int updated = financeService.markOverdueInvoices();
        if (updated > 0) {
            log.info("Scheduled overdue invoice sweep updated {} invoice(s).", updated);
        }
        return updated;
    }

    @Scheduled(cron = "${app.jobs.complaint-sla-cron:0 0 * * * *}", zone = "Asia/Ho_Chi_Minh")
    @Transactional
    public int scanOverdueComplaintSla() {
        LocalDateTime now = LocalDateTime.now();
        List<ComplaintStatus> openStatuses = List.of(
                ComplaintStatus.PENDING,
                ComplaintStatus.CONFIRMED,
                ComplaintStatus.ASSIGNED,
                ComplaintStatus.IN_PROGRESS,
                ComplaintStatus.WAITING_RESIDENT
        );

        List<Complaint> openComplaints = complaintRepository.findOpenWithDetails(openStatuses);
        List<User> managers = userRepository.findActiveByRole(RoleCode.MANAGER);
        int alertedCount = 0;

        for (Complaint complaint : openComplaints) {
            LocalDateTime deadline = complaint.getDueDate() != null
                    ? complaint.getDueDate()
                    : computeDefaultSlaDeadline(complaint.getCreatedAt(), complaint.getPriority());
            if (deadline == null || !deadline.isBefore(now)) {
                continue;
            }

            String title = "Cảnh báo quá hạn SLA: " + complaint.getCode();
            String message = "Phản ánh " + complaint.getCode() + " (căn hộ "
                    + complaint.getApartment().getApartmentCode() + ", mức "
                    + complaint.getPriority().name() + ") đã vượt hạn xử lý SLA.";

            boolean notifiedAny = false;
            for (User manager : managers) {
                if (!notificationRepository.existsByUserIdAndTitle(manager.getId(), title)) {
                    notificationService.notifyUser(manager, title, message,
                            NotificationType.COMPLAINT, "COMPLAINT", complaint.getId());
                    notifiedAny = true;
                }
            }

            var currentAssignmentOpt = assignmentRepository.findByComplaintIdAndCurrentTrue(complaint.getId());
            if (currentAssignmentOpt.isPresent()) {
                User tech = currentAssignmentOpt.get().getTechnician();
                if (!notificationRepository.existsByUserIdAndTitle(tech.getId(), title)) {
                    notificationService.notifyUser(tech, title, message,
                            NotificationType.COMPLAINT, "COMPLAINT", complaint.getId());
                    notifiedAny = true;
                }
            }

            if (notifiedAny) {
                alertedCount++;
                activityLogService.log(null, "SYSTEM", "SLA_OVERDUE_ALERT",
                        "COMPLAINT", complaint.getId(),
                        "Cảnh báo quá hạn SLA cho phản ánh " + complaint.getCode());
            }
        }
        if (alertedCount > 0) {
            log.info("Scheduled SLA monitor flagged {} overdue complaint(s).", alertedCount);
        }
        return alertedCount;
    }

    @Scheduled(cron = "${app.jobs.maintenance-reminder-cron:0 30 7 * * *}", zone = "Asia/Ho_Chi_Minh")
    @Transactional
    public int scanUpcomingMaintenanceSchedules() {
        LocalDate deadline = LocalDate.now().plusDays(3);
        List<MaintenanceSchedule> due = maintenanceScheduleRepository.findDueSchedules(deadline);
        List<User> managers = userRepository.findActiveByRole(RoleCode.MANAGER);
        int notified = 0;

        for (MaintenanceSchedule schedule : due) {
            String title = "Nhắc lịch bảo trì (" + schedule.getNextDueDate() + "): " + schedule.getAsset().getCode();
            String msg = "Thiết bị " + schedule.getAsset().getName() + " có lịch \""
                    + schedule.getTitle() + "\" đến hạn ngày " + schedule.getNextDueDate() + ".";
            boolean sent = false;
            if (schedule.getAssignedTechnician() != null
                    && !notificationRepository.existsByUserIdAndTitle(schedule.getAssignedTechnician().getId(), title)) {
                notificationService.notifyUser(schedule.getAssignedTechnician(), title, msg,
                        NotificationType.SYSTEM, "MAINTENANCE_SCHEDULE", schedule.getId());
                sent = true;
            }
            for (User manager : managers) {
                if (!notificationRepository.existsByUserIdAndTitle(manager.getId(), title)) {
                    notificationService.notifyUser(manager, title, msg,
                            NotificationType.SYSTEM, "MAINTENANCE_SCHEDULE", schedule.getId());
                    sent = true;
                }
            }
            if (sent) {
                notified++;
            }
        }
        return notified;
    }

    @Scheduled(cron = "${app.jobs.contract-expiry-cron:0 0 8 * * *}", zone = "Asia/Ho_Chi_Minh")
    @Transactional
    public int runContractExpiryAndAlertSweep() {
        int changed = contractService.sweepExpiredAndExpiringContracts();
        if (changed > 0) {
            log.info("Scheduled contract sweep updated/alerted {} contract(s).", changed);
        }
        return changed;
    }

    public static LocalDateTime computeDefaultSlaDeadline(LocalDateTime createdAt, ComplaintPriority priority) {
        if (createdAt == null) {
            return null;
        }
        ComplaintPriority eff = priority != null ? priority : ComplaintPriority.MEDIUM;
        return switch (eff) {
            case URGENT -> createdAt.plusHours(4);
            case HIGH -> createdAt.plusHours(24);
            case MEDIUM -> createdAt.plusHours(48);
            case LOW -> createdAt.plusHours(72);
        };
    }
}
