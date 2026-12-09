package com.buildingcare.service.integrations;

import com.buildingcare.config.GoogleSheetsProperties;
import com.buildingcare.exception.BusinessException;
import com.buildingcare.exception.ServiceUnavailableException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.*;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriUtils;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Component
@RequiredArgsConstructor
public class HttpGoogleSheetsClient implements GoogleSheetsClient {

    private static final String SHEETS_SCOPE = "https://www.googleapis.com/auth/spreadsheets";
    private static final String DRIVE_METADATA_SCOPE = "https://www.googleapis.com/auth/drive.metadata.readonly";
    private static final String DRIVE_FILES_API = "https://www.googleapis.com/drive/v3/files";
    private static final List<String> RENDER_SECRET_FALLBACK_PATHS = List.of(
            "/etc/secrets/google-service-account.json",
            "/etc/secrets/GOOGLE_SERVICE_ACCOUNT_JSON",
            "/etc/secrets/service-account.json"
    );

    private final GoogleSheetsProperties properties;
    private final ObjectMapper objectMapper;

    private volatile String cachedAccessToken;
    private volatile Instant tokenExpiresAt = Instant.EPOCH;
    private final Map<String, CachedMeta> metadataCache = new ConcurrentHashMap<>();

    private record CachedMeta(SpreadsheetMetadata meta, Instant expiresAt) {}

    @Override
    public boolean isCredentialsConfigured() {
        String json = resolveServiceAccountJson();
        return json != null && !json.isBlank() && json.trim().startsWith("{");
    }

    @Override
    public String getServiceAccountEmail() {
        String json = resolveServiceAccountJson();
        if (json != null && !json.isBlank()) {
            try {
                JsonNode sa = objectMapper.readTree(json);
                String email = sa.path("client_email").asText("");
                if (!email.isBlank()) {
                    return email.trim();
                }
            } catch (Exception ignored) {
            }
        }
        String configuredEmail = properties.getServiceAccountEmail();
        return (configuredEmail != null && !configuredEmail.isBlank()) ? configuredEmail.trim() : null;
    }

    private String resolveServiceAccountJson() {
        String fromRaw = readJsonOrFile(properties.getServiceAccountJson());
        if (fromRaw != null) {
            return fromRaw;
        }
        String appCreds = properties.getApplicationCredentials();
        if (appCreds == null || appCreds.isBlank()) {
            appCreds = System.getenv("GOOGLE_APPLICATION_CREDENTIALS");
        }
        String fromPath = readJsonOrFile(appCreds);
        if (fromPath != null) {
            return fromPath;
        }
        for (String fallbackPath : RENDER_SECRET_FALLBACK_PATHS) {
            String candidate = readJsonOrFile(fallbackPath);
            if (candidate != null) {
                return candidate;
            }
        }
        return null;
    }

    private String readJsonOrFile(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        if ((trimmed.startsWith("\"") && trimmed.endsWith("\""))
                || (trimmed.startsWith("'") && trimmed.endsWith("'"))) {
            trimmed = trimmed.substring(1, trimmed.length() - 1).trim();
        }
        if (trimmed.startsWith("{")) {
            return trimmed;
        }
        try {
            Path p = Path.of(trimmed);
            if (Files.isRegularFile(p) && Files.isReadable(p)) {
                String content = Files.readString(p, StandardCharsets.UTF_8).trim();
                if (content.startsWith("{")) {
                    return content;
                }
            }
        } catch (Exception ignored) {
        }
        // Support base64-encoded service account JSON (common in cloud env var dashboards)
        if (!trimmed.contains(" ") && !trimmed.contains("/") && !trimmed.contains("\\") && trimmed.length() > 64) {
            try {
                String decoded = new String(Base64.getDecoder().decode(trimmed), StandardCharsets.UTF_8).trim();
                if (decoded.startsWith("{")) {
                    return decoded;
                }
            } catch (IllegalArgumentException ignored) {
            }
        }
        return null;
    }

    @Override
    public void invalidateMetadataCache(String spreadsheetId) {
        if (spreadsheetId != null && !spreadsheetId.isBlank()) {
            metadataCache.remove(spreadsheetId.trim());
        } else {
            metadataCache.clear();
        }
    }

    @Override
    public SpreadsheetMetadata fetchSpreadsheetMetadata(String spreadsheetId) {
        String sid = requireSpreadsheetId(spreadsheetId);
        CachedMeta cached = metadataCache.get(sid);
        if (cached != null && Instant.now().isBefore(cached.expiresAt())) {
            return cached.meta();
        }
        String url = baseUrl() + "/" + encodePath(sid) + "?fields=properties.title,sheets.properties.title";
        JsonNode root = exchangeJson(url, HttpMethod.GET, null);
        String title = root.path("properties").path("title").asText("HOMEHUB - BUILDING MANAGEMENT");
        List<String> sheetTitles = new ArrayList<>();
        for (JsonNode sheet : root.path("sheets")) {
            String t = sheet.path("properties").path("title").asText(null);
            if (t != null) sheetTitles.add(t);
        }
        SpreadsheetMetadata meta = new SpreadsheetMetadata(sid, title, sheetTitles);
        metadataCache.put(sid, new CachedMeta(meta, Instant.now().plusSeconds(30)));
        return meta;
    }

    @Override
    public DriveAccessCheck checkDriveEditorAccess(String spreadsheetId) {
        String sid = requireSpreadsheetId(spreadsheetId);
        String token = getAccessToken();
        String url = DRIVE_FILES_API + "/" + encodePath(sid)
                + "?fields=id,name,capabilities(canEdit,canReadRevisions)&supportsAllDrives=true";
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        try {
            ResponseEntity<String> resp = buildRestTemplate().exchange(
                    URI.create(url), HttpMethod.GET, new HttpEntity<>(headers), String.class);
            JsonNode root = objectMapper.readTree(resp.getBody() != null ? resp.getBody() : "{}");
            boolean canEdit = root.path("capabilities").path("canEdit").asBoolean(false);
            String detail = canEdit
                    ? "Google Drive API xác nhận quyền Editor (canEdit=true)"
                    : "Service Account chỉ có quyền Xem trên Google Drive (canEdit=false). Hãy cấp quyền Editor.";
            return new DriveAccessCheck(true, canEdit, detail);
        } catch (HttpStatusCodeException ex) {
            int status = ex.getStatusCode().value();
            String body = ex.getResponseBodyAsString() != null ? ex.getResponseBodyAsString() : "";
            if (status == 403 && (body.contains("accessNotConfigured") || body.contains("Drive API has not been used"))) {
                return new DriveAccessCheck(false, true,
                        "Google Drive API chưa bật trên Google Cloud Console; kết nối Google Sheets API hoạt động bình thường.");
            }
            if (status == 403) {
                return new DriveAccessCheck(true, false,
                        "Google Drive API từ chối quyền truy cập (403). Vui lòng kiểm tra chia sẻ quyền Editor.");
            }
            if (status == 404) {
                throw new ServiceUnavailableException(
                        "Không tìm thấy Spreadsheet trên Google Drive (404). Kiểm tra GOOGLE_SHEETS_SPREADSHEET_ID.");
            }
            return new DriveAccessCheck(false, true, "Không thể kiểm tra Google Drive API (HTTP " + status + ")");
        } catch (ServiceUnavailableException ex) {
            throw ex;
        } catch (Exception ex) {
            return new DriveAccessCheck(false, true, "Không thể kiểm tra Google Drive API: " + ex.getMessage());
        }
    }

    @Override
    public void ensureSheetExists(String spreadsheetId, String sheetTitle) {
        SpreadsheetMetadata meta = fetchSpreadsheetMetadata(spreadsheetId);
        if (meta.sheetTitles().contains(sheetTitle)) {
            return;
        }
        String url = baseUrl() + "/" + encodePath(meta.spreadsheetId()) + ":batchUpdate";
        Map<String, Object> body = Map.of(
                "requests", List.of(Map.of(
                        "addSheet", Map.of("properties", Map.of("title", sheetTitle))
                ))
        );
        exchangeJson(url, HttpMethod.POST, body);
        metadataCache.remove(meta.spreadsheetId());
    }

    @Override
    public void ensureSheetsExistBatch(String spreadsheetId, List<String> sheetTitles) {
        if (sheetTitles == null || sheetTitles.isEmpty()) {
            return;
        }
        SpreadsheetMetadata meta = fetchSpreadsheetMetadata(spreadsheetId);
        List<Map<String, Object>> requests = new ArrayList<>();
        for (String title : sheetTitles) {
            if (title != null && !title.isBlank() && !meta.sheetTitles().contains(title)) {
                requests.add(Map.of("addSheet", Map.of("properties", Map.of("title", title))));
            }
        }
        if (requests.isEmpty()) {
            return;
        }
        String url = baseUrl() + "/" + encodePath(meta.spreadsheetId()) + ":batchUpdate";
        exchangeJson(url, HttpMethod.POST, Map.of("requests", requests));
        metadataCache.remove(meta.spreadsheetId());
    }

    @Override
    public Map<String, List<List<String>>> readMultipleSheetValues(String spreadsheetId, List<String> sheetTitles) {
        Map<String, List<List<String>>> result = new LinkedHashMap<>();
        if (sheetTitles == null || sheetTitles.isEmpty()) {
            return result;
        }
        String sid = requireSpreadsheetId(spreadsheetId);
        StringBuilder sb = new StringBuilder(baseUrl())
                .append("/").append(encodePath(sid))
                .append("/values:batchGet");
        for (int i = 0; i < sheetTitles.size(); i++) {
            String range = "'" + sheetTitles.get(i).replace("'", "''") + "'!A1:ZZ";
            sb.append(i == 0 ? "?" : "&")
              .append("ranges=")
              .append(UriUtils.encodeQueryParam(range, StandardCharsets.UTF_8));
        }
        JsonNode root = exchangeJson(sb.toString(), HttpMethod.GET, null);
        JsonNode valueRanges = root.path("valueRanges");
        for (int i = 0; i < sheetTitles.size(); i++) {
            String title = sheetTitles.get(i);
            List<List<String>> rows = new ArrayList<>();
            if (valueRanges.isArray() && i < valueRanges.size()) {
                for (JsonNode rowNode : valueRanges.get(i).path("values")) {
                    List<String> row = new ArrayList<>();
                    for (JsonNode cell : rowNode) {
                        row.add(cell.asText(""));
                    }
                    rows.add(row);
                }
            }
            result.put(title, rows);
        }
        return result;
    }

    @Override
    public List<List<String>> readSheetValues(String spreadsheetId, String sheetTitle) {
        String sid = requireSpreadsheetId(spreadsheetId);
        ensureSheetExists(sid, sheetTitle);
        String range = "'" + sheetTitle.replace("'", "''") + "'!A1:ZZ";
        String url = baseUrl() + "/" + encodePath(sid) + "/values/" + encodePath(range);
        JsonNode root = exchangeJson(url, HttpMethod.GET, null);
        List<List<String>> rows = new ArrayList<>();
        for (JsonNode rowNode : root.path("values")) {
            List<String> row = new ArrayList<>();
            for (JsonNode cell : rowNode) {
                row.add(cell.asText(""));
            }
            rows.add(row);
        }
        return rows;
    }

    @Override
    public void writeSheetValues(String spreadsheetId, String sheetTitle, List<List<Object>> rows) {
        String sid = requireSpreadsheetId(spreadsheetId);
        ensureSheetExists(sid, sheetTitle);
        String range = "'" + sheetTitle.replace("'", "''") + "'!A1";
        String clearUrl = baseUrl() + "/" + encodePath(sid) + "/values/" + encodePath("'" + sheetTitle.replace("'", "''") + "'!A1:ZZ") + ":clear";
        exchangeJson(clearUrl, HttpMethod.POST, Map.of());
        if (rows != null && !rows.isEmpty()) {
            updateRowRange(sid, range, rows);
        }
    }

    @Override
    public void updateRowRange(String spreadsheetId, String rangeA1, List<List<Object>> rows) {
        String sid = requireSpreadsheetId(spreadsheetId);
        String url = baseUrl() + "/" + encodePath(sid) + "/values/" + encodePath(rangeA1) + "?valueInputOption=RAW";
        Map<String, Object> body = Map.of(
                "range", rangeA1,
                "majorDimension", "ROWS",
                "values", rows
        );
        exchangeJson(url, HttpMethod.PUT, body);
    }

    @Override
    public void updateMultipleRowRanges(String spreadsheetId, Map<String, List<List<Object>>> rangeRows) {
        if (rangeRows == null || rangeRows.isEmpty()) {
            return;
        }
        String sid = requireSpreadsheetId(spreadsheetId);
        List<Map<String, Object>> data = new ArrayList<>();
        for (Map.Entry<String, List<List<Object>>> e : rangeRows.entrySet()) {
            data.add(Map.of(
                    "range", e.getKey(),
                    "majorDimension", "ROWS",
                    "values", e.getValue()
            ));
        }
        String url = baseUrl() + "/" + encodePath(sid) + "/values:batchUpdate";
        exchangeJson(url, HttpMethod.POST, Map.of(
                "valueInputOption", "RAW",
                "data", data
        ));
    }

    public void deleteSheetIfExists(String spreadsheetId, String sheetTitle) {
        String sid = requireSpreadsheetId(spreadsheetId);
        String metaUrl = baseUrl() + "/" + encodePath(sid) + "?fields=sheets.properties(sheetId,title)";
        JsonNode root = exchangeJson(metaUrl, HttpMethod.GET, null);
        Integer sheetId = null;
        for (JsonNode sheet : root.path("sheets")) {
            String title = sheet.path("properties").path("title").asText("");
            if (sheetTitle.equals(title)) {
                sheetId = sheet.path("properties").path("sheetId").asInt();
                break;
            }
        }
        if (sheetId == null) {
            return;
        }
        String url = baseUrl() + "/" + encodePath(sid) + ":batchUpdate";
        Map<String, Object> body = Map.of(
                "requests", List.of(Map.of(
                        "deleteSheet", Map.of("sheetId", sheetId)
                ))
        );
        exchangeJson(url, HttpMethod.POST, body);
        metadataCache.remove(sid);
    }

    protected RestTemplate buildRestTemplate() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(10_000);
        factory.setReadTimeout(25_000);
        return new RestTemplate(factory);
    }

    private JsonNode exchangeJson(String url, HttpMethod method, Object body) {
        String token = getAccessToken();
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        headers.setContentType(MediaType.APPLICATION_JSON);

        int maxAttempts = 3;
        for (int attempt = 1; attempt <= maxAttempts; attempt++) {
            try {
                String jsonBody = body != null ? objectMapper.writeValueAsString(body) : null;
                ResponseEntity<String> resp = buildRestTemplate().exchange(
                        URI.create(url), method, new HttpEntity<>(jsonBody, headers), String.class);
                if (resp.getBody() == null || resp.getBody().isBlank()) {
                    return objectMapper.createObjectNode();
                }
                return objectMapper.readTree(resp.getBody());
            } catch (HttpStatusCodeException ex) {
                int statusCode = ex.getStatusCode().value();
                if ((statusCode == 429 || statusCode == 503) && attempt < maxAttempts) {
                    long sleepMs = attempt * 3000L;
                    log.warn("Google Sheets API HTTP {} on {} {} (attempt {}/{}), retrying in {}ms",
                            statusCode, method, url, attempt, maxAttempts, sleepMs);
                    try {
                        Thread.sleep(sleepMs);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        throw new ServiceUnavailableException("Bị gián đoạn khi chờ Google Sheets API");
                    }
                    continue;
                }
                log.warn("Google Sheets API HTTP {} on {} {}: {}", statusCode, method, url, ex.getResponseBodyAsString());
                if (statusCode == 403) {
                    String email = getServiceAccountEmail();
                    String hint = email != null
                            ? "Vui lòng chia sẻ Google Sheet với quyền Editor cho email Service Account: " + email
                            : "Vui lòng chia sẻ Google Sheet với quyền Editor cho email Service Account (client_email).";
                    throw new ServiceUnavailableException("Google Sheets API từ chối quyền truy cập (403). " + hint);
                }
                if (statusCode == 404) {
                    throw new ServiceUnavailableException(
                            "Không tìm thấy Google Spreadsheet hoặc sheet/tab tương ứng (404). Kiểm tra GOOGLE_SHEETS_SPREADSHEET_ID.");
                }
                if (statusCode == 429) {
                    throw new ServiceUnavailableException("Google Sheets API tạm thời vượt giới hạn tần suất (429). Vui lòng thử lại sau vài giây.");
                }
                throw new ServiceUnavailableException("Google Sheets API trả về lỗi HTTP " + statusCode + ".");
            } catch (RestClientException ex) {
                log.warn("Google Sheets API HTTP error on {} {}: {}", method, url, ex.getMessage());
                throw new ServiceUnavailableException("Không thể kết nối tới Google Sheets API: " + ex.getMessage());
            } catch (Exception ex) {
                throw new ServiceUnavailableException("Lỗi xử lý dữ liệu Google Sheets API");
            }
        }
        throw new ServiceUnavailableException("Không thể kết nối tới Google Sheets API sau nhiều lần thử");
    }

    private synchronized String getAccessToken() {
        if (!isCredentialsConfigured()) {
            throw new ServiceUnavailableException(
                    "Chưa cấu hình GOOGLE_SERVICE_ACCOUNT_JSON. Vui lòng xem hướng dẫn thiết lập Google Cloud.");
        }
        Instant now = Instant.now();
        if (cachedAccessToken != null && now.isBefore(tokenExpiresAt.minusSeconds(60))) {
            return cachedAccessToken;
        }

        try {
            String saJson = resolveServiceAccountJson();
            if (saJson == null || saJson.isBlank()) {
                throw new ServiceUnavailableException("Chưa cấu hình GOOGLE_SERVICE_ACCOUNT_JSON hợp lệ");
            }
            JsonNode sa = objectMapper.readTree(saJson);
            String clientEmail = sa.path("client_email").asText("");
            String privateKeyPem = sa.path("private_key").asText("");
            String tokenUri = sa.path("token_uri").asText(properties.getOauthTokenUrl());
            if (clientEmail.isBlank() || privateKeyPem.isBlank()) {
                throw new ServiceUnavailableException("GOOGLE_SERVICE_ACCOUNT_JSON thiếu client_email hoặc private_key");
            }

            long iat = now.getEpochSecond();
            long exp = iat + 3600;
            String headerB64 = base64Url(objectMapper.writeValueAsBytes(Map.of("alg", "RS256", "typ", "JWT")));
            String claimB64 = base64Url(objectMapper.writeValueAsBytes(Map.of(
                    "iss", clientEmail,
                    "scope", SHEETS_SCOPE + " " + DRIVE_METADATA_SCOPE,
                    "aud", tokenUri,
                    "iat", iat,
                    "exp", exp
            )));
            String signingInput = headerB64 + "." + claimB64;

            PrivateKey privateKey = parsePkcs8Key(privateKeyPem);
            Signature sig = Signature.getInstance("SHA256withRSA");
            sig.initSign(privateKey);
            sig.update(signingInput.getBytes(StandardCharsets.UTF_8));
            String jwt = signingInput + "." + base64Url(sig.sign());

            MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
            form.add("grant_type", "urn:ietf:params:oauth:grant-type:jwt-bearer");
            form.add("assertion", jwt);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
            ResponseEntity<String> resp = buildRestTemplate().postForEntity(tokenUri, new HttpEntity<>(form, headers), String.class);
            JsonNode tokenJson = objectMapper.readTree(resp.getBody());
            String accessToken = tokenJson.path("access_token").asText(null);
            if (accessToken == null || accessToken.isBlank()) {
                throw new ServiceUnavailableException("Google OAuth2 không trả về access_token");
            }
            long expiresIn = tokenJson.path("expires_in").asLong(3500);
            this.cachedAccessToken = accessToken;
            this.tokenExpiresAt = Instant.now().plusSeconds(expiresIn);
            return accessToken;
        } catch (ServiceUnavailableException ex) {
            throw ex;
        } catch (Exception ex) {
            // Never log private key or raw JSON credentials
            log.warn("Failed to acquire Google OAuth2 access token ({})", ex.getClass().getSimpleName());
            throw new ServiceUnavailableException("Không thể xác thực Google Service Account: " + ex.getMessage());
        }
    }

    private PrivateKey parsePkcs8Key(String pem) throws Exception {
        String normalized = pem.replace("\\n", "\n")
                .replace("-----BEGIN PRIVATE KEY-----", "")
                .replace("-----END PRIVATE KEY-----", "")
                .replaceAll("\\s+", "");
        byte[] keyBytes = Base64.getDecoder().decode(normalized);
        return KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(keyBytes));
    }

    private String base64Url(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String baseUrl() {
        return properties.getApiBaseUrl().replaceAll("/+$", "");
    }

    private String requireSpreadsheetId(String spreadsheetId) {
        if (spreadsheetId == null || spreadsheetId.isBlank()) {
            throw new BusinessException("Chưa cấu hình Google Spreadsheet ID");
        }
        return spreadsheetId.trim();
    }

    private String encodePath(String segment) {
        return UriUtils.encodePathSegment(segment, StandardCharsets.UTF_8);
    }
}
