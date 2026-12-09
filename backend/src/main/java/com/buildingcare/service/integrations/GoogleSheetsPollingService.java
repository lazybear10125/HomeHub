package com.buildingcare.service.integrations;

import com.buildingcare.config.GoogleSheetsProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class GoogleSheetsPollingService {

    private final GoogleSheetsProperties properties;
    private final GoogleSheetsSyncService syncService;
    private final GoogleSheetsClient sheetsClient;

    @Scheduled(fixedDelayString = "${app.jobs.google-sheets-queue-ms:60000}")
    public void runOutboxWorker() {
        if (!sheetsClient.isCredentialsConfigured()) {
            return;
        }
        try {
            int count = syncService.processOutboxQueue(properties.getBatchSize());
            if (count > 0) {
                log.info("Google Sheets outbox worker synced {} pending record(s).", count);
            }
        } catch (Exception ex) {
            log.warn("Non-fatal Google Sheets outbox worker error: {}", ex.getMessage());
        }
    }

    @Scheduled(fixedDelayString = "${app.jobs.google-sheets-scheduled-ms:30000}")
    public void runScheduledSync() {
        if (!sheetsClient.isCredentialsConfigured()) {
            return;
        }
        try {
            int count = syncService.runScheduledSyncIfDue();
            if (count > 0) {
                log.info("Google Sheets scheduled sync completed across {} module(s).", count);
            }
        } catch (Exception ex) {
            log.warn("Non-fatal Google Sheets scheduled sync error: {}", ex.getMessage());
        }
    }
}
