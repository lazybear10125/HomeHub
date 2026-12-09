package com.buildingcare.service.ai;

import com.buildingcare.config.AiProperties;
import com.buildingcare.exception.ServiceUnavailableException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
public class GeminiLlmClient implements LlmProviderClient {

    private static final String PROVIDER_GEMINI = "gemini";
    private static final String NOT_CONFIGURED_MESSAGE =
            "Trợ lý Google Gemini chưa được cấu hình (thiếu GEMINI_API_KEY hoặc đang tắt). Vui lòng nhập thủ công hoặc liên hệ quản trị viên.";
    private static final String INVALID_KEY_MESSAGE =
            "Khóa API Google Gemini không hợp lệ hoặc bị từ chối quyền truy cập. Vui lòng kiểm tra cấu hình GEMINI_API_KEY.";
    private static final String QUOTA_MESSAGE =
            "Google Gemini API đang tạm hết hạn mức (quota) hoặc quá tải. Vui lòng thử lại sau ít phút.";
    private static final String TIMEOUT_MESSAGE =
            "Kết nối tới Google Gemini quá thời gian (timeout) hoặc gián đoạn mạng. Vui lòng thử lại.";
    private static final String UNAVAILABLE_MESSAGE =
            "Trợ lý AI hiện tạm thời không khả dụng. Vui lòng thử lại sau hoặc thực hiện thủ công.";

    private final AiProperties aiProperties;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    @Autowired
    public GeminiLlmClient(AiProperties aiProperties, ObjectMapper objectMapper) {
        this(
                aiProperties,
                objectMapper,
                HttpClient.newBuilder()
                        .connectTimeout(Duration.ofSeconds(10))
                        .build()
        );
    }

    GeminiLlmClient(AiProperties aiProperties, ObjectMapper objectMapper, HttpClient httpClient) {
        this.aiProperties = aiProperties;
        this.objectMapper = objectMapper;
        this.httpClient = httpClient;
    }

    @Override
    public boolean isConfigured() {
        return aiProperties.isEnabled()
                && PROVIDER_GEMINI.equalsIgnoreCase(safeTrim(aiProperties.getProvider()))
                && !safeTrim(aiProperties.getApiKey()).isEmpty()
                && !safeTrim(aiProperties.getModel()).isEmpty()
                && !safeTrim(aiProperties.getBaseUrl()).isEmpty();
    }

    @Override
    public ConnectionCheckResult verifyConnection() {
        String primary = safeTrim(aiProperties.getModel());
        String fallback = safeTrim(aiProperties.getFallbackModel());
        if (!aiProperties.isEnabled()) {
            return new ConnectionCheckResult(false, false, primary, fallback, 0L,
                    "Dịch vụ AI đang tắt (AI_ENABLED=false)");
        }
        if (safeTrim(aiProperties.getApiKey()).isEmpty()) {
            return new ConnectionCheckResult(false, false, primary, fallback, 0L, NOT_CONFIGURED_MESSAGE);
        }
        if (!isConfigured()) {
            return new ConnectionCheckResult(false, false, primary, fallback, 0L,
                    "Thiếu cấu hình provider/model/baseUrl cho Google Gemini");
        }

        long startNs = System.nanoTime();
        try {
            LlmPrompt pingPrompt = new LlmPrompt(
                    "Return JSON with field ok=true.",
                    List.of(new LlmTurn("user", "ping")),
                    Map.of("type", "OBJECT", "properties", Map.of("ok", Map.of("type", "BOOLEAN")), "required", List.of("ok"))
            );
            generateStructuredJson(pingPrompt);
            long latencyMs = Math.max(1L, (System.nanoTime() - startNs) / 1_000_000L);
            return new ConnectionCheckResult(true, true, primary, fallback, latencyMs,
                    "Kết nối Google Gemini API thành công (" + primary + ")");
        } catch (ServiceUnavailableException ex) {
            long latencyMs = Math.max(1L, (System.nanoTime() - startNs) / 1_000_000L);
            return new ConnectionCheckResult(true, false, primary, fallback, latencyMs, ex.getMessage());
        } catch (Exception ex) {
            long latencyMs = Math.max(1L, (System.nanoTime() - startNs) / 1_000_000L);
            return new ConnectionCheckResult(true, false, primary, fallback, latencyMs, UNAVAILABLE_MESSAGE);
        }
    }

    @Override
    public String generateStructuredJson(LlmPrompt prompt) {
        if (!isConfigured()) {
            throw new ServiceUnavailableException(NOT_CONFIGURED_MESSAGE);
        }

        List<String> attempts = buildAttemptModels();
        String payloadJson = serializeRequestBody(prompt);

        return executeWithFallback(attempts, payloadJson);
    }

    @Override
    public LlmVisionResult generateStructuredJsonWithImage(LlmVisionPrompt prompt) {
        if (!isConfigured()) {
            throw new ServiceUnavailableException(NOT_CONFIGURED_MESSAGE);
        }
        List<String> attempts = buildAttemptModels();
        String payloadJson = serializeVisionRequestBody(prompt);

        for (int i = 0; i < attempts.size(); i++) {
            String modelName = attempts.get(i);
            boolean hasMoreAttempts = i < attempts.size() - 1;
            try {
                return new LlmVisionResult(callModel(modelName, payloadJson), modelName);
            } catch (RetryableProviderException ex) {
                log.warn("Gemini vision model '{}' failed transiently (attempt {}/{}): {}",
                        modelName, i + 1, attempts.size(), ex.getMessage());
                if (!hasMoreAttempts) {
                    throw new ServiceUnavailableException(ex.userMessage());
                }
            }
        }
        throw new ServiceUnavailableException(UNAVAILABLE_MESSAGE);
    }

    private String executeWithFallback(List<String> attempts, String payloadJson) {
        for (int i = 0; i < attempts.size(); i++) {
            String modelName = attempts.get(i);
            boolean hasMoreAttempts = i < attempts.size() - 1;
            try {
                return callModel(modelName, payloadJson);
            } catch (RetryableProviderException ex) {
                log.warn("Gemini model '{}' failed transiently (attempt {}/{}): {}",
                        modelName, i + 1, attempts.size(), ex.getMessage());
                if (!hasMoreAttempts) {
                    throw new ServiceUnavailableException(ex.userMessage());
                }
            }
        }
        throw new ServiceUnavailableException(UNAVAILABLE_MESSAGE);
    }

    private List<String> buildAttemptModels() {
        String primary = safeTrim(aiProperties.getModel());
        String fallback = safeTrim(aiProperties.getFallbackModel());
        int boundedRetries = Math.max(0, Math.min(2, aiProperties.getMaxRetries()));
        List<String> attempts = new ArrayList<>();
        attempts.add(primary);
        if (!fallback.isEmpty() && !fallback.equals(primary)) {
            attempts.add(fallback);
        } else {
            for (int i = 0; i < boundedRetries; i++) {
                attempts.add(primary);
            }
        }
        return attempts;
    }

    private String callModel(String modelName, String payloadJson) {
        String baseUrl = safeTrim(aiProperties.getBaseUrl()).replaceAll("/+$", "");
        URI uri = URI.create(baseUrl + "/models/" + modelName + ":generateContent");
        Duration timeout = Duration.ofMillis(Math.max(3000L, aiProperties.getTimeoutMs()));

        HttpRequest request = HttpRequest.newBuilder(uri)
                .timeout(timeout)
                .header("Content-Type", "application/json")
                .header("x-goog-api-key", safeTrim(aiProperties.getApiKey()))
                .POST(HttpRequest.BodyPublishers.ofString(payloadJson))
                .build();

        try {
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            int status = response.statusCode();
            if (status >= 200 && status < 300) {
                return extractTextContent(response.body());
            }
            if (status == 429) {
                throw new RetryableProviderException("HTTP 429", QUOTA_MESSAGE);
            }
            if (status == 404 || status >= 500) {
                throw new RetryableProviderException("HTTP " + status, UNAVAILABLE_MESSAGE);
            }
            if (status == 401 || status == 403) {
                log.error("Gemini API rejected credentials for model '{}' with HTTP status {}", modelName, status);
                throw new ServiceUnavailableException(INVALID_KEY_MESSAGE);
            }
            if (status == 400) {
                String bodyLower = response.body() != null ? response.body().toLowerCase() : "";
                if (bodyLower.contains("api_key") || bodyLower.contains("api key") || bodyLower.contains("permission")) {
                    log.error("Gemini API rejected API key for model '{}' with HTTP status 400", modelName);
                    throw new ServiceUnavailableException(INVALID_KEY_MESSAGE);
                }
                log.error("Gemini API returned HTTP 400 Bad Request for model '{}'", modelName);
                throw new ServiceUnavailableException(
                        "Yêu cầu gửi tới Google Gemini không hợp lệ hoặc nội dung/hình ảnh chưa được hỗ trợ. Vui lòng thử lại.");
            }
            log.error("Gemini API rejected request for model '{}' with HTTP status {}", modelName, status);
            throw new ServiceUnavailableException(UNAVAILABLE_MESSAGE);
        } catch (HttpTimeoutException ex) {
            throw new RetryableProviderException("Request timeout", TIMEOUT_MESSAGE);
        } catch (IOException ex) {
            throw new RetryableProviderException("I/O error", TIMEOUT_MESSAGE);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new ServiceUnavailableException(UNAVAILABLE_MESSAGE);
        }
    }

    private String serializeRequestBody(LlmPrompt prompt) {
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            if (prompt.systemInstruction() != null && !prompt.systemInstruction().isBlank()) {
                body.put("system_instruction", Map.of(
                        "parts", List.of(Map.of("text", prompt.systemInstruction()))
                ));
            }

            List<Map<String, Object>> contents = new ArrayList<>();
            for (LlmTurn turn : prompt.turns()) {
                String geminiRole = "assistant".equalsIgnoreCase(turn.role()) || "model".equalsIgnoreCase(turn.role())
                        ? "model"
                        : "user";
                contents.add(Map.of(
                        "role", geminiRole,
                        "parts", List.of(Map.of("text", turn.text()))
                ));
            }
            body.put("contents", contents);

            Map<String, Object> generationConfig = new LinkedHashMap<>();
            generationConfig.put("temperature", 0.2);
            generationConfig.put("maxOutputTokens", 2048);
            generationConfig.put("responseMimeType", "application/json");
            if (prompt.responseSchema() != null && !prompt.responseSchema().isEmpty()) {
                generationConfig.put("responseSchema", prompt.responseSchema());
            }
            body.put("generationConfig", generationConfig);

            return objectMapper.writeValueAsString(body);
        } catch (IOException ex) {
            throw new IllegalStateException("Không thể khởi tạo dữ liệu gửi tới AI provider", ex);
        }
    }

    private String serializeVisionRequestBody(LlmVisionPrompt prompt) {
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            if (prompt.systemInstruction() != null && !prompt.systemInstruction().isBlank()) {
                body.put("system_instruction", Map.of(
                        "parts", List.of(Map.of("text", prompt.systemInstruction()))
                ));
            }
            String base64 = Base64.getEncoder().encodeToString(prompt.imageBytes());
            String mime = prompt.mimeType() != null && !prompt.mimeType().isBlank() ? prompt.mimeType() : "image/jpeg";
            body.put("contents", List.of(Map.of(
                    "role", "user",
                    "parts", List.of(
                            Map.of("text", prompt.userText()),
                            Map.of("inline_data", Map.of(
                                    "mime_type", mime,
                                    "data", base64
                            ))
                    )
            )));

            Map<String, Object> generationConfig = new LinkedHashMap<>();
            generationConfig.put("temperature", 0.1);
            generationConfig.put("maxOutputTokens", 1200);
            generationConfig.put("responseMimeType", "application/json");
            if (prompt.responseSchema() != null && !prompt.responseSchema().isEmpty()) {
                generationConfig.put("responseSchema", prompt.responseSchema());
            }
            body.put("generationConfig", generationConfig);

            return objectMapper.writeValueAsString(body);
        } catch (IOException ex) {
            throw new IllegalStateException("Không thể đóng gói hình ảnh gửi tới AI provider", ex);
        }
    }

    private String extractTextContent(String rawBody) {
        try {
            JsonNode root = objectMapper.readTree(rawBody);
            String blockReason = root.path("promptFeedback").path("blockReason").asText("");
            if (!blockReason.isBlank()) {
                log.warn("Gemini blocked prompt with reason: {}", blockReason);
                throw new ServiceUnavailableException(UNAVAILABLE_MESSAGE);
            }
            JsonNode candidates = root.path("candidates");
            if (!candidates.isArray() || candidates.isEmpty()) {
                throw new ServiceUnavailableException(UNAVAILABLE_MESSAGE);
            }
            JsonNode firstCandidate = candidates.get(0);
            String finishReason = firstCandidate.path("finishReason").asText("");
            if ("SAFETY".equalsIgnoreCase(finishReason) || "RECITATION".equalsIgnoreCase(finishReason)) {
                log.warn("Gemini candidate stopped with finishReason: {}", finishReason);
                throw new ServiceUnavailableException(UNAVAILABLE_MESSAGE);
            }
            if ("MAX_TOKENS".equalsIgnoreCase(finishReason)) {
                log.warn("Gemini candidate reached MAX_TOKENS limit");
            }
            JsonNode parts = firstCandidate.path("content").path("parts");
            if (!parts.isArray() || parts.isEmpty()) {
                throw new ServiceUnavailableException(UNAVAILABLE_MESSAGE);
            }
            StringBuilder text = new StringBuilder();
            for (JsonNode part : parts) {
                String chunk = part.path("text").asText("");
                if (!chunk.isEmpty()) {
                    text.append(chunk);
                }
            }
            String result = text.toString().trim();
            if (result.isEmpty()) {
                throw new ServiceUnavailableException(UNAVAILABLE_MESSAGE);
            }
            return result;
        } catch (ServiceUnavailableException ex) {
            throw ex;
        } catch (IOException ex) {
            log.warn("Failed to parse Gemini response envelope");
            throw new ServiceUnavailableException(UNAVAILABLE_MESSAGE);
        }
    }

    private static String safeTrim(String value) {
        return value == null ? "" : value.trim();
    }

    private static final class RetryableProviderException extends RuntimeException {
        private final String userMessage;

        private RetryableProviderException(String message, String userMessage) {
            super(message);
            this.userMessage = userMessage;
        }

        private String userMessage() {
            return userMessage;
        }
    }
}
