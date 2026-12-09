# HOMEHUB — BÁO CÁO KIỂM CHỨNG TỔNG THỂ & SẴN SÀNG PRODUCTION (FINAL VERIFICATION)

- **Dự án:** HomeHub (BuildingCare Platform)
- **Ngày kiểm tra thực tế:** 2026-12-09
- **Phạm vi kiểm tra:** Toàn bộ thay đổi mã nguồn qua Roadmap 4.1–4.5 và 3 hạng mục mở rộng (Quản lý hợp đồng căn hộ, Hoàn thiện hóa đơn/In A4/PDF/PNG, Tích hợp Google Sheets hai chiều).
- **Đối chiếu tài liệu gốc:**
  - [HOMEHUB_SYSTEM_AUDIT.md](file:///home/bear/Projects/HomeHub/docs/HOMEHUB_SYSTEM_AUDIT.md) — Đầy đủ 14 module, 11 hạng mục bảo mật/kỹ thuật, 5 luồng nghiệp vụ liên module và phân loại P0–P3 (được giữ nguyên làm mốc đối chiếu lịch sử, không xóa hay sửa sai lệch).
  - [HOMEHUB_PRODUCT_BACKLOG.md](file:///home/bear/Projects/HomeHub/docs/HOMEHUB_PRODUCT_BACKLOG.md) — Đầy đủ bảng 14 module, bảng Product Backlog 24 hạng mục đúng 9 cột yêu cầu, đánh giá chi tiết 5 nhóm nghiệp vụ cho chung cư 12 tầng / 60 căn hộ và Roadmap 4.1–4.5 (được giữ nguyên đầy đủ).
- **Nguyên tắc kiểm chứng:** Chỉ ghi nhận **Đã xác minh** khi đã đọc mã nguồn thực tế trên cả Frontend + Backend + Database/Migration và/hoặc chạy kiểm thử tự động thành công. Các dịch vụ bên ngoài chưa có credentials thật được ghi rõ là **Chưa xác minh thực tế**.

---

## 1. Hạng mục đã xác minh (Verified)

### 1.1. Kiểm tra Git Diff & Cấu trúc mã nguồn hiện tại
- Đã đối chiếu thay đổi giữa commit `HEAD` (`d96f7a8`) và working tree (95 file thay đổi, bổ sung các entity/service/controller/page/test/migration mới).
- Backend hiện có 17 Controllers, hệ thống migrations PostgreSQL/MySQL `V1`–`V4`, các module AI, Contract, Invoice PDF/PNG, Utility Meter, Preventive Maintenance, Building Documents và Google Sheets Two-Way Sync.
- Quét bảo mật trên working tree và bundle build (`frontend/dist/`): không phát hiện khóa API, private key PEM thật hay secret backend nào lọt vào cấu hình Git hoặc JS bundle phía trình duyệt.

### 1.2. Đối chiếu 14 Module trên Frontend, Backend, Database & Triển khai

| STT | Module | Frontend | Backend & API | Database / Migration | Trạng thái xác minh hiện tại |
|---|---|---|---|---|---|
| 1 | Auth & Authorization | `login/register/forgot/reset-password`, `auth-context.jsx`, `api.js` | `AuthController`, `AuthService`, `JwtService`, `SecurityConfig` | `users`, `roles`, `user_roles`, `refresh_tokens`, `password_reset_tokens` | **Đã xác minh code & test** (đã sửa StrictMode bootstrap refresh race, `JwtService` check `isEnabled()`, `ChangePasswordRequest` enforce 8+ ký tự mạnh, tắt demo/seed ở `prod`/`render`; còn 1 lưu ý nhỏ về JSON `refreshToken`, xem Mục 3) |
| 2 | Dashboard | 4 Dashboard (`admin`, `accountant`, `technician`, `resident`) | `DashboardReportController`, `DashboardService` | Tổng hợp trực tiếp từ DB (`invoices`, `complaints`, `residency_requests`) | **Đã xác minh code & test** (đã sửa `buildTechnicianPerformance()` chỉ đếm việc `ASSIGNED`/`IN_PROGRESS`/`WAITING_RESIDENT`) |
| 3 | Tài khoản & Nhân viên | `users-page.jsx`, `technicians-page.jsx`, `profile-page.jsx` | `UserController`, `UserService` | `users`, `user_roles`, `residents` | **Đã xác minh code & test** (`UserService` tự đồng bộ tạo/liên kết `Resident` khi tạo/gán role `RESIDENT`; có Sửa user & cấp liên kết reset MK) |
| 4 | Tòa nhà, Tầng & Căn hộ | `floors-page.jsx`, `apartments-page.jsx` | `BuildingController`, `BuildingService`, `ResidencyController` | `buildings`, `floors`, `apartments` + V1 partial unique index | **Đã xác minh code & test** (đã gắn `@PreAuthorize` đầy đủ cho `payment-accounts`, `directory`, `lookup*`; hỗ trợ soft-delete tái sử dụng mã/vị trí trên PostgreSQL qua V1) |
| 5 | Cư dân & Hợp đồng | `residents-page.jsx`, `residency-requests-page.jsx`, `resident-apartment-page.jsx`, `contracts-page.jsx` | `ResidencyController`, `ResidencyVerificationService`, `ContractController`, `ContractService` | `residents`, `apartment_owners`, `apartment_residents`, `residency_requests`, `residency_documents`, `apartment_contracts`, `contract_histories` | **Đã xác minh code & E2E** (đã vá NPE `updateResident` khi `idCardNumber == null`; đồng bộ `assignResidentToApartment` tạo `ApartmentOwner`; bổ sung module Hợp đồng `SALE`/`RENT`/`OTHER` tách bạch sở hữu vs thuê & cảnh báo 30/15/7 ngày) |
| 6 | Quản lý phương tiện | `vehicles-page.jsx` | `VehicleController`, `VehicleService` | `vehicles` + V1 partial unique index `(UPPER(license_plate)) WHERE status = 'ACTIVE'` | **Đã xác minh code & test** (hỗ trợ `MOTORBIKE`, `CAR`, `OTHER`; tự động deactivate xe khi kết thúc cư trú / chuyển căn / hết hạn thuê / chấm dứt hợp đồng) |
| 7 | Phí dịch vụ & Chỉ số Điện/Nước | `fees-page.jsx`, `utility-readings-page.jsx` | `FinanceController`, `UtilityMeterController`, `UtilityMeterService` | `fee_types`, `utility_meter_readings` (V2) | **Đã xác minh code & E2E** (`FeesPage` đã ẩn nút Thêm/Sửa với `MANAGER`; có bảng nhập chỉ số `USAGE` theo kỳ gắn vào tạo hóa đơn hàng loạt) |
| 8 | Hóa đơn, Thanh toán, In & Xuất PDF/PNG | `invoices-page.jsx`, `payments-page.jsx`, `invoice-print-preview.jsx` | `FinanceController`, `FinanceService`, `PdfDocumentService`, `DashboardReportController` | `invoices`, `invoice_items`, `payments`, `payment_accounts`, V4 | **Đã xác minh code & E2E** (thêm `CANCELLED`, Sửa/Hủy hóa đơn chưa thanh toán, In A4 `@media print`, PDF tiếng Việt NotoSans + PNG high-DPI tải thành công, hỗ trợ nợ `< 1.000đ` tất toán đủ, giữ `OVERDUE` khi trả 1 phần) |
| 9 | Quản lý phản ánh | `complaints-list-page.jsx`, `create-complaint-page.jsx`, `complaint-detail-page.jsx` | `ComplaintController`, `ComplaintService` | `complaints`, `complaint_assignments`, `complaint_attachments`, `complaint_comments`, `complaint_status_history`, `complaint_ratings` + V1 | **Đã xác minh code & test** (đã thêm `PESSIMISTIC_WRITE` + partial unique index `is_current=true`, SLA quét tự động quá hạn) |
| 10 | Công việc KTV & Bảo trì định kỳ | `technician-tasks-page.jsx`, `maintenance-page.jsx` | `ComplaintController`, `MaintenanceController`, `MaintenanceService` | `complaint_assignments`, `building_assets`, `maintenance_schedules`, `maintenance_logs` (V2) | **Đã xác minh code & E2E** (hỗ trợ QR Code `assetId` deep-link cho KTV vào thẳng thiết bị, lịch sử & chi phí bảo trì) |
| 11 | Thông báo | `announcements-page.jsx`, `resident-notifications-page.jsx`, `portal-layout.jsx` | `CommunicationController`, `NotificationService` | `announcements`, `notifications` | **Đã xác minh code & test** (`GET /api/announcements` và chi tiết theo ID đã lọc đúng theo `ALL_RESIDENTS`/`ROLE`/`APARTMENT`; đã sửa giao diện & API thông báo cho mọi vai trò) |
| 12 | Audit Log, Tài liệu & Cấu hình | `settings-logs-page.jsx`, `documents-page.jsx` | `UserController`, `ActivityLogService`, `SettingService`, `BuildingDocumentController`, `BuildingDocumentService` | `activity_logs`, `system_settings`, `building_documents` (V3) | **Đã xác minh code & E2E** (`ActivityLogService` đã thu thập IP; hỗ trợ `MAX_UPLOAD_SIZE_MB`, `BUILDING_NAME`, `BUILDING_ADDRESS`, `CONTRACT_ALERT_DAYS`; tài liệu xuất bản cho cư dân) |
| 13 | AI Complaint Assistant | `ai-complaint-assistant-page.jsx`, `ai-complaint/complaint-draft-card.jsx` | `AiComplaintController`, `AiComplaintAssistantService`, `GeminiLlmClient`, `AiComplaintSubmissionService` | Lưu metadata AI tách bạch trên `complaints` | **Đã xác minh với Gemini Stub HTTP `:19090`** (anti-duplicate `clientRequestId`, upload ảnh, sessionStorage theo `userId`, XSS sanitization, fallback form truyền thống; **chưa xác minh Gemini API thật**) |
| 14 | Báo cáo & Tích hợp Google Sheets | `reports-page.jsx`, `google-sheets-page.jsx` | `DashboardReportController`, `ExcelExportService`, `GoogleSheetsSyncController`, `GoogleSheetsSyncService` | `google_sheets_*` (V4) | **Đã xác minh với Sheets Mock HTTP `:19091`** (công nợ căn hộ, cơ cấu loại phí, CSV escape công thức, Excel `.xlsx`, sync 2 chiều 17 sheets có allowlist & giải quyết xung đột; **chưa xác minh Google Cloud thật**) |

### 1.3. Migrations PostgreSQL (V1–V4) & Tương thích MySQL/MariaDB Local
- **PostgreSQL (`backend/src/main/resources/db/migration/postgresql/`):**
  - `V1__constraints_and_indexes.sql`: Gỡ global unique cũ trên `apartments`, tạo partial unique index cho căn hộ đang hoạt động (`WHERE deleted_at IS NULL`), chỉ 1 phân công `is_current = true` trên `complaint_assignments`, chỉ 1 biển số `ACTIVE` trên `vehicles`, và 11 index truy vấn hiệu năng.
  - `V2__utility_and_maintenance.sql`: Bảng `utility_meter_readings`, `building_assets`, `maintenance_schedules`, `maintenance_logs`.
  - `V3__building_documents.sql`: Bảng `building_documents`.
  - `V4__contracts_invoices_google_sheets.sql`: Bảng `apartment_contracts`, `contract_histories`, `google_sheets_config`, `google_sheets_entity_mappings`, `google_sheets_sync_queue`, `google_sheets_sync_logs`, `google_sheets_conflicts`.
  - Thực thi tự động, idempotent qua `PostgresSchemaHardener` (`app_schema_migrations`) khi profile dùng PostgreSQL, không xóa/reset dữ liệu hiện có.
- **MySQL/MariaDB Local (`backend/src/main/resources/db/migration/mysql/`):**
  - Đã có đủ script tham chiếu `V1`–`V4` dùng `BIGINT AUTO_INCREMENT`, `DATETIME`, `DECIMAL`, `INDEX` tương thích MySQL/MariaDB; tuy nhiên `PostgresSchemaHardener` chỉ tự chạy cho PostgreSQL (Local MySQL dùng `JPA_DDL_AUTO=update` kết hợp chạy tay hoặc nạp script tham chiếu khi cần index).

### 1.4. Bảo mật, Concurrency, 5 Luồng Liên Module & Dòng tiền Hóa đơn
- **RBAC & IDOR:** `@EnableMethodSecurity` + `@PreAuthorize` chặt theo 5 vai trò; `BuildingService.requireResidentApartmentAccess` chặn IDOR trên căn hộ, hóa đơn, thanh toán, phản ánh, hợp đồng, thông báo. `GoogleSheetsSyncController` chặn hoàn toàn `RESIDENT` và giới hạn module được phép xem/sửa theo từng vai trò nhân viên. Đã sửa lỗi xếp chồng `z-index` (`.swal2-container { z-index: 10050 }`) để dialog SweetAlert2 không bị `<Modal z-[9990]>` che khuất thao tác xác nhận.
- **Transaction & Concurrency:**
  - `InvoiceRepository.findByIdForUpdate`, `PaymentRepository.findByIdForUpdate`, `ComplaintRepository.findByIdForUpdate` dùng `@Lock(LockModeType.PESSIMISTIC_WRITE)`.
  - `@Transactional` bao toàn bộ các tác vụ tài chính, duyệt cư trú, xác minh hợp đồng, phân công KTV, và outbox event `SyncChangeEvent` (`@TransactionalEventListener(AFTER_COMMIT)`).
- **Hóa đơn, Nợ lẻ, Thanh toán một phần & OVERDUE:**
  - `FinanceDtos.CreatePaymentRequest` dùng `@DecimalMin("0.01")`; `FinanceService.createPayment` cho phép tất toán đủ khoản nợ lẻ `< 1.000đ` khi `amount == invoice.getRemainingAmount()`, đồng thời chặn tổng `PENDING payments + amount > remainingAmount`.
  - `confirmPayment` giữ nguyên `InvoiceStatus.OVERDUE` nếu hóa đơn đang quá hạn hoặc `dueDate < today` dù mới trả một phần; chỉ chuyển `PAID` khi `remainingAmount == 0`.
  - `ScheduledOperationsService.runOverdueInvoiceSweep()` tự động chuyển `OVERDUE` theo lịch cron (`app.jobs.invoice-overdue-cron`).
- **5 Luồng nghiệp vụ liên module:**
  1. Cư dân (`createUser` / tự đăng ký / offline intake -> kích hoạt -> xác minh căn hộ & hợp đồng -> sở hữu/cư trú/log) — **Đã xác minh**.
  2. Tài chính (`UtilityMeterReading` -> tạo hóa đơn đơn/hàng loạt -> thông báo -> nộp chuyển khoản -> thông báo Kế toán -> đối soát có lock -> A4 Print/PDF/PNG & scheduler quá hạn) — **Đã xác minh**.
  3. Phản ánh & Bảo trì (AI Assistant stub / Form -> SLA -> phân công có lock -> xử lý / QR thiết bị / bảo trì định kỳ -> đánh giá) — **Đã xác minh**.
  4. Phương tiện ↔ Cư trú ↔ Phí gửi xe (đăng ký xe -> tính phí `MOTORBIKE`/`CAR`/`OTHER` -> ngưng xe tự động khi kết thúc cư trú/hết hạn thuê/chấm dứt hợp đồng) — **Đã xác minh**.
  5. Hợp đồng căn hộ & Google Sheets Sync (tạo/upload scan -> xác minh SALE/RENT tách quyền sở hữu/thuê -> cảnh báo 30/15/7 ngày -> đồng bộ 2 chiều theo allowlist & giải quyết xung đột) — **Đã xác minh (với Mock Sheets HTTP)**.

### 1.5. Upload & Truy cập File giữa Vercel và Render
- Kiểm tra file thực tế từ mã nguồn ([FileStorageService.java](file:///home/bear/Projects/HomeHub/backend/src/main/java/com/buildingcare/service/FileStorageService.java), [formatters.js](file:///home/bear/Projects/HomeHub/frontend/src/utils/formatters.js#L1-L13)):
  - Validate dung lượng (hỗ trợ `MAX_UPLOAD_SIZE_MB`), phần mở rộng, `Content-Type` và **magic bytes** (`.jpg/.jpeg`, `.png`, `.webp`, `.pdf`).
  - Khi cấu hình đủ `CLOUDINARY_CLOUD_NAME`, `CLOUDINARY_API_KEY`, `CLOUDINARY_API_SECRET`: tự động upload lên Cloudinary qua HTTPS (folder `buildingcare` cho ảnh phản ánh/thanh toán, `buildingcare-private` cho tài liệu cư trú/tòa nhà, `buildingcare-contracts` cho file hợp đồng) — không lưu vào container ephemeral disk của Render.
  - Tài liệu nhạy cảm (`residency_documents`, `building_documents`, `apartment_contracts`) truy cập qua API có xác thực + kiểm tra quyền (`/api/contracts/{id}/document/download`, `/api/residency-documents/{docId}/download`, `/api/documents/{id}/download`) kèm header `X-Content-Type-Options: nosniff` (đã bổ sung `nosniff` cho `ContractController` trong đợt kiểm chứng cuối).
  - Cấu hình Vercel PWA & SPA Rewrite: Đã kiểm tra [vercel.json](file:///home/bear/Projects/HomeHub/vercel.json) và cập nhật rule loại trừ `manifest.webmanifest` và `sw.js` khỏi SPA fallback rewrite `/index.html` để PWA hoạt động đúng trên Vercel.
  - Frontend `resolveMediaUrl` tự động nối origin của `VITE_API_BASE_URL` cho URL tương đối `/uploads/...` khi chưa bật Cloudinary.

---

## 2. Hạng mục chưa xác minh (Unverified — Do thiếu môi trường / credentials thật)

1. **PostgreSQL Production (Render) & MySQL/MariaDB Local Server thật:** Tất cả kiểm thử tự động chạy trên H2 in-memory (`MODE=MySQL`). Script `postgresql/V1`–`V4` và `mysql/V1`–`V4` được kiểm tra bằng code review + `PostgresQueryCompatibilityTest`, chưa chạy migrate trực tiếp lên PostgreSQL 15/16 hoặc MariaDB/MySQL thật.
2. **Google Gemini API thật:** E2E mới kiểm chứng qua local Gemini HTTP stub (`127.0.0.1:19090`); chưa gọi tới `generativelanguage.googleapis.com` với `AI_API_KEY` thật.
3. **Google Cloud Service Account & Google Sheets API thật:** Integration test & E2E mới kiểm chứng ký RS256 OAuth2 JWT + API v4 qua Mock HTTP (`127.0.0.1:19091`); chưa kết nối tới `oauth2.googleapis.com` và `sheets.googleapis.com` trên Google Workspace thật.
4. **Cloudinary Production Storage thật:** Chưa chạy upload & tải lại thực tế qua `api.cloudinary.com` và Render container restart thật do chưa có credentials `CLOUDINARY_*`.
5. **SMTP Email thật & Cross-Domain Cookie Safari/Mobile (Vercel ↔ Render):** Chưa test gửi email `forgot-password` / `offline activation` qua SMTP thật và chưa test cookie `SameSite=None; Secure` giữa domain Vercel thật và Render thật trên trình duyệt di động có chặn cookie bên thứ ba.

---

## 3. Lỗi & Hạn chế còn tồn tại (Known Gaps in Code)

1. **`AuthResponse` vẫn trả `refreshToken` trong JSON body (Mức độ: Trung bình):** Tại [AuthService.java](file:///home/bear/Projects/HomeHub/backend/src/main/java/com/buildingcare/service/AuthService.java#L367-L375), `buildAuthResponse` vẫn điền trường `refreshToken` vào payload JSON khi đăng nhập/đăng ký/refresh dù Frontend đã sử dụng cookie `HttpOnly` `bc_refresh_token` (`AuthController`).
2. **File SQL MySQL `V1`–`V3` chưa tự động chạy lúc khởi động & không dùng `IF NOT EXISTS` (Mức độ: Thấp):** `PostgresSchemaHardener` chỉ chạy `db/migration/postgresql/*`; các file `db/migration/mysql/V1..V3` chứa lệnh `CREATE INDEX` thuần để chạy thủ công khi dùng MySQL/MariaDB local.
3. **Model Gemini mặc định trong `render.yaml` (Mức độ: Cao khi bật AI):** [render.yaml](file:///home/bear/Projects/HomeHub/render.yaml#L72-L75) đang ghi `AI_MODEL=gemini-3.8-flash` và `AI_FALLBACK_MODEL=gemini-3.1-flash-lite` — cần đối chiếu model ID đang còn hiệu lực tại Google AI Studio trước khi bật `AI_COMPLAINT_ENABLED=true`.
4. **Quyền sửa/ngưng xe trong cùng căn hộ (Mức độ: Thấp):** `VehicleService` cho phép mọi thành viên cư trú hợp lệ trong cùng căn hộ sửa/ngưng xe của thành viên khác trong căn hộ đó (`requireResidentApartmentAccess`), chưa giới hạn riêng người đăng ký/chủ hộ nếu muốn phân quyền chi tiết hơn.
5. **Tối ưu & phạm vi nhỏ ở Finance (`FinanceService`):** `markOverdueInvoices()` ([FinanceService.java](file:///home/bear/Projects/HomeHub/backend/src/main/java/com/buildingcare/service/FinanceService.java#L361-L378)) vẫn đọc `invoiceRepository.findAll()` về Java trước khi lọc; `generateBatchInvoices()` ([FinanceService.java](file:///home/bear/Projects/HomeHub/backend/src/main/java/com/buildingcare/service/FinanceService.java#L276-L280)) hiện chỉ tạo hàng loạt cho căn `OCCUPIED` (căn `EMPTY` có chủ sở hữu cần lập đơn lẻ nếu thu phí quản lý); chưa tách endpoint riêng `GET /api/payments/my` cho cư dân tra cứu lịch sử giao dịch độc lập ngoài chi tiết hóa đơn.

---

## 4. Rủi ro Production (Production Risks)

1. **Mất toàn bộ file upload nếu chạy Render Free mà chưa cấu hình Cloudinary (Nghiêm trọng — P0 vận hành):** Render Free không có persistent disk (`UPLOAD_DIR=/app/uploads`, `PRIVATE_UPLOAD_DIR=/app/private-uploads`). Container restart/redeploy sẽ làm mất ảnh phản ánh, chứng từ thanh toán, tài liệu cư trú và bản scan hợp đồng cũ trừ khi điền đủ 3 biến `CLOUDINARY_*`.
2. **Hết hạn Database Render Free sau 30 ngày & chưa có backup tự động (Cao):** `render.yaml` đang để `buildingcare-db` ở `plan: free` — cần nâng gói trả phí khi vận hành thật hoặc thiết lập lịch `pg_dump` định kỳ ra lưu trữ ngoài theo runbook.
3. **Chính sách trình duyệt chặn Cookie bên thứ ba (`Vercel` ↔ `Render` khác domain) (Trung bình–Cao):** Nếu trình duyệt người dùng (đặc biệt Safari / iOS) chặn third-party cookie `SameSite=None`, luồng F5 tải lại trang giữ phiên qua `/api/auth/refresh` sẽ bị mất phiên và yêu cầu đăng nhập lại trừ khi cấu hình reverse proxy cùng domain (Vercel rewrite `/api/*` sang Render) hoặc dùng custom domain con chung root domain (vd. `app.domain.vn` và `api.domain.vn`).
4. **Rate Limiter `PasswordResetRateLimiter` & `AiChatRateLimiter` lưu trên RAM (Thấp–Trung bình):** Sẽ reset bộ đếm khi Render restart hoặc scale >1 instance.

---

## 5. Kết quả kiểm thử thực tế (Thực thi sau các chỉnh sửa cuối cùng)

| Bộ kiểm thử | Lệnh chạy | Kết quả thực tế quan sát được | Phạm vi / Điều kiện |
|---|---|---|---|
| **Backend Unit & Integration Tests** | `cd backend && ./mvnw clean test` | **54/54 PASS** (`Failures: 0, Errors: 0, Skipped: 0`, 49.169s) | Chạy sau sửa lỗi cuối trên Spring profile `test` (H2 `MODE=MySQL`); tích hợp kiểm tra Contract/Invoice PDF & PNG/Google Sheets/AI/Security/Audit/Operations |
| **Frontend Unit Tests** | `cd frontend && npm test` | **6/6 PASS** (`fail: 0`, `skipped: 0`) | `node --test tests/*.test.mjs` (AI draft helpers + `editedFields`, error formatting, sessionStorage, QR encoder) |
| **Frontend Production Build & Secret Scan** | `cd frontend && npm run build` + `grep dist/` | **BUILD SUCCESS** (`✓ built in 2.99s`, `1,219.48 kB`), **0 secret backend trong `dist/`** | Kiểm tra sau chỉnh sửa cuối cùng trên `frontend/src/` và `vercel.json` |
| **Playwright E2E Suite (Chromium)** | `cd frontend && npm run test:e2e` | **6/6 PASS** (`33.5s`) | H2 cô lập + Gemini Stub (`127.0.0.1:19090`) + Google Sheets Mock (`127.0.0.1:19091`); chạy qua AI Complaint, Security/IDOR, Responsive 375–1920px, Maintenance QR + Documents + Reports + PWA, Contract SALE/RENT + Invoice Print/PDF/PNG + Google Sheets Sync/Import/Conflict |

---

## 6. Các cấu hình còn thiếu cần người vận hành bổ sung trước khi chạy Production

Trong [render.yaml](file:///home/bear/Projects/HomeHub/render.yaml), [backend/.env.example](file:///home/bear/Projects/HomeHub/backend/.env.example) và Vercel Project Settings:

1. **Render Secrets bắt buộc cho bảo mật & lưu trữ bền vững:**
   - `APP_BOOTSTRAP_ADMIN_USERNAME`, `APP_BOOTSTRAP_ADMIN_PASSWORD`, `APP_BOOTSTRAP_ADMIN_EMAIL` (tạo Admin đầu tiên an toàn khi `APP_DEMO_ACCOUNTS_ENABLED=false`).
   - `CLOUDINARY_CLOUD_NAME`, `CLOUDINARY_API_KEY`, `CLOUDINARY_API_SECRET` (bắt buộc để không mất file khi Render restart).
   - `CORS_ALLOWED_ORIGINS` & `FRONTEND_URL`: Cập nhật đúng URL domain Vercel thực tế nếu đổi domain.
2. **SMTP Quên mật khẩu & Onboarding Offline:**
   - `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_FROM`.
3. **Google Gemini AI (nếu bật):**
   - `AI_COMPLAINT_ENABLED=true`, `AI_API_KEY`, và kiểm tra/cập nhật `AI_MODEL` / `AI_FALLBACK_MODEL` theo model ID hợp lệ hiện tại.
4. **Google Sheets Integration (nếu bật):**
   - `GOOGLE_SHEETS_ENABLED=true`, `GOOGLE_SHEETS_SPREADSHEET_ID`, `GOOGLE_SERVICE_ACCOUNT_JSON` (chia sẻ quyền Editor cho email Service Account trên Google Sheet).
5. **Vercel Frontend Environment:**
   - `VITE_API_BASE_URL` trỏ về URL Render Backend chính thức (hoặc proxy `/api`).

---

## 7. Danh sách việc cần làm tiếp theo (P0 – P3)

### P0 — Bắt buộc trước khi mở người dùng thật
1. Điền đầy đủ Render Secret vars: `CLOUDINARY_*` (tránh mất file trên ephemeral disk), `APP_BOOTSTRAP_ADMIN_*`, `MAIL_*`, và xác nhận `CORS_ALLOWED_ORIGINS` đúng domain Vercel chính thức.
2. Nâng gói PostgreSQL khỏi Render Free (hoặc thiết lập backup tự động `pg_dump` ngoài Render) để tránh mất dữ liệu sau 30 ngày.
3. Chạy smoke test thực tế trên staging PostgreSQL Production (kiểm tra `PostgresSchemaHardener` V1–V4 chạy thành công, sau đó cân nhắc chuyển `JPA_DDL_AUTO=validate`).

### P1 — Quan trọng cần xác minh thực tế sau cấu hình
4. Kiểm thử end-to-end với credentials thật cho 3 dịch vụ ngoài: Google Gemini API (và sửa `AI_MODEL` nếu model ID mặc định trả 404), Google Sheets Service Account thật, và Cloudinary signed upload + re-download sau restart Render.
5. Kiểm tra luồng đăng nhập giữ phiên trên Safari/iOS giữa Vercel ↔ Render; nếu gặp chặn cookie bên thứ ba, cấu hình custom domain chung root domain hoặc Vercel rewrite `/api/*`.
6. (Bảo mật nâng cao) Cân nhắc bỏ hẳn trường `refreshToken` trong JSON body của `AuthResponse` khi client web đã hoàn toàn dùng cookie `HttpOnly`.

### P2 — Cải thiện vận hành & bảo trì
7. Chuẩn hóa quy trình áp dụng migration cho MySQL/MariaDB local (tạo/chạy script đồng bộ an toàn tương tự `PostgresSchemaHardener` hoặc tách profile Flyway).
8. Giảm bớt kích thước JS bundle Frontend (`1,219 kB` chunk đơn) bằng route-based code splitting (`React.lazy`).
9. Thêm quy tắc tùy chọn chỉ người tạo xe hoặc chủ hộ chính mới được chỉnh sửa/hủy phương tiện trong căn hộ nếu BQL yêu cầu.

### P3 — Tối ưu mở rộng dài hạn
10. Thay rate limiter in-memory (`AiChatRateLimiter`, `PasswordResetRateLimiter`) bằng Redis/DB nếu chạy đa instance.
11. Bổ sung audit alert/monitoring (health metrics, cảnh báo lỗi sync Google Sheets thất bại sau `retry_limit`) và diễn tập backup/restore định kỳ.
