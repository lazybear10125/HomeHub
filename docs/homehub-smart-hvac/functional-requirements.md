# Yêu cầu chức năng — HomeHub AI Smart HVAC

## 1. Quản lý thiết bị HVAC (`/admin/hvac/equipment`, `/technician/hvac/equipment`)
- Quản lý 6 loại thiết bị: `CHILLER`, `AHU`, `FCU`, `COOLING_TOWER`, `CHILLED_WATER_PUMP`, `SENSOR`.
- Trạng thái vận hành chuẩn hóa (`HvacOperatingStatus`): `RUNNING`, `STOPPED`, `MAINTENANCE`, `WARNING`, `FAULT`.
- Tìm kiếm theo mã/tên/model, lọc theo loại thiết bị, tầng, khu vực (`Shopping Area`, `Mechanical Room`), trạng thái; phân trang, kiểm tra trùng mã thiết bị (`409 Conflict`), xóa mềm có kiểm tra ràng buộc bảo trì.
- Trang chi tiết thiết bị hiển thị thông số kỹ thuật, biểu đồ cảm biến, kế hoạch/lịch sử bảo trì, đề xuất AI và lịch sử vận hành.

## 2. Quản lý bảo trì HVAC (`/admin/hvac/maintenance`, `/technician/hvac/maintenance`, `/accountant/hvac/maintenance`)
- Lập kế hoạch bảo trì (`PREVENTIVE`, `CORRECTIVE`, `INSPECTION`) với trạng thái (`PLANNED`, `IN_PROGRESS`, `COMPLETED`, `CANCELLED`), độ ưu tiên và kỹ thuật viên phụ trách.
- Cảnh báo thiết bị sắp đến hạn / quá hạn bảo trì (`GET /api/hvac/maintenance/alerts`).
- Ghi nhận kết quả bảo trì (`COMPLETED`, `PARTIAL`, `ISSUE_FOUND`), lưu lịch sử và chi phí mô phỏng.

## 3. HVAC Simulator (`/admin/hvac/monitoring`)
- Mô phỏng liên tục: Nhiệt độ (°C), Độ ẩm (%), CO2 (ppm), Occupancy (người), Nhiệt độ/Độ ẩm ngoài trời, AQI, Điện năng tiêu thụ (kWh), Cooling Load (kW).
- 6 kịch bản mô phỏng: `NORMAL_OPERATION`, `HIGH_OCCUPANCY`, `HOT_WEATHER`, `HIGH_HUMIDITY`, `POOR_AIR_QUALITY`, `EQUIPMENT_FAULT`.
- Điều khiển bật/dừng, chạy từng bước (+tick), đặt lại (reset), điều chỉnh tốc độ (1x–10x).

## 4. AI Smart HVAC & Safety Rules (`/admin/hvac/ai`)
- 3 chế độ điều khiển: `MANUAL`, `AI_ASSISTED` (AI đề xuất, quản lý xác nhận), `AI_AUTOMATIC` (tự động áp dụng trong Simulator khi hợp lệ).
- Phân tích môi trường, sinh đề xuất JSON có cấu trúc từ Gemini (hoặc Rule-based Fallback khi Gemini không khả dụng), kiểm tra bắt buộc qua `HvacSafetyRulesService`.

## 5. Lịch vận hành & Phát hiện bất thường (`/admin/hvac/schedules`)
- Quản lý lịch vận hành theo ngày trong tuần/ngày nghỉ, kiểm tra giờ hợp lệ và chống trùng khung giờ.
- Tự động phát hiện bất thường mô phỏng (`HIGH_TEMPERATURE`, `HIGH_HUMIDITY`, `HIGH_CO2`, `EXCESSIVE_ENERGY`, `INEFFECTIVE_COOLING`, `EQUIPMENT_WARNING`/`FAULT`, `MAINTENANCE_OVERDUE`).
