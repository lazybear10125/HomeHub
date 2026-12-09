package com.buildingcare.service.ai;

import com.buildingcare.exception.ServiceUnavailableException;

import java.util.List;
import java.util.Map;

public interface LlmProviderClient {

    boolean isConfigured();

    default ConnectionCheckResult verifyConnection() {
        return new ConnectionCheckResult(
                isConfigured(),
                isConfigured(),
                "",
                "",
                0L,
                isConfigured() ? "Nhà cung cấp AI đã sẵn sàng" : "Chưa cấu hình AI provider"
        );
    }

    String generateStructuredJson(LlmPrompt prompt);

    default LlmVisionResult generateStructuredJsonWithImage(LlmVisionPrompt prompt) {
        throw new ServiceUnavailableException("Nhà cung cấp AI hiện chưa hỗ trợ nhận diện hình ảnh");
    }

    record ConnectionCheckResult(
            boolean configured,
            boolean connected,
            String model,
            String fallbackModel,
            long latencyMs,
            String message
    ) {}

    record LlmTurn(String role, String text) {}

    record LlmPrompt(
            String systemInstruction,
            List<LlmTurn> turns,
            Map<String, Object> responseSchema
    ) {}

    record LlmVisionPrompt(
            String systemInstruction,
            String userText,
            byte[] imageBytes,
            String mimeType,
            Map<String, Object> responseSchema
    ) {}

    record LlmVisionResult(
            String jsonText,
            String modelName
    ) {}
}
