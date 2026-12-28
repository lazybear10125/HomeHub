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

---

## P1 Business Logic & Deployment Hardening (`fix/homehub-production-readiness`)

### P1.1 — Invoice Cancellation & Re-Billing (`PASS`)
- **Commit:** `6be6a1f`
- **Files:** `Invoice.java`, `InvoiceRepository.java`, `UtilityMeterReadingRepository.java`, `FinanceService.java`, `PostgresSchemaHardener.java`, `V12__invoice_active_period_key.sql` (MySQL & PostgreSQL), `database/apartment_management.sql`, `P11InvoiceCancellationTest.java`, `P05SchemaValidationReproductionTest.java`
- **Verification:** `P11InvoiceCancellationTest` (3/3) + `P05SchemaValidationReproductionTest` (2/2) + `ContractsInvoicesSheetsIntegrationTest` (4/4) + `Stage5And6OperationsIntegrationTest` (3/3) — **12/12 PASS**.

### P1.2 — Batch Invoice Supplementation After Utility Invoices (`PASS`)
- **Commit:** `9cfa232`
- **Files:** `FinanceController.java`, `FinanceService.java`, `P12BatchAfterUtilityInvoicesTest.java`
- **Verification:** `P12BatchAfterUtilityInvoicesTest` (2/2) + `P11InvoiceCancellationTest` (3/3) + `Stage5And6OperationsIntegrationTest` (3/3) — **8/8 PASS**.

### P1.3 — `Asia/Ho_Chi_Minh` Timezone & Cron Recovery (`PASS`)
- **Commit:** `9bf26d3`
- **Files:** `BuildingCareApplication.java`, `backend/Dockerfile`, `application.yml`, `ScheduledOperationsService.java`, `ResidencyVerificationService.java`, `SettingService.java`, `ScheduledOperationsCoordinator.java`, `InternalJobsController.java`, `SecurityConfig.java`, `frontend/src/utils/formatters.js`, `application-test.yml`, `P13TimezoneAndCronHardeningTest.java`
- **Verification:** `P13TimezoneAndCronHardeningTest` — **2/2 PASS**. (Dữ liệu lịch sử cũ trong DB được giữ nguyên, chỉ chuẩn hóa runtime `Asia/Ho_Chi_Minh`).

### P1.4 — Docker Self-Hosted Web, Nginx & WebSocket Proxy (`PASS` config / `BLOCKED` Docker runtime)
- **Commit:** `5bcad8b`
- **Files:** `frontend/src/services/api.js`, `frontend/Dockerfile`, `frontend/nginx.conf`, `docker-compose.yml`, `frontend/tests/api-url.test.mjs`
- **Verification:** `npm test` (**33/33 PASS**), `npm run lint` (**0 errors**), `npm run build` (**PASS**). `docker compose up` runtime trên máy hiện tại ghi nhận **BLOCKED** do không có `docker`.

### P1.5 — Email Environment & Transient Retry (`PASS`)
- **Commit:** `3fc68c2`
- **Files:** `render.yaml`, `EmailService.java`, `P15EmailConfigurationTest.java`
- **Verification:** `P15EmailConfigurationTest` — **3/3 PASS**.

### P1.6 — Login Brute Force Protection & Trusted Proxy IP Resolution (`PASS`)
- **Files:** `ClientIpResolver.java`, `LoginAttemptService.java`, `AuthService.java`, `AuthController.java`, `P16LoginBruteForceProtectionTest.java`
- **Verification:** `P16LoginBruteForceProtectionTest` — **3/3 PASS**.


---

## P2 Potential Bugs & Concurrency Hardening (`fix/homehub-production-readiness`)

### P2.1 & P2.2 — Payment Rejection Locking & Reusing Rejected `transaction_reference` (`PASS`)
- **Commit:** `5c701dd`
- **Files:** `Payment.java`, `PaymentRepository.java`, `FinanceService.java`, `PostgresSchemaHardener.java`, `V13__payment_active_tx_ref_and_residency_lock.sql` (MySQL & PostgreSQL), `database/apartment_management.sql`, `P21AndP22PaymentConcurrencyAndTxRefTest.java`
- **Verification:** `P21AndP22PaymentConcurrencyAndTxRefTest` (2/2) + `P05SchemaValidationReproductionTest` (2/2) — **4/4 PASS**.

### P2.3 — Concurrency Locks on Residency Approval, Inspection & Finance Notifications (`PASS`)
- **Commit:** `205117f`
- **Files:** `ApartmentResident.java`, `ApartmentResidentRepository.java`, `ResidencyVerificationService.java`, `InspectionRequestRepository.java`, `InspectionService.java`, `FinanceNotificationRepository.java`, `FinanceNotificationService.java`, `P23ConcurrencyLockingTest.java`
- **Verification:** `P23ConcurrencyLockingTest` (1/1) + `P05SchemaValidationReproductionTest` (2/2) — **3/3 PASS**.

### P2.4 — Vehicle License Plate Canonicalization (`29A-12345` vs `29A12345`) (`PASS`)
- **Commit:** `b865f4c`
- **Files:** `VehicleService.java`, `P24VehiclePlateNormalizationTest.java`
- **Verification:** `P24VehiclePlateNormalizationTest` — **1/1 PASS**.

### P2.6 — Cloudinary Protected Asset Storage (`type=authenticated`) (`PASS`)
- **Commit:** `669a441`
- **Files:** `FileStorageService.java`, `P26CloudinaryPrivateAssetTest.java`
- **Verification:** `P26CloudinaryPrivateAssetTest` (1/1) + `ContractsInvoicesSheetsIntegrationTest` (4/4) — **5/5 PASS**.

### P2.7 — Multi-Tab Refresh Token Coordination & Grace Cache (`PASS`)
- **Commit:** `f3fc8e7`
- **Files:** `AuthService.java`, `frontend/src/services/api.js`, `P27MultiTabRefreshTest.java`
- **Verification:** `P27MultiTabRefreshTest` (1/1) + `ProductionSecurityConfigTest` (7/7) — **8/8 PASS**.

### P2.8 & P2.9 — HVAC `PENDING` Recommendation Guard & Inspection `NEEDS_REWORK` Checklist Guard (`PASS`)
- **Commit:** `475a168`
- **Files:** `HvacAiService.java`, `InspectionService.java`, `P28AndP29HvacAndInspectionGuardsTest.java`
- **Verification:** `P28AndP29HvacAndInspectionGuardsTest` + `*Hvac*` + `*Inspection*` — **10/10 PASS**.

### P2.5, P2.10, P2.11 — Items Pending Business Decision (`NEEDS APPROVAL`)
- **P2.5 (`NEEDS APPROVAL`):** `ComplaintService.getComplaints(...)` đã lọc theo `residentId` của chính người gửi (nên người thuê mới không xem được phản ánh của người ở trước). Cần xác nhận quyền xem SĐT/phản ánh giữa các thành viên đang cùng ở trong một hộ.
- **P2.10 (`NEEDS APPROVAL`):** `FinanceService.java` hiện từ chối thanh toán vượt quá `remainingAmount`. Cần xác nhận khi cư dân chuyển khoản thừa tiền thật thì ghi nhận thành số dư tín dụng (credit balance) hay hoàn tiền (refund).
- **P2.11 (`NEEDS APPROVAL`):**
  1. `ContractService.terminateContract(...)` hiện chỉ tự động kết thúc cư trú (`endLinkedTenancy`) với `ContractType.RENT`, chưa kết thúc quyền sở hữu với `ContractType.SALE`. Cần xác nhận có kết thúc quyền sở hữu khi chấm dứt hợp đồng mua bán hay không.
  2. `UtilityMeterService.confirmReading(...)` hiện gán `consumption = 0` khi chỉ số mới nhỏ hơn chỉ số cũ (`resolveDecreaseAnomaly == true`). Cần xác nhận nghiệp vụ khi thay đồng hồ.

### Ghi chú các hạng mục P1 mở rộng mới phát sinh trong `LOI_TIEM_AN_HOMEHUB.md` (`PENDING`)
- Các hạng mục `[C]` số `3` (`assignWorkOrder`), `4` (`returnTask`), `5` (`WAITING_RESIDENT`), `6` (`PENDING_APPROVAL` inspection lock), `7` (`reworkRound` acceptance record), và `12` (Cloudinary persistence) chưa nằm trong phạm vi P1 ban đầu và đang chờ xác nhận triển khai tiếp.
