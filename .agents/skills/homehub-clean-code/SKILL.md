---
name: homehub-clean-code
description: Quy chuẩn kiến trúc, Clean Code, bảo mật, phân khu tòa nhà hỗn hợp và quy trình kiểm thử cho dự án HomeHub / BuildingCare (React + Vite + Spring Boot). Luôn đọc và tuân thủ trước khi chỉnh sửa hoặc thêm mới code trong repo HomeHub.
---

# HomeHub / BuildingCare Clean Code & Architecture Skill

## Quy tắc sử dụng Skill (BẮT BUỘC)

Mỗi khi AI coding agent thực hiện công việc trong HomeHub:
1. Đọc Skill này trước khi chỉnh sửa code.
2. Kiểm tra convention hiện tại của module liên quan.
3. Tuân thủ kiến trúc phân lớp của dự án.
4. Tái sử dụng component, helper, DTO, service và API sẵn có.
5. Không tạo folder, interface hoặc abstraction dư thừa.
6. Không phát sinh code trùng lặp.
7. Không bỏ qua validation, error handling và security (RBAC).
8. Chạy lint, unit/integration tests và build phù hợp sau khi thay đổi.
9. Nếu code hiện tại vi phạm Skill, chỉ sửa trong phạm vi task hoặc ghi nhận rõ trong báo cáo.
10. Nếu kiến trúc hoặc quy tắc nghiệp vụ thay đổi, cập nhật Skill này tương ứng.

---

## A. Project Architecture

### Frontend (`frontend/src/`)
- **Stack:** React 18, Vite 7, JavaScript ES6 (không chuyển sang TypeScript nếu dự án dùng JS), Tailwind CSS 3, React Router 6, Axios, React Hook Form, Zod, Recharts, lucide-react, SweetAlert2, Capacitor 8.
- **Cấu trúc folder:**
  - `pages/{admin,accountant,resident,technician,auth,shared,hvac}/`: Trang theo vai trò hoặc domain.
  - `components/`: Component dùng chung (`ui.jsx`, `data-table.jsx`, `modal.jsx`) và theo domain (`chat/`, `hvac/`, `utility/`, `ai-complaint/`, `auth/`, `navigation/`).
  - `layouts/portal-layout.jsx`: Khung giao diện + sidebar theo vai trò.
  - `routes/`: `protected-route.jsx`, `public-only-route.jsx`.
  - `services/`: `api.js` (Axios instance + refresh token), `endpoints.js` (API wrappers), `chat-socket.js`.
  - `schemas/forms.js`: Zod validation schemas dùng chung.
  - `utils/`: `formatters.js`, `hvac-helpers.js`, `chat-helpers.js`, `floor-helpers.js`, `swal.js`.
  - `platform/`: Adapter Web/Android/iOS (`file-adapter.js`, `index.js`).
- **Quy tắc dependency:** `pages` → `components` / `services` / `schemas` / `utils`; không gọi `axios` trực tiếp trong page/component (luôn đi qua `services/endpoints.js`).

### Backend (`backend/src/main/java/com/buildingcare/`)
- **Stack:** Java 21, Spring Boot 3.5.15, Spring Security (JWT stateless), Spring Data JPA, WebSocket STOMP, MariaDB/MySQL/PostgreSQL (+ H2 profile `test`).
- **Cấu trúc phân lớp:**
  - `controller/`: REST endpoints mỏng, chỉ nhận DTO, gắn `@PreAuthorize`, validate `@Valid`, trả `ApiResponse<T>`.
  - `service/` (+ `ai/`, `hvac/`, `integrations/`): Toàn bộ logic nghiệp vụ và `@Transactional`.
  - `repository/`: Spring Data JPA interfaces (`JpaRepository`).
  - `entity/` & `entity/enums/`: JPA Entities và Enums tập trung.
  - `dto/{domain}/`: Request/Response DTO tách biệt khỏi Entity.
  - `security/`, `exception/`, `common/`, `config/`, `event/`.

---

## B. Frontend Clean Code

- **Style ưu tiên:** Function component (`export function ...`), arrow function cho callback/helper, `const` mặc định, early return cho loading/error/guard states.
- **Routing & Code Splitting:** Sử dụng `lazyPage(...)` (`React.lazy()` + `<Suspense>`) trong `frontend/src/app.jsx` cho các page theo vai trò/domain để giữ main bundle gọn.
- **State & Hooks:**
  - Không tạo state dư thừa có thể suy ra từ props/state khác.
  - Không lạm dụng `useMemo` / `useCallback` / `React.memo` cho tính toán đơn giản.
  - Không tự ý bỏ qua `react-hooks/rules-of-hooks`.
- **Forms & Validation:** Ưu tiên `react-hook-form` + `zodResolver` (`schemas/forms.js`). Nếu form state đơn giản không dùng RHF, bắt buộc trim chuỗi trước khi submit và kiểm tra rỗng/khoảng trắng bằng thông báo tiếng Việt rõ ràng; không dùng `window.alert()` / `window.confirm()`.
- **UI States:** Luôn có `LoadingState`, `ErrorState` (kèm retry), empty state (`emptyTitle` trong `DataTable`), và toast/dialog nhất quán.
- **Tailwind CSS:** Dùng Tailwind utility classes; không thêm `style={{}}` inline hoặc CSS tùy chỉnh trùng lặp.

---

## C. Backend Clean Code

- **Controller / Service / Repository:**
  - Controller **không** chứa logic nghiệp vụ hay query DB trực tiếp.
  - Service xử lý nghiệp vụ, kiểm tra quyền sở hữu dữ liệu (ví dụ `TECHNICIAN` chỉ xem/cập nhật thiết bị được phân công, `RESIDENT` chỉ xem căn hộ của mình).
  - Repository viết JPQL an toàn cho cả MariaDB/MySQL và PostgreSQL (tránh `LOWER(:nullableParam)` trên PostgreSQL; dùng cờ boolean `(:hasKeyword = false OR ...)`).
- **Dependency Injection:** Ưu tiên Constructor Injection (`@RequiredArgsConstructor`). Chỉ dùng `@Autowired(required = false)` khi bean tùy chọn cho test/profile.
- **Transactions:** Đặt `@Transactional(readOnly = true)` cho các hàm đọc dữ liệu và `@Transactional` cho hàm ghi; tránh gọi hàm lồng giao dịch gây lock chéo trên MariaDB trong Seeder.
- **Exception & Response:** Throw `BusinessException`, `ResourceNotFoundException`, `ConflictException`, `ForbiddenException`, `UnauthorizedException`; để `GlobalExceptionHandler` xử lý thống nhất thành `ApiResponse.error(...)`.
- **Security:** Mọi endpoint mới phải gắn `@PreAuthorize` rõ ràng. Không expose secret/API key ra frontend hoặc log. Swagger UI chỉ mở ở dev/non-prod.

---

## D. Naming Convention

- **Frontend:**
  - Components React: `PascalCase` (`HvacAnomalyTable`, `FloorsPage`, `RoomListItem`).
  - Hooks: `useCamelCase` (`useDebounce`, `useAuth`).
  - Files mới: Tuân theo convention của thư mục chứa (`kebab-case.jsx` ở `components/`, `pages/{role}/`; `PascalCase.jsx` nếu nằm trong `pages/hvac/` hoặc `components/hvac/`).
  - Biến/hàm: `camelCase`, hằng số: `UPPER_SNAKE_CASE`.
- **Backend:**
  - Class/Enum/Interface: `PascalCase` (`HvacSafetyRulesService`, `FloorZoneType`).
  - Method/Field: `camelCase`.
  - API endpoints: `/api/{domain}/...` (`kebab-case`, số nhiều cho resource).
  - DTOs: `{Domain}Dtos.{Name}Request` / `{Name}Response`.

---

## E. Business Rules (BẮT BUỘC GIỮ NGUYÊN)

1. **Mô hình tòa nhà hỗn hợp (`FloorZoneType`):**
   - **Tầng 1–4 (`COMMERCIAL`):** Khu thương mại và giải trí. **Không** tạo căn hộ cư dân, **không** đăng ký cư dân bằng mã căn hộ ở các tầng này.
   - **Tầng 5 trở lên (`RESIDENTIAL`):** Khu căn hộ cư dân. Chỉ tạo và quản lý căn hộ, cư dân, hợp đồng, hóa đơn ở khu vực này.
   - Quy tắc áp dụng cho mọi tòa nhà, tập trung tại `FloorZoneType` và `BuildingService.resolveAndValidateFloorZone`.
2. **Smart HVAC AI:**
   - Chỉ triển khai mô phỏng tại **Tầng 3 – Khu thương mại và giải trí** (`Shopping Area`, `Mechanical Room`).
   - Dữ liệu hoàn toàn là **mô phỏng phần mềm**, **không** kết nối BMS/PLC/BACnet/Modbus thật.
   - Các chỉ số tiết kiệm điện năng phải ghi rõ là **giá trị ước tính từ mô phỏng, không phải số liệu thực tế**.
   - Mọi đề xuất AI (Gemini hoặc Rule-based fallback) bắt buộc đi qua **`HvacSafetyRulesService.validateDecision(...)`** trước khi lưu/áp dụng.
3. **Phân quyền 5 vai trò:** `ADMIN`, `MANAGER`, `ACCOUNTANT`, `TECHNICIAN`, `RESIDENT` (kiểm tra ở cả backend Spring Security và frontend route guard).
4. **Nghiệp vụ cốt lõi khác:** Giữ nguyên quy trình Phản ánh (+ AI Complaint Assistant), Tài chính/Hóa đơn/Công nợ, Bảo trì định kỳ (lịch đã hoàn thành không cho sửa/hoàn thành lại).

---

## F. Code Quality Checklist

- Không import thừa, không biến thừa, không dead code.
- Không copy-paste bảng/form/helper giống nhau qua nhiều trang (trích xuất component dùng chung như `HvacAnomalyTable`).
- Không hardcode URL, API key, secret hay số liệu thống kê giả trên frontend.
- Không xóa hoặc làm yếu test để build pass.

---

## G. Testing & Verification

Trước khi báo cáo hoàn thành bất kỳ task nào:
1. Frontend:
   - `cd frontend && npm run lint` (0 errors).
   - `cd frontend && npm run format:check` (hoặc chạy `npm run format` cho file sửa).
   - `cd frontend && npm test` (pass 100%).
   - `cd frontend && npm run build` (build production thành công).
2. Backend:
   - `cd backend && ./mvnw test` (0 failures, 0 errors).
   - Với test tích hợp AI/Gemini, luôn mock `LlmProviderClient` (không gọi API thật trong automated test).
3. Kiểm tra phân quyền RBAC trên mọi endpoint mới/sửa đổi.
