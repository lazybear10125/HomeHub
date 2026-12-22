# Safety Rules — HomeHub AI Smart HVAC

## 1. Mục tiêu
Đảm bảo **AI (Gemini hoặc Rule-based fallback) không bao giờ trực tiếp áp dụng quyết định vượt ngưỡng an toàn** lên simulator hoặc thay đổi dữ liệu nhạy cảm (schema, phân quyền, bảo trì, dữ liệu thật). Mọi đề xuất đều phải đi qua `HvacSafetyRulesService.validateDecision(...)`.

## 2. Cấu hình giới hạn (`HvacConfiguration`)
Các giới hạn được lưu trong bảng `hvac_configurations` (không hardcode rải rác ở nhiều file):

| Trường | Kiểu | Giá trị mặc định | Mô tả |
|---|---|---|---|
| `minTargetTemp` | `BigDecimal` | `20.00` (°C) | Nhiệt độ mục tiêu tối thiểu cho phép (biên hệ thống ≥ 16.00°C) |
| `maxTargetTemp` | `BigDecimal` | `28.00` (°C) | Nhiệt độ mục tiêu tối đa cho phép (biên hệ thống ≤ 32.00°C) |
| `maxHumidity` | `BigDecimal` | `70.00` (%) | Ngưỡng độ ẩm cảnh báo |
| `maxCo2` | `Integer` | `1000` (ppm) | Ngưỡng CO2 cảnh báo |
| `maxFanLevel` | `HvacLevel` | `HIGH` | Mức quạt tối đa cho phép (`LOW < MEDIUM < HIGH`, `AUTO` hợp lệ) |
| `allowedOperatingModes` | `String` | `COOLING,HEATING,AUTO,FAN_ONLY,OFF` | Danh sách chế độ vận hành được phép |
| `allowedStartHour` | `String` | `06:00` | Giờ bắt đầu khung vận hành cho phép (`HH:mm`) |
| `allowedEndHour` | `String` | `23:00` | Giờ kết thúc khung vận hành cho phép (`HH:mm`) |
| `maxEnergyConsumption` | `BigDecimal` | `350.00` (kWh) | Công suất tiêu thụ dự kiến tối đa cho phép |
| `aiDecisionIntervalSeconds` | `Integer` | `30` (giây) | Khoảng thời gian tối thiểu giữa 2 lần gọi AI tự động |

## 3. Quy trình kiểm tra (`HvacSafetyRulesService`)

1. **Kiểm tra tham số bắt buộc**: `proposedMode`, `proposedTargetTemp`, `proposedFanLevel`, `proposedVentilationLevel` không được `null`.
2. **Kiểm tra nhiệt độ mục tiêu**: `minTargetTemp <= proposedTargetTemp <= maxTargetTemp`.
   - Ví dụ: Nếu AI đề xuất `10°C` khi giới hạn là `20–28°C` → Reject với thông báo lỗi rõ ràng, giữ nguyên cấu hình hiện tại.
3. **Kiểm tra chế độ vận hành**: `proposedMode` phải nằm trong `allowedOperatingModes`.
4. **Kiểm tra mức quạt (`exceedsMaxFanLevel`)**: Không vượt quá `maxFanLevel`.
5. **Kiểm tra công suất tiêu thụ dự kiến**: Nếu `estimatedEnergy > maxEnergyConsumption` → Reject.
6. **Kiểm tra khung giờ vận hành**: Nếu `proposedMode != OFF` và `currentSimTime` nằm ngoài `[allowedStartHour, allowedEndHour]` → Reject.

## 4. Xử lý khi vi phạm Safety Rules
- `SafetyValidationResult.rejected(reason, currentConfig)` trả về `valid = false` và giữ nguyên thông số cấu hình trước đó.
- Recommendation vẫn được lưu với trạng thái `REJECTED` cùng lý do từ chối trong `explanation` để quản lý theo dõi.
- Không cập nhật `HvacConfiguration` và không áp dụng vào `HvacSimulationService`.
- Khi cập nhật cấu hình qua API `PUT /api/hvac/configuration`, backend gọi `isValidSafetyBounds(...)` để chặn việc cấu hình biên an toàn vô lý (ví dụ `minTargetTemp < 16`, `maxTargetTemp > 32`, `minTargetTemp >= maxTargetTemp`, hoặc `startHour >= endHour`).
