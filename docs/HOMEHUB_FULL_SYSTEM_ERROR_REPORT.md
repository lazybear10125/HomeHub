# HOMEHUB – FULL SYSTEM ERROR AUDIT & FIX REPORT

**Ngày cập nhật:** 2026-12-09  
**Phạm vi:** Toàn bộ mã nguồn Backend (Java 21 / Spring Boot 3.5.15), Frontend (React 18 / Vite / Tailwind CSS), Database migrations (PostgreSQL & MySQL/MariaDB), cấu hình triển khai (`render.yaml`, `vercel.json`, `application*.yml`), phân quyền 5 vai trò (`ADMIN`, `MANAGER`, `ACCOUNTANT`, `TECHNICIAN`, `RESIDENT`) và kiểm thử E2E trên Chromium.

---

## 1. Tổng hợp kết quả kiểm tra & sửa lỗi

- **Tổng số lỗi phát hiện trong đợt audit:** **7 lỗi mới** (1 P0, 4 P1, 2 P2) + **3 điểm lưu ý kỹ thuật P3 / môi trường** (chưa đổi hành vi nghiệp vụ hoặc cần cấu hình/tài nguyên Production).
- **Tổng số lỗi đã sửa trực tiếp trong mã nguồn:** **7/7 lỗi (P0–P2)**, kèm kiểm thử hồi quy tự động.
  *(Ngoài ra đã xác nhận 2 bản vá hoàn thiện trước đó vẫn hoạt động ổn định: header `X-Content-Type-Options: nosniff` tại `ContractController.java` và loại trừ `manifest.webmanifest`/`sw.js` khỏi SPA rewrite trong `vercel.json`.)*
- **Tình trạng hiện tại trong môi trường kiểm thử:** **0 lỗi HTTP 500**, **0 lỗi API 4xx ngoài mong muốn**, **0 JS `pageerror`/`console.error`**, tất cả Backend integration tests, Frontend unit tests, Production build và Playwright E2E tests đều **PASS 100%**.

---

## 2. Chi tiết lỗi đã phát hiện & sửa chữa (P0 → P2)

### Lỗi P0 (1 lỗi)

1. **HTTP 500 `DataIntegrityViolationException` khi tạo hoặc gán vai trò `RESIDENT` không có số điện thoại / trùng số điện thoại**
   - **Mức độ:** P0 (lỗi HTTP 500 làm sập luồng tạo user cư dân).
   - **Nguyên nhân gốc:** `Resident.phone` trước đó khai báo `@Column(nullable = false, length = 20)`, nhưng `UserService.ensureResidentForUser()` (gọi từ `POST /api/users` và `PUT /api/users/{id}/roles`) chủ động gán `phone = null` khi `user.getPhone()` rỗng hoặc trùng với cư dân đã tồn tại, dẫn tới lỗi ràng buộc `NOT NULL` trên cột `residents.phone` khi lưu `Resident`. Trong UI `/admin/users`, trường `Số điện thoại` là không bắt buộc.
   - **Khắc phục:**
     - Chuyển `Resident.phone` thành nullable (`@Column(length = 20)`).
     - Bổ sung migration PostgreSQL `V5__nullable_resident_phone.sql` và đăng ký vào `PostgresSchemaHardener` để tự động áp dụng idempotent trên PostgreSQL Production.
     - Bổ sung migration tham chiếu MySQL/MariaDB `V5__nullable_resident_phone.sql`.
     - Cập nhật `ResidentRepository.searchResidentsByPattern()` dùng `COALESCE(r.phone, '')` để tìm kiếm an toàn khi `phone` là `NULL`.
     - Bổ sung test tích hợp `Stage5And6OperationsIntegrationTest.createResidentUserWithoutPhoneAndLongActivityLog()` và ca E2E tạo tài khoản `RESIDENT` không nhập SĐT.

### Lỗi P1 (4 lỗi)

2. **Lỗi validation Zod thô (`Expected string, received null`) khi mở form Sửa cư dân có `phone = null`**
   - **Mức độ:** P1.
   - **Nguyên nhân gốc:** `ResidentsPage.openEdit(r)` truyền trực tiếp `fullName: r.fullName` và `phone: r.phone` vào `react-hook-form` (`residentSchema` dùng `z.string()`), gây lỗi schema thô bằng tiếng Anh nếu bản ghi `Resident` có `phone = null`.
   - **Khắc phục:** Chuẩn hóa fallback `fullName: r.fullName || ''` và `phone: r.phone || ''` trong `ResidentsPage.jsx`.

3. **Nguy cơ NPE (HTTP 500) ở `BuildingService.createResident()` và `DataIntegrityViolationException` ở `ActivityLogService.log()`**
   - **Mức độ:** P1.
   - **Nguyên nhân gốc:**
     - `BuildingService.createResident()` gọi `req.getIdCardNumber().trim()` không kiểm tra `null` (khác với `updateResident()`).
     - `ActivityLogService.log()` không cắt độ dài trước khi lưu vào các cột `details` (1000), `action` (80), `username` (60), `entityType` (60), dễ gây lỗi database nếu nhật ký dài hơn giới hạn cột và làm rollback transaction nghiệp vụ.
   - **Khắc phục:** Thêm null-guard trong `BuildingService.createResident()` và helper `truncate(...)` đúng giới hạn cột trong `ActivityLogService.java`.

4. **`FinanceService.markOverdueInvoices()` tải toàn bộ bảng `invoices` vào bộ nhớ**
   - **Mức độ:** P1 (hiệu năng / độ ổn định khi dữ liệu lớn).
   - **Nguyên nhân gốc:** Gọi `invoiceRepository.findAll()` rồi lọc bằng Java Stream thay vì truy vấn có điều kiện ở tầng SQL.
   - **Khắc phục:** Bổ sung `InvoiceRepository.findOverdueCandidates(today, List.of(InvoiceStatus.UNPAID, InvoiceStatus.PARTIALLY_PAID))` với `JOIN FETCH i.apartment` và cập nhật `FinanceService.markOverdueInvoices()`.

5. **`FloorsPage` gợi ý `floorNumber` mặc định bị sai/trùng (`409 Conflict`)**
   - **Mức độ:** P1.
   - **Nguyên nhân gốc:** `openCreate()` dùng `floors.length + 1` trên toàn danh sách `floors` (gồm nhiều tòa nhà hoặc bị hổng số khi từng xóa tầng), dễ gợi ý số tầng sai hoặc trùng tầng đã tồn tại.
   - **Khắc phục:** Tính `max(floorNumber) + 1` theo đúng `buildingId` đang chọn trong `FloorsPage.jsx`.

### Lỗi P2 (2 lỗi)

6. **`ComplaintsListPage` thiếu `residentMode` trong dependency array của `useEffect`**
   - **Mức độ:** P2.
   - **Nguyên nhân gốc:** `useEffect(() => { load(0); }, [debouncedKeyword, statusFilter, categoryId])` thiếu `residentMode` so với `InvoicesPage` / `VehiclesPage`.
   - **Khắc phục:** Bổ sung `residentMode` vào dependency array trong `complaints-list-page.jsx`.

7. **`ReportsPage` gửi request `/api/reports/financial` liên tục theo từng ký tự gõ ở ô `Năm`**
   - **Mức độ:** P2.
   - **Nguyên nhân gốc:** Gọi `load()` trực tiếp trên state `year` chưa debounce khiến gõ `2026` phát sinh 4 request liên tiếp (`2`, `20`, `202`, `2026`).
   - **Khắc phục:** Áp dụng `useDebounce(year, 350)` trong `reports-page.jsx`.

---

## 3. Danh sách file đã thay đổi / bổ sung trong đợt audit

### Backend & Migrations
- [Resident.java](file:///home/bear/Projects/HomeHub/backend/src/main/java/com/buildingcare/entity/Resident.java)
- [ResidentRepository.java](file:///home/bear/Projects/HomeHub/backend/src/main/java/com/buildingcare/repository/ResidentRepository.java)
- [InvoiceRepository.java](file:///home/bear/Projects/HomeHub/backend/src/main/java/com/buildingcare/repository/InvoiceRepository.java)
- [BuildingService.java](file:///home/bear/Projects/HomeHub/backend/src/main/java/com/buildingcare/service/BuildingService.java)
- [ActivityLogService.java](file:///home/bear/Projects/HomeHub/backend/src/main/java/com/buildingcare/service/ActivityLogService.java)
- [FinanceService.java](file:///home/bear/Projects/HomeHub/backend/src/main/java/com/buildingcare/service/FinanceService.java)
- [PostgresSchemaHardener.java](file:///home/bear/Projects/HomeHub/backend/src/main/java/com/buildingcare/config/PostgresSchemaHardener.java)
- [V5__nullable_resident_phone.sql (PostgreSQL)](file:///home/bear/Projects/HomeHub/backend/src/main/resources/db/migration/postgresql/V5__nullable_resident_phone.sql)
- [V5__nullable_resident_phone.sql (MySQL/MariaDB)](file:///home/bear/Projects/HomeHub/backend/src/main/resources/db/migration/mysql/V5__nullable_resident_phone.sql)
- [Stage5And6OperationsIntegrationTest.java](file:///home/bear/Projects/HomeHub/backend/src/test/java/com/buildingcare/Stage5And6OperationsIntegrationTest.java)

### Frontend & Playwright E2E
- [residents-page.jsx](file:///home/bear/Projects/HomeHub/frontend/src/pages/admin/residents-page.jsx)
- [floors-page.jsx](file:///home/bear/Projects/HomeHub/frontend/src/pages/admin/floors-page.jsx)
- [complaints-list-page.jsx](file:///home/bear/Projects/HomeHub/frontend/src/pages/admin/complaints-list-page.jsx)
- [reports-page.jsx](file:///home/bear/Projects/HomeHub/frontend/src/pages/accountant/reports-page.jsx)
- [full-role-audit.spec.mjs](file:///home/bear/Projects/HomeHub/frontend/e2e/full-role-audit.spec.mjs)
- [full-module-crud-audit.spec.mjs](file:///home/bear/Projects/HomeHub/frontend/e2e/full-module-crud-audit.spec.mjs)

### Tài liệu
- [HOMEHUB_FULL_SYSTEM_ERROR_REPORT.md](file:///home/bear/Projects/HomeHub/docs/HOMEHUB_FULL_SYSTEM_ERROR_REPORT.md)

---

## 4. Phạm vi module & API đã kiểm tra

### 19 nhóm module đã rà soát
1. Dashboard & Thống kê (`ADMIN/MANAGER`, `ACCOUNTANT`, `TECHNICIAN`, `RESIDENT`).
2. Tòa nhà, Tầng & Căn hộ (`/api/buildings`, `/api/floors`, `/api/apartments`, tra cứu mã & vị trí căn hộ).
3. Tài khoản & Phân quyền (`/api/users`, `/api/roles`, khóa/mở khóa, gửi reset mật khẩu).
4. Cư dân, Chủ sở hữu & Xác minh cư trú (`/api/residents`, `/api/residency-requests`, `/api/manager/residency-requests`, lời mời cư trú, tài liệu xác minh).
5. Hợp đồng căn hộ (`/api/contracts`, upload/download bảo mật, xác minh, gia hạn, chấm dứt).
6. Phương tiện (`/api/vehicles`, `/api/vehicles/my`).
7. Phí & Khoản thu (`/api/fees`).
8. Hóa đơn & Thanh toán (`/api/invoices`, `/api/payments`, `/api/payment-accounts`, PDF/PNG hóa đơn, phiếu thu PDF, thanh toán một phần, `OVERDUE`).
9. Chỉ số Điện / Nước (`/api/utility-readings`, `/api/utility-readings/batch`, `/api/utility-readings/my`).
10. Phản ánh & Khiếu nại (`/api/complaints`, `/api/complaint-categories`, `/api/complaint-assignments`, `/api/complaint-comments`, `/api/complaint-ratings`).
11. Công việc Kỹ thuật viên (`/api/complaint-assignments/my-tasks`, `accept`, `return`, `PATCH /complaints/{id}/status`).
12. Bảo trì & Tài sản (`/api/maintenance/assets`, `/api/maintenance/schedules`, `/api/maintenance/logs`, QR deep-link).
13. Thông báo & Tin tức (`/api/announcements`, `/api/notifications`, unread count, `read`, `read-all`).
14. Tài liệu tòa nhà (`/api/documents`, upload/download có kiểm soát `published`).
15. Báo cáo & Xuất dữ liệu (`/api/reports/financial`, CSV, XLSX).
16. Trợ lý AI (`/api/ai/complaints/status`, `chat`, `confirm`, `client_request_id` idempotency).
17. Nhật ký hoạt động (`/api/activity-logs`).
18. Cấu hình hệ thống & Tích hợp Google Sheets (`/api/settings`, `/api/settings/public`, `/api/integrations/google-sheets/*`).
19. Xác thực & Hồ sơ (`/api/auth/login`, `register`, `forgot-password`, `reset-password`, `refresh`, `logout`, `change-password`, `me`).

### Phân quyền & Bảo mật đã đối chiếu
- Đối chiếu toàn bộ 17 Controller (`@PreAuthorize`, `SecurityConfig`, `GlobalExceptionHandler`) khớp với route guard và UI capability flags trong `frontend/src/app.jsx` và từng trang.
- Xác nhận `ADMIN`/`MANAGER`/`ACCOUNTANT`/`TECHNICIAN`/`RESIDENT` bị chặn đúng khi gọi URL hoặc API trái quyền (backend trả 401/403 JSON chuẩn từ `ApiResponse`, frontend `ProtectedRoute` redirect sạch về route hợp lệ).
- Xác nhận cơ chế `HttpOnly` refresh cookie `bc_refresh_token` hoạt động đúng, không lộ `refreshToken` trong JSON body (đã kiểm tra bởi `ProductionSecurityConfigTest`).

---

## 5. Kết quả kiểm thử thực tế (sau bản sửa cuối cùng)

1. **Backend (`./mvnw clean test`):**
   - **55 / 55 tests PASS** (0 Failures, 0 Errors, 0 Skipped; thời gian `48.890 s`).
   - Bao gồm các bộ test: `BuildingCareIntegrationTest`, `ProductionSecurityConfigTest`, `SeedDataVerificationTest`, `PostgresQueryCompatibilityTest`, `Stage3And4CoreFixesIntegrationTest`, `Stage5And6OperationsIntegrationTest`, `Stage7And8ReportsAndAdminIntegrationTest`, `Stage9And10AiPwaSecurityIntegrationTest`, `AnnouncementAuthorizationIntegrationTest`, `ContractsInvoicesSheetsIntegrationTest`, `AiComplaintControllerTest`, `AiComplaintIntegrationTest`, và unit tests `service/ai/*`.

2. **Frontend Unit Tests & Production Build (`npm test && npm run build`):**
   - `npm test`: **6 / 6 tests PASS** (0 failures).
   - `npm run build`: **PASS** (`vite build` biên dịch thành công `dist/assets/index-b1a1l6DQ.js` trong `3.60 s`).
   - Lint: Project chưa cấu hình script ESLint trong `frontend/package.json`.

3. **Playwright E2E trên Chromium (`npm run test:e2e`):**
   - **14 / 14 tests PASS** (`2.1m`), chạy trên backend cô lập (H2 `MODE=MySQL`, cổng `18080`), frontend Vite (`15173`), Gemini HTTP stub (`19090`), Google Sheets HTTP stub (`19091`).
   - Bao gồm:
     - `ai-complaint.spec.mjs`: 4/4 PASS (AI chat -> draft -> ảnh -> confirm -> notification/DB; fallback/retry/XSS/logout; RBAC/IDOR; responsive 375px–1920px).
     - `contracts-invoices-sheets.spec.mjs`: 1/1 PASS (hợp đồng -> xác minh -> hóa đơn -> print/PDF/PNG -> Google Sheets sync/conflict/RBAC).
     - `operations.spec.mjs`: 1/1 PASS (asset QR -> technician deep-link, building document -> resident, utility/reports, PWA manifest).
     - `full-role-audit.spec.mjs`: 5/5 PASS (đăng nhập lần lượt 5 role `admin`, `manager`, `accountant`, `tech1`, `resident1`, mở toàn bộ route được phép ở 1280×800 với 0 `pageerror`, 0 `console.error`, 0 HTTP `>= 400`).
     - `full-module-crud-audit.spec.mjs`: 3/3 PASS (tương tác CRUD/filter/download PDF & XLSX/tạo `RESIDENT` không SĐT/tạo phương tiện/tạo phản ánh -> manager duyệt & phân công -> tech nhận việc; mobile `375×812` không tràn ngang + kiểm tra route guard).

---

## 6. Hạng mục tồn tại nhẹ (P3) & Phần chưa thể xác minh do thiếu môi trường/credentials

### Điểm lưu ý kỹ thuật P3 (không gây lỗi chức năng hiện tại)
1. **N+1 lazy queries bên trong `@Transactional(readOnly = true)`:** Một số DTO mapper (`UtilityMeterService.toDto` đọc `apartment.building`, `UserService.toUserDto` đọc `userRoles`, `DashboardService.getFinancialReport` đọc `invoiceItems.feeType`) phát sinh thêm truy vấn con trong cùng transaction. Không gây `LazyInitializationException`, có thể tối ưu bằng `@EntityGraph` / `JOIN FETCH` ở phase tối ưu hiệu năng.
2. **Dropdown danh sách căn hộ/cư dân `size: 200`:** Một số trang admin (`ApartmentsPage`, `ResidentsPage`, `InvoicesPage`, `VehiclesPage`, `ContractsPage`, `AnnouncementsPage`) tải tối đa 200 bản ghi vào select dropdown. Nếu dữ liệu thực tế vượt 200 căn hộ/cư dân, cần nâng cấp thành combobox tìm kiếm server-side.
3. **Database MySQL/MariaDB Local có dữ liệu sẵn:** Nếu database MariaDB local đã có bảng `residents` tạo trước bản vá `V5`, cần chạy [V5__nullable_resident_phone.sql](file:///home/bear/Projects/HomeHub/backend/src/main/resources/db/migration/mysql/V5__nullable_resident_phone.sql) để đồng bộ cột `phone` thành `NULL` (trên PostgreSQL Production, `PostgresSchemaHardener` tự động áp dụng khi backend khởi động).

### Hạng mục chưa thể xác minh trực tiếp (thiếu credentials / hạ tầng ngoài)
- **Render Backend + Vercel Frontend + PostgreSQL Production thực tế:** Chưa thực hiện request thực từ Vercel đến Render/PostgreSQL Production để tuân thủ nguyên tắc không deploy hay tác động dữ liệu Production.
- **Google Gemini API thật (`AI_API_KEY`)**, **Google Sheets API thật (`GOOGLE_SERVICE_ACCOUNT_JSON`)**, **Cloudinary (`CLOUDINARY_*`)** và **SMTP (`MAIL_*`):** Đều đã được kiểm thử qua unit test / HTTP stub cô lập (`19090`, `19091`); chưa gọi tới dịch vụ bên ngoài do không có credentials thật trong môi trường audit.
