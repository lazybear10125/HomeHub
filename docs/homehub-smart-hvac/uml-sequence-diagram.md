# UML Sequence Diagram — AI Optimization & Safety Rules Flow

```mermaid
sequenceDiagram
    actor Manager as "ADMIN / MANAGER"
    participant UI as "HvacAiOptimizationPage"
    participant API as "HvacController"
    participant AI as "HvacAiService"
    participant Gemini as "LlmProviderClient"
    participant Safety as "HvacSafetyRulesService"
    participant Sim as "HvacSimulationService"
    participant DB as "Repositories (DB)"

    Manager->>UI: "Nhấn Phân tích & Đề xuất AI"
    UI->>API: "POST /api/hvac/ai/recommend"
    API->>AI: "generateRecommendation()"
    AI->>Sim: "Lấy snapshot môi trường & cấu hình hiện tại"
    AI->>Gemini: "generateStructuredJson(prompt)"
    alt "Gemini trả JSON hợp lệ"
        Gemini-->>AI: "JSON Recommendation"
    else "Gemini lỗi hoặc JSON không hợp lệ"
        Gemini-->>AI: "Exception / Invalid JSON"
        AI->>AI: "Chuyển sang Rule-based Fallback"
    end
    AI->>Safety: "validateDecision(proposed, currentSimTime, rules)"
    alt "Hợp lệ theo Safety Rules"
        Safety-->>AI: "SafetyValidationResult(valid=true)"
        AI->>DB: "Lưu HvacAiRecommendation (PENDING hoặc APPLIED)"
        opt "controlMode == AI_AUTOMATIC"
            AI->>DB: "Cập nhật HvacConfiguration"
            AI->>DB: "Lưu HvacOperationHistory"
        end
        AI-->>API: "RecommendationResponse"
    else "Vi phạm Safety Rules"
        Safety-->>AI: "SafetyValidationResult(valid=false, reason)"
        AI->>DB: "Lưu HvacAiRecommendation (REJECTED + reason)"
        AI-->>API: "RecommendationResponse (REJECTED, giữ nguyên cấu hình cũ)"
    end
    API-->>UI: "ApiResponse"
    UI-->>Manager: "Hiển thị kết quả, giải thích & trạng thái an toàn"
```
