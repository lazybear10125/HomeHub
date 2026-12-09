package com.buildingcare.controller;

import com.buildingcare.common.ApiResponse;
import com.buildingcare.config.AiProperties;
import com.buildingcare.config.GoogleSheetsProperties;
import com.buildingcare.dto.integrations.GoogleSheetsDtos;
import com.buildingcare.service.ai.LlmProviderClient;
import com.buildingcare.service.integrations.GoogleSheetsClient;
import com.buildingcare.service.integrations.GoogleSheetsSyncService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/integrations")
@RequiredArgsConstructor
public class IntegrationHealthController {

    private final AiProperties aiProperties;
    private final LlmProviderClient llmProviderClient;
    private final GoogleSheetsProperties googleSheetsProperties;
    private final GoogleSheetsClient googleSheetsClient;
    private final GoogleSheetsSyncService googleSheetsSyncService;

    /**
     * Safe configuration snapshot for ADMIN. Never exposes GEMINI_API_KEY or Service Account private_key/JSON.
     */
    @GetMapping("/status")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<Map<String, Object>> getIntegrationsStatus() {
        boolean geminiConfigured = llmProviderClient.isConfigured();
        Map<String, Object> gemini = new LinkedHashMap<>();
        gemini.put("enabled", aiProperties.isEnabled());
        gemini.put("configured", geminiConfigured);
        gemini.put("provider", aiProperties.getProvider());
        gemini.put("model", aiProperties.getModel());
        gemini.put("fallbackModel", aiProperties.getFallbackModel());
        gemini.put("timeoutMs", aiProperties.getTimeoutMs());
        gemini.put("message", geminiConfigured
                ? "Đã cấu hình Gemini API Key và Model (" + aiProperties.getModel() + ")"
                : "Chưa cấu hình GEMINI_API_KEY hoặc AI đang tắt");

        GoogleSheetsDtos.StatusOverviewDto sheetsOverview = googleSheetsSyncService.getOverview();
        Map<String, Object> googleSheets = new LinkedHashMap<>();
        googleSheets.put("enabled", sheetsOverview.isEnabled());
        googleSheets.put("credentialsConfigured", sheetsOverview.isCredentialsConfigured());
        googleSheets.put("connected", sheetsOverview.isConnected());
        googleSheets.put("accessStatus", sheetsOverview.getAccessStatus());
        googleSheets.put("accessMessage", sheetsOverview.getAccessMessage());
        googleSheets.put("spreadsheetId", sheetsOverview.getSpreadsheetId());
        googleSheets.put("spreadsheetIdSource", sheetsOverview.getSpreadsheetIdSource());
        googleSheets.put("serviceAccountEmail", sheetsOverview.getServiceAccountEmail());
        googleSheets.put("syncMode", sheetsOverview.getSyncMode());
        googleSheets.put("sheetCount", sheetsOverview.getSheetCount());

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("gemini", gemini);
        payload.put("googleSheets", googleSheets);
        payload.put("checkedAt", LocalDateTime.now());
        return ApiResponse.ok(payload);
    }

    /**
     * Live connection test against real Google Gemini, Google Sheets API and Google Drive API.
     * Never returns fake success and never exposes credentials.
     */
    @PostMapping("/test-all")
    @PreAuthorize("hasRole('ADMIN')")
    public ApiResponse<Map<String, Object>> testAllConnections() {
        LlmProviderClient.ConnectionCheckResult geminiCheck = llmProviderClient.verifyConnection();

        Map<String, Object> gemini = new LinkedHashMap<>();
        gemini.put("enabled", aiProperties.isEnabled());
        gemini.put("configured", geminiCheck.configured());
        gemini.put("connected", geminiCheck.connected());
        gemini.put("model", geminiCheck.model());
        gemini.put("fallbackModel", geminiCheck.fallbackModel());
        gemini.put("latencyMs", geminiCheck.latencyMs());
        gemini.put("message", geminiCheck.message());

        Map<String, Object> googleSheets = testGoogleSheetsLive();
        boolean sheetsConnected = Boolean.TRUE.equals(googleSheets.get("connected"));

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("gemini", gemini);
        payload.put("googleSheets", googleSheets);
        payload.put("allHealthy", geminiCheck.connected() && sheetsConnected);
        payload.put("checkedAt", LocalDateTime.now());
        return ApiResponse.ok(payload);
    }

    private Map<String, Object> testGoogleSheetsLive() {
        Map<String, Object> result = new LinkedHashMap<>();
        boolean credsConfigured = googleSheetsClient.isCredentialsConfigured();
        String saEmail = googleSheetsClient.getServiceAccountEmail();
        String spreadsheetId = resolveSpreadsheetId();

        result.put("enabled", googleSheetsProperties.isEnabled());
        result.put("credentialsConfigured", credsConfigured);
        result.put("serviceAccountEmail", saEmail);
        result.put("spreadsheetId", spreadsheetId);

        if (!credsConfigured) {
            result.put("connected", false);
            result.put("sheetsApiConnected", false);
            result.put("driveApiConnected", false);
            result.put("editorVerified", false);
            result.put("accessStatus", "NO_CREDENTIALS");
            result.put("latencyMs", 0L);
            result.put("message", "Chưa cấu hình GOOGLE_SERVICE_ACCOUNT_JSON hoặc GOOGLE_APPLICATION_CREDENTIALS");
            return result;
        }
        if (spreadsheetId == null) {
            result.put("connected", false);
            result.put("sheetsApiConnected", false);
            result.put("driveApiConnected", false);
            result.put("editorVerified", false);
            result.put("accessStatus", "NOT_FOUND");
            result.put("latencyMs", 0L);
            result.put("message", "Chưa cấu hình GOOGLE_SHEETS_SPREADSHEET_ID");
            return result;
        }

        long startNs = System.nanoTime();
        try {
            googleSheetsClient.invalidateMetadataCache(spreadsheetId);
            GoogleSheetsClient.SpreadsheetMetadata meta = googleSheetsClient.fetchSpreadsheetMetadata(spreadsheetId);
            GoogleSheetsClient.DriveAccessCheck driveCheck = googleSheetsClient.checkDriveEditorAccess(spreadsheetId);
            long latencyMs = Math.max(1L, (System.nanoTime() - startNs) / 1_000_000L);

            boolean editorOk = !driveCheck.driveApiAvailable() || driveCheck.canEdit();
            result.put("connected", editorOk);
            result.put("sheetsApiConnected", true);
            result.put("driveApiConnected", driveCheck.driveApiAvailable());
            result.put("editorVerified", editorOk);
            result.put("accessStatus", editorOk ? "EDITOR_VERIFIED" : "PERMISSION_DENIED");
            result.put("spreadsheetTitle", meta.title());
            result.put("tabCount", meta.sheetTitles().size());
            result.put("latencyMs", latencyMs);
            result.put("message", editorOk
                    ? "Kết nối thành công tới '" + meta.title() + "' (" + meta.sheetTitles().size() + " tabs). " + driveCheck.detail()
                    : driveCheck.detail());
        } catch (Exception ex) {
            long latencyMs = Math.max(1L, (System.nanoTime() - startNs) / 1_000_000L);
            String msg = ex.getMessage() != null ? ex.getMessage() : "Không thể kết nối Google Sheets API";
            String accessStatus = msg.contains("403") ? "PERMISSION_DENIED" : (msg.contains("404") ? "NOT_FOUND" : "ERROR");
            result.put("connected", false);
            result.put("sheetsApiConnected", false);
            result.put("driveApiConnected", false);
            result.put("editorVerified", false);
            result.put("accessStatus", accessStatus);
            result.put("latencyMs", latencyMs);
            result.put("message", msg);
        }
        return result;
    }

    private String resolveSpreadsheetId() {
        try {
            GoogleSheetsDtos.StatusOverviewDto ov = googleSheetsSyncService.getOverview();
            if (ov.getSpreadsheetId() != null && !ov.getSpreadsheetId().isBlank()) {
                return ov.getSpreadsheetId().trim();
            }
        } catch (Exception ignored) {
        }
        String envId = googleSheetsProperties.getSpreadsheetId();
        return (envId != null && !envId.isBlank()) ? envId.trim() : null;
    }
}
