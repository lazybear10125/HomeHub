# Testing — HomeHub AI Smart HVAC

## 1. Chiến lược kiểm thử
- **Backend**: Spring Boot Test (`@SpringBootTest`, `@AutoConfigureMockMvc`, `@ActiveProfiles("test")`) chạy trên H2 in-memory database.
- **Gemini AI Mock**: Sử dụng `@MockitoBean private LlmProviderClient llmProviderClient` để giả lập phản hồi Gemini JSON hợp lệ và phản hồi lỗi/sai định dạng (không gọi API Gemini thật khi chạy automated tests).
- **Frontend**: Node test runner (`node --test`) kiểm tra helper/mapping/formatting và Vite production build (`npm run build`).

## 2. Backend Integration Tests (`HvacSmartModuleIntegrationTest.java`)
File: `backend/src/test/java/com/buildingcare/HvacSmartModuleIntegrationTest.java` (7 test cases):

1. `dashboardAndSeededEquipmentWork`: Kiểm tra dữ liệu seed Tầng 3 Trung tâm thương mại (`Shopping Area`, `Mechanical Room`) và API `GET /api/hvac/dashboard`.
2. `equipmentCrudAndDuplicateCodeCheck`: Kiểm tra tạo mới thiết bị `POST /api/equipment`, kiểm tra trùng `equipmentCode` (HTTP 409/400), cập nhật `PUT /api/equipment/{id}`, và xóa `DELETE /api/equipment/{id}`.
3. `simulationContinuityAndControls`: Kiểm tra luồng simulation (`start`, `step`, `scenario`, `speed`, `stop`, `reset`) và tính liên tục của dữ liệu cảm biến (nhiệt độ không nhảy đột biến vô lý).
4. `safetyRulesRejectOutOfBoundsAiDecision`: Kiểm tra Safety Rules từ chối nhiệt độ `10°C` khi giới hạn là `20–28°C` và giữ nguyên cấu hình trước đó.
5. `aiModesAndGracefulFallback`: Kiểm tra chế độ `AI_ASSISTED` và `AI_AUTOMATIC` với `LlmProviderClient` mock trả JSON hợp lệ, đồng thời kiểm tra fallback sang rule-based engine khi Gemini trả về JSON hỏng/không hợp lệ.
6. `schedulesAndMaintenanceWork`: Kiểm tra validation lịch vận hành trùng/sai giờ và CRUD kế hoạch bảo trì + ghi nhận kết quả bảo trì kèm chi phí mô phỏng.
7. `rbacEnforcementAcrossRoles`: Kiểm tra phân quyền RBAC:
   - `RESIDENT` bị chặn (`403 Forbidden`) ở các endpoint HVAC.
   - `ACCOUNTANT` chỉ được xem lịch sử/chi phí bảo trì, không được điều khiển HVAC/AI.
   - `TECHNICIAN` xem được thiết bị/bảo trì nhưng không được thay đổi cấu hình AI toàn hệ thống.

## 3. Frontend Tests (`hvac-helpers.test.mjs`)
File: `frontend/tests/hvac-helpers.test.mjs` (2 test cases):
- Kiểm tra ánh xạ nhãn tiếng Việt và badge variant cho loại thiết bị, trạng thái vận hành, kịch bản simulation, chế độ điều khiển AI, trạng thái bảo trì và mức độ bất thường.
- Kiểm tra `formatShortTime` xử lý chuỗi ISO và giá trị rỗng/`null`.

## 4. Lệnh chạy kiểm thử
```bash
# Backend (toàn bộ test suite, không cần Gemini API key thật)
cd backend && ./mvnw test

# Chỉ chạy HVAC integration tests
cd backend && ./mvnw test -Dtest=HvacSmartModuleIntegrationTest

# Frontend unit tests & production build
cd frontend && npm test && npm run build
```
