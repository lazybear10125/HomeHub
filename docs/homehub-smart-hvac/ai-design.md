# Thiết kế AI Smart HVAC (`HvacAiService`)

## 1. Tái sử dụng Gemini Integration
- Sử dụng `LlmProviderClient` (`GeminiLlmClient`) hiện có của HomeHub với `GEMINI_API_KEY` đọc từ biến môi trường backend; không lưu khóa tại frontend và không ghi khóa vào log.
- Gửi `inputSnapshot` thu gọn gồm: kịch bản mô phỏng, thời gian mô phỏng, thông số môi trường hiện tại, cấu hình hiện tại, danh sách tóm tắt thiết bị và 6 điểm nhiệt độ gần nhất.

## 2. Schema Output & Kiểm tra an toàn
Gemini bắt buộc trả về JSON có cấu trúc:
```json
{
  "recommendedMode": "COOLING",
  "targetTemperature": 23.5,
  "fanLevel": "HIGH",
  "ventilationLevel": "HIGH",
  "estimatedEnergyConsumption": 115,
  "explanation": "Mật độ khách cao, tối ưu làm lạnh 23.5°C.",
  "optimizationObjective": "BALANCE_COMFORT_AND_ENERGY",
  "confidence": 0.88
}
```
- `parseAndValidateAiJson()` kiểm tra kiểu dữ liệu và enum hợp lệ.
- `HvacSafetyRulesService.validateDecision()` kiểm tra giới hạn an toàn trước khi lưu/áp dụng. Nếu vi phạm, bản ghi được đánh dấu `INVALID` và không áp dụng.

## 3. Chống lỗi & Kiểm soát tần suất
- `AtomicBoolean aiExecutionLock` ngăn nhiều request AI chạy song song.
- `aiDecisionIntervalSeconds` giới hạn tần suất gọi Gemini trong chế độ `AI_AUTOMATIC`.
- Khi Gemini tắt, timeout hoặc trả JSON lỗi, hệ thống tự chuyển sang `RULE_FALLBACK` (`computeRuleBasedDecision`), đánh dấu `aiDegraded = true` và Simulator vẫn tiếp tục hoạt động bình thường.
