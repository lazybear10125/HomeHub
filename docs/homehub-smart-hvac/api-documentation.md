# Tài liệu REST API — HomeHub AI Smart HVAC

Tất cả endpoint yêu cầu JWT Bearer token và trả về cấu trúc chuẩn `ApiResponse<T>`.

## 1. Equipment (`/api/equipment`)
- `GET /api/equipment` (`ADMIN`, `MANAGER`, `TECHNICIAN`) — Danh sách phân trang, lọc `keyword`, `type`, `floor`, `zone`, `status`.
- `GET /api/equipment/{id}` (`ADMIN`, `MANAGER`, `TECHNICIAN`) — Chi tiết thiết bị, cảm biến, bảo trì, AI, lịch sử.
- `POST /api/equipment` (`ADMIN`, `MANAGER`) — Thêm thiết bị mới (kiểm tra trùng `equipmentCode`).
- `PUT /api/equipment/{id}` (`ADMIN`, `MANAGER`) — Cập nhật thiết bị.
- `DELETE /api/equipment/{id}` (`ADMIN`, `MANAGER`) — Xóa mềm thiết bị (chặn nếu đã có bảo trì).

## 2. HVAC Dashboard, Monitoring & Configuration (`/api/hvac`)
- `GET /api/hvac/dashboard` (`ADMIN`, `MANAGER`, `TECHNICIAN`) — Tổng hợp KPI, simulation state, biểu đồ lịch sử, bất thường.
- `GET /api/hvac/current-state` (`ADMIN`, `MANAGER`, `TECHNICIAN`) — Trạng thái mô phỏng & cảm biến mới nhất.
- `GET /api/hvac/sensor-data` (`ADMIN`, `MANAGER`, `TECHNICIAN`) — Chuỗi dữ liệu cảm biến (`limit`, `from`, `to`).
- `GET /api/hvac/history` (`ADMIN`, `MANAGER`, `TECHNICIAN`) — Lịch sử quyết định vận hành (phân trang).
- `GET /api/hvac/configuration` (`ADMIN`, `MANAGER`, `TECHNICIAN`) — Xem cấu hình & Safety Rules.
- `PUT /api/hvac/configuration` (`ADMIN`, `MANAGER`) — Cập nhật cấu hình & Safety Rules.

## 3. Operating Schedules (`/api/hvac/schedules`)
- `GET /api/hvac/schedules` (`ADMIN`, `MANAGER`, `TECHNICIAN`)
- `POST /api/hvac/schedules` (`ADMIN`, `MANAGER`)
- `PUT /api/hvac/schedules/{id}` (`ADMIN`, `MANAGER`)
- `DELETE /api/hvac/schedules/{id}` (`ADMIN`, `MANAGER`)

## 4. Simulation Controls (`/api/hvac/simulation`)
- `POST /api/hvac/simulation/start` (`ADMIN`, `MANAGER`)
- `POST /api/hvac/simulation/stop` (`ADMIN`, `MANAGER`)
- `POST /api/hvac/simulation/step` (`ADMIN`, `MANAGER`)
- `POST /api/hvac/simulation/reset` (`ADMIN`, `MANAGER`)
- `PUT /api/hvac/simulation/speed` (`ADMIN`, `MANAGER`)
- `PUT /api/hvac/simulation/scenario` (`ADMIN`, `MANAGER`)

## 5. AI Smart HVAC & Anomalies (`/api/hvac/ai`)
- `POST /api/hvac/ai/analyze` (`ADMIN`, `MANAGER`) — Phân tích môi trường hiện tại.
- `POST /api/hvac/ai/recommend` (`ADMIN`, `MANAGER`) — Sinh đề xuất cấu hình tối ưu (tự áp dụng nếu `AI_AUTOMATIC`).
- `POST /api/hvac/ai/apply` (`ADMIN`, `MANAGER`) — Xác nhận áp dụng đề xuất `AI_ASSISTED`.
- `PUT /api/hvac/ai/mode` (`ADMIN`, `MANAGER`) — Chuyển `MANUAL` / `AI_ASSISTED` / `AI_AUTOMATIC`.
- `GET /api/hvac/ai/history` (`ADMIN`, `MANAGER`, `TECHNICIAN`) — Lịch sử đề xuất AI.
- `GET /api/hvac/ai/anomalies` (`ADMIN`, `MANAGER`, `TECHNICIAN`) — Danh sách bất thường.
- `PATCH /api/hvac/ai/anomalies/{id}/status` (`ADMIN`, `MANAGER`, `TECHNICIAN`) — Cập nhật trạng thái bất thường.

## 6. Maintenance (`/api/hvac/maintenance`)
- `GET /api/hvac/maintenance` (`ADMIN`, `MANAGER`, `TECHNICIAN`, `ACCOUNTANT`)
- `GET /api/hvac/maintenance/alerts` (`ADMIN`, `MANAGER`, `TECHNICIAN`)
- `POST /api/hvac/maintenance` (`ADMIN`, `MANAGER`)
- `PUT /api/hvac/maintenance/{id}` (`ADMIN`, `MANAGER`, `TECHNICIAN`)
- `DELETE /api/hvac/maintenance/{id}` (`ADMIN`, `MANAGER`)
- `GET /api/hvac/maintenance/history` (`ADMIN`, `MANAGER`, `TECHNICIAN`, `ACCOUNTANT`)
- `POST /api/hvac/maintenance/history` (`ADMIN`, `MANAGER`, `TECHNICIAN`)
