package com.buildingcare.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

@Slf4j
@Service
@RequiredArgsConstructor
public class ScheduledOperationsCoordinator {

    public static final ZoneId VIETNAM_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
    private static final String SETTING_LAST_RUN_DATE = "LAST_DAILY_JOBS_RUN_DATE";
    private static final String SETTING_LAST_RUN_AT = "LAST_DAILY_JOBS_RUN_AT";

    private final ScheduledOperationsService scheduledOperationsService;
    private final ResidencyVerificationService residencyVerificationService;
    private final SettingService settingService;
    private final AtomicBoolean running = new AtomicBoolean(false);

    @Value("${app.jobs.catchup-on-startup:true}")
    private boolean catchupOnStartup;

    @EventListener(ApplicationReadyEvent.class)
    public void catchUpMissedJobsOnStartup() {
        if (!catchupOnStartup) {
            return;
        }
        try {
            Map<String, Object> result = runDailyOperationsIfDue(false);
            if (Boolean.TRUE.equals(result.get("executed"))) {
                log.info("Startup missed-job catchup completed: {}", result);
            }
        } catch (RuntimeException ex) {
            log.warn("Startup missed-job catchup skipped/failed safely: {}", ex.getMessage());
        }
    }

    public Map<String, Object> runDailyOperationsIfDue(boolean force) {
        String todayStr = LocalDate.now(VIETNAM_ZONE).toString();
        String lastRunDate = settingService.getValue(SETTING_LAST_RUN_DATE, "");
        if (!force && todayStr.equals(lastRunDate)) {
            return Map.of(
                    "executed", false,
                    "skipped", true,
                    "reason", "Already executed for " + todayStr,
                    "lastRunDate", lastRunDate,
                    "lastRunAt", settingService.getValue(SETTING_LAST_RUN_AT, "")
            );
        }

        if (!running.compareAndSet(false, true)) {
            return Map.of(
                    "executed", false,
                    "skipped", true,
                    "reason", "Another job execution is currently in progress"
            );
        }

        try {
            // Re-check after acquiring lock
            lastRunDate = settingService.getValue(SETTING_LAST_RUN_DATE, "");
            if (!force && todayStr.equals(lastRunDate)) {
                return Map.of(
                        "executed", false,
                        "skipped", true,
                        "reason", "Already executed for " + todayStr,
                        "lastRunDate", lastRunDate
                );
            }

            int expiredTenancies = residencyVerificationService.expireOverdueTenancies();
            int overdueInvoices = scheduledOperationsService.runOverdueInvoiceSweep();
            int slaFlags = scheduledOperationsService.scanOverdueComplaintSla();
            int maintenanceReminders = scheduledOperationsService.scanUpcomingMaintenanceSchedules();
            int utilityReminders = scheduledOperationsService.processUtilityPeriodRemindersAndLocks();
            int contractAlerts = scheduledOperationsService.runContractExpiryAndAlertSweep();
            int monthlyPeriods = LocalDate.now(VIETNAM_ZONE).getDayOfMonth() == 1
                    ? scheduledOperationsService.runMonthlyUtilityPeriodGeneration()
                    : 0;

            String nowStr = LocalDateTime.now(VIETNAM_ZONE).toString();
            settingService.upsertInternal(SETTING_LAST_RUN_DATE, todayStr, "Ngày chạy gần nhất của daily scheduled jobs (Asia/Ho_Chi_Minh)");
            settingService.upsertInternal(SETTING_LAST_RUN_AT, nowStr, "Thời điểm chạy gần nhất của daily scheduled jobs (Asia/Ho_Chi_Minh)");

            Map<String, Object> summary = new LinkedHashMap<>();
            summary.put("executed", true);
            summary.put("skipped", false);
            summary.put("timezone", VIETNAM_ZONE.getId());
            summary.put("runDate", todayStr);
            summary.put("runAt", nowStr);
            summary.put("expiredTenancies", expiredTenancies);
            summary.put("overdueInvoices", overdueInvoices);
            summary.put("slaFlags", slaFlags);
            summary.put("maintenanceReminders", maintenanceReminders);
            summary.put("utilityReminders", utilityReminders);
            summary.put("contractAlerts", contractAlerts);
            summary.put("monthlyPeriods", monthlyPeriods);
            return summary;
        } finally {
            running.set(false);
        }
    }
}
