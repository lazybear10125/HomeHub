# HomeHub / BuildingCare — Final Production Readiness Audit Report

**Ngày kiểm toán:** 2026-12-28  
**Phạm vi:** Backend (Spring Boot 3.5.15 / Java 21), Web Frontend (React 18 / Vite 7), Android APK (Capacitor 8), Database & Security, AI Integrations.

---

## 1. Kết luận tổng thể (Go / No-Go)

- **Web / Local & Staging Readiness:** **PASS (Không còn lỗi CRITICAL / HIGH).**
- **Production Cloud & Signed Release APK:** **CONDITIONAL PASS (cần bổ sung cấu hình môi trường trước khi phát hành chính thức):**
  1. `frontend/android/keystore.properties` (hoặc `ANDROID_KEYSTORE_*` env vars) chưa có trên máy local → `./gradlew assembleRelease` sẽ chưa ký APK nếu chưa cung cấp keystore.
  2. `frontend/android/app/google-services.json` chưa có → Firebase FCM Push Notifications chưa kích hoạt trong APK.
  3. Kết nối thực tế tới PostgreSQL production (`Render`) và chạy `npm run test:e2e` chưa thực hiện trên môi trường hiện tại → ghi nhận **NOT VERIFIED**.

---

## 2. Kết quả Build & Automated Test thực tế

| Hạng mục | Lệnh chạy thực tế | Kết quả quan sát | Trạng thái |
|---|---|---|---|
| Backend Clean Test | `cd backend && ./mvnw clean test` | `85` tests run, `0` failures, `0` errors, `1` skipped (`BUILD SUCCESS`, 1m31s) | **PASS** |
| Frontend Unit Tests | `cd frontend && npm test` | `32/32` tests pass | **PASS** |
| Frontend ESLint | `cd frontend && npm run lint` | `0` errors (`41` warnings) | **PASS** |
| Frontend Production Build | `cd frontend && npm run build` | Build thành công (`dist/` generated) | **PASS** |
| Frontend Format Check | `cd frontend && npm run format:check` | Cảnh báo style ở `91` file (không ảnh hưởng runtime) | **WARN** |
| Android Debug APK | `cd frontend/android && ./gradlew assembleDebug` | `BUILD SUCCESSFUL in 18s` (460 tasks) | **PASS** |
| Live UI 5-Role Sweep | Browser UI test qua 53 lượt trang (`ADMIN`, `MANAGER`, `ACCOUNTANT`, `TECHNICIAN`, `RESIDENT`) | `0` console errors, `0` HTTP `>= 400` | **PASS** |
| Signed Release APK | `./gradlew assembleRelease` | Thiếu `keystore.properties` / keystore env vars | **NOT VERIFIED** |
| Firebase FCM APK | Kiểm tra `app/google-services.json` | Thiếu `google-services.json` | **NOT VERIFIED** |
| Live PostgreSQL / `test:e2e` | Chưa có instance PostgreSQL live | Chưa chạy trực tiếp trên PostgreSQL | **NOT VERIFIED** |

---

## 3. Lỗi đã phát hiện & Đã sửa trong đợt Audit

### 3.1. Concurrency / Race Condition (MEDIUM → ĐÃ SỬA)
- **Vị trí:** `FinanceNotification.java`, `InspectionRequest.java`, `AcceptanceRecord.java`, `GlobalExceptionHandler.java`.
- **Nguyên nhân:** Thiếu `@Version` (optimistic locking) trên các entity có luồng duyệt/gửi nhạy cảm (`DRAFT → REVIEWED → SENT` và `PENDING_APPROVAL → APPROVED/REJECTED/NEEDS_REWORK`), có thể gây ghi đè trạng thái khi 2 người thao tác đồng thời.
- **Cách sửa:** Bổ sung `@Version private Long version;` cho cả 3 entity và bổ sung `@ExceptionHandler({ObjectOptimisticLockingFailureException.class, OptimisticLockException.class})` trong `GlobalExceptionHandler.java` trả về HTTP `409 Conflict`. Đã chạy lại `./mvnw clean test` (`85/85` active tests pass).

### 3.2. Technician Recommendation Comparator (MEDIUM → ĐÃ SỬA)
- **Vị trí:** `TechnicianWorkforceService.recommendTechnicians(...)`.
- **Nguyên nhân:** Chuỗi `.comparing(...).reversed().thenComparingInt(...).reversed()` đảo ngược toàn bộ comparator, làm nhân viên `ON_LEAVE` (`recommended = false`) bị đẩy lên đầu.
- **Cách sửa:** Dùng `Comparator.reverseOrder()` riêng cho từng tiêu chí và xác minh bằng `TechnicianWorkforceAndKanbanIntegrationTest`.

### 3.3. Manager `/api/users` 403 trên trang Kỹ thuật viên (HIGH → ĐÃ SỬA)
- **Vị trí:** `frontend/src/pages/admin/technicians-page.jsx` & `inspections-page.jsx`.
- **Nguyên nhân:** Gọi `usersApi.list({ roleCode: 'TECHNICIAN' })` (`/api/users`, chỉ `ADMIN`) khi `MANAGER` mở trang.
- **Cách sửa:** Đổi sang `usersApi.technicians()` (`GET /api/users/technicians`, cho phép cả `ADMIN` và `MANAGER`).

---

## 4. Rủi ro tiềm ẩn (Potential Risks) & Khuyến nghị trước khi Go-Live

1. **CORS Default trong `application-prod.yml` (LOW/MEDIUM):** Giá trị mặc định dự phòng của `CORS_ALLOWED_ORIGINS` vẫn chứa `http://localhost:*,http://127.0.0.1:*`. Khi deploy production, **bắt buộc** set biến môi trường `CORS_ALLOWED_ORIGINS` chỉ gồm domain Vercel chính thức và `https://localhost`.
2. **Database Migration cho Production (MEDIUM):** `PostgresSchemaHardener` chạy `V1..V10` cho PostgreSQL; các bảng mới (`finance_notifications`, `inspection_*`, `technician_*`, `work_order_*`) hiện dựa vào `JPA_DDL_AUTO=update`. Khuyến nghị giữ `JPA_DDL_AUTO=update` ở lần deploy đầu tiên hoặc bổ sung script SQL `V11` nếu chuyển sang `validate`.
3. **Android Release Signing & FCM (HIGH cho phát hành Play Store):** Bổ sung `keystore.properties` và `google-services.json` trước khi chạy `npm run android:release`.
4. **Refresh Token Reuse Hardening (LOW):** `AuthService.refresh(...)` từ chối token đã thu hồi (`401`), có thể mở rộng thu hồi toàn bộ refresh token của user đó khi phát hiện reuse.
5. **Prettier Format Check (LOW):** Chạy `cd frontend && npm run format` nếu muốn chuẩn hóa đồng loạt `91` file theo Prettier.


---

## P0 Security Hardening Progress (`fix/homehub-production-readiness`)

### P0.1 — Prevent Unauthorized Resident Profile Linking (`PASS`)
- **Commit:** `1b5f109`
- **Files:** `AuthService.java`, `UserService.java`, `AuthController.java`, `P01ResidentHijackReproductionTest.java`
- **Verification:** `P01ResidentHijackReproductionTest` + `Stage7And8ReportsAndAdminIntegrationTest` — **6/6 PASS**.

### P0.2 — Restrict WebSocket Destinations (`PASS`)
- **Commit:** `1ec8e00`
- **Files:** `WebSocketAuthChannelInterceptor.java`, `P02WebSocketSecurityReproductionTest.java`
- **Verification:** `P02WebSocketSecurityReproductionTest` (6/6) + `FloatingChatIntegrationTest` (4/4) — **10/10 PASS**.

### P0.3 — Restrict Production CORS Origins (`PASS`)
- **Files:** `SecurityConfig.java`, `application-prod.yml`, `application-render.yml`, `render.yaml`, `ProductionSecurityConfigTest.java`, `P03ProductionCorsHardeningTest.java`
- **Production Allowed Origins:**
  - Web: `https://frontend-tiktok-ui.vercel.app`, `https://home-hub-tiktok-ui.vercel.app`
  - Capacitor APK (`frontend/capacitor.config.json` `androidScheme: "https"`): `https://localhost`, `capacitor://localhost`, `ionic://localhost`
- **Removed from Production:** `https://frontend-tiktok-ui-*.vercel.app`, `https://home-hub-tiktok-ui-*.vercel.app`, `https://localhost:*`, `http://localhost:*`, `http://127.0.0.1:*`
- **Development Allowed Origins:** `http://localhost:*`, `http://127.0.0.1:*` (plus configured `app.cors.allowed-origins` / `app.frontend-url` when active profile is not `prod`/`production`/`render`)
- **Verification:** `P03ProductionCorsHardeningTest` (5/5) + `FloatingChatIntegrationTest` (4/4) + `ProductionSecurityConfigTest` (7/7) — **16/16 PASS** (`task-1827`).
