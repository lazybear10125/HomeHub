# Kiến trúc hệ thống — HomeHub AI Smart HVAC

## 1. Kiến trúc phân tầng (Layered Architecture)
- **Controller Layer:** `HvacEquipmentController` (`/api/equipment/**`), `HvacController` (`/api/hvac/**`).
- **Service Layer:**
  - `HvacEquipmentService`: CRUD thiết bị, phân quyền phạm vi KTV, chi tiết thiết bị.
  - `HvacMaintenanceService`: Kế hoạch & lịch sử bảo trì, cảnh báo đến hạn.
  - `HvacSimulationService`: Động cơ mô phỏng cân bằng nhiệt/ẩm/CO2/điện năng liên tục.
  - `HvacSafetyRulesService`: Kiểm tra và chặn mọi cấu hình vượt giới hạn an toàn.
  - `HvacAiService`: Tích hợp `LlmProviderClient` (Gemini) + Rule-based Fallback + `AI_ASSISTED` / `AI_AUTOMATIC`.
  - `HvacScheduleService`: Quản lý lịch vận hành và kiểm tra trùng lịch.
  - `HvacAnomalyService`: Phát hiện và quản lý cảnh báo bất thường.
  - `HvacDashboardService`: Tổng hợp KPI & dữ liệu biểu đồ.
  - `HvacScheduler`: `@Scheduled(fixedDelay = 5000)` chạy tick mô phỏng và tối ưu tự động khi `RUNNING`.
- **Repository & Entity Layer:** 10 thực thể JPA ánh xạ tới các bảng `hvac_*` trong `V9__hvac_smart_module.sql`.
- **Frontend Layer:** React 18 + Vite + Tailwind + Recharts tại `frontend/src/pages/hvac/`, gọi API qua `hvacApi` (`src/services/endpoints.js`).

## 2. Phân quyền (RBAC)
| Vai trò | Quyền hạn thực tế (Backend `@PreAuthorize` + Frontend Route) |
|---|---|
| `ADMIN` | Toàn quyền thiết bị, cấu hình, Safety Rules, AI mode, simulation, lịch, bảo trì |
| `MANAGER` | Quản lý thiết bị, lịch vận hành, bật/dừng simulation, phân tích/áp dụng AI, bảo trì |
| `TECHNICIAN` | Xem thiết bị được phân công, dashboard/giám sát, cập nhật/ghi nhận bảo trì được giao; bị chặn (`403`) đổi AI mode/simulation/tạo thiết bị |
| `ACCOUNTANT` | Chỉ xem kế hoạch & lịch sử chi phí bảo trì (`/api/hvac/maintenance`, `/api/hvac/maintenance/history`); bị chặn (`403`) điều khiển HVAC |
| `RESIDENT` | Bị chặn hoàn toàn (`403 Forbidden`) trên tất cả endpoint `/api/equipment/**` và `/api/hvac/**` |
