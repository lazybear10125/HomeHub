# HOMEHUB SYSTEM AUDIT — KIỂM TRA KỸ THUẬT & NGHIỆP VỤ TOÀN DIỆN

- **Dự án:** HomeHub (BuildingCare Platform)
- **Mô hình:** Hệ thống quản lý vận hành một tòa chung cư (hiện hỗ trợ mô hình đa tòa mở rộng qua bảng `buildings`, dữ liệu mẫu Tòa A: 12 tầng × 5 căn/tầng = 60 căn hộ)
- **Vai trò:** `ADMIN`, `MANAGER`, `ACCOUNTANT`, `TECHNICIAN`, `RESIDENT`
- **Ngăn xếp công nghệ:** React 18 + Vite + JavaScript + Tailwind CSS (Vercel) | Java 21 + Spring Boot 3.5.15 + Spring Security + JWT + Spring Data JPA (Render Docker) | PostgreSQL Production / MySQL-MariaDB Local | Gemini AI Complaint Assistant
- **Ngày kiểm tra:** 2026-12-09
- **Phạm vi & phương pháp:** Đọc trực tiếp toàn bộ mã nguồn Backend (`controller`, `service`, `repository`, `entity`, `dto`, `security`, `config`, `exception`), Frontend (`pages`, `components`, `contexts`, `routes`, `services`, `schemas`, `utils`) và Database/Infra (`database/*.sql`, `migrations/*.sql`, `application*.yml`, `render.yaml`, `docker-compose.yml`, `vercel.json`). Không suy đoán từ tên thư mục hay giao diện.

---

## 1. Tổng quan kiến trúc & hiện trạng kỹ thuật

| Lớp / Thành phần | Hiện trạng thực tế | Ghi chú quan trọng |
|---|---|---|
| **Backend** | 12 Controllers, 15 Services (gồm 4 service AI), 32 JPA Repositories, 28 Entities + 25 Enums | Sử dụng Spring Security `@EnableMethodSecurity`, JWT stateless + `HttpOnly` Refresh Token cookie, GlobalExceptionHandler chuẩn hóa `ApiResponse<T>` |
| **Frontend** | 26 pages, `PortalLayout`, `ProtectedRoute`, `PublicOnlyRoute`, Axios interceptor refresh queue, Zod + React Hook Form, SweetAlert2 | Lưu Access Token trong RAM (`inMemoryAccessToken`), chỉ lưu `bc_has_session` ở `localStorage` và draft AI theo `userId` ở `sessionStorage` |
| **Database** | Schema gốc MySQL 8.0 ([apartment_management.sql](file:///home/bear/Projects/HomeHub/database/apartment_management.sql)) + 4 file migration | Production Render dùng PostgreSQL với `JPA_DDL_AUTO=update`; mới có migration PostgreSQL cho module AI, chưa có migration PostgreSQL đầy đủ cho toàn bộ schema & index |
| **Triển khai** | Vercel (Frontend) + Render Blueprint ([render.yaml](file:///home/bear/Projects/HomeHub/render.yaml)) | **Cảnh báo Production:** `render.yaml` và `application-render.yml` đang bật demo accounts mật khẩu `"1"`, dùng gói `free` disk ephemeral nhưng chưa cấu hình Cloudinary trong `render.yaml` |

---

## 2. Kết quả kiểm tra chi tiết 14 Module

### Module 1: Authentication & Authorization
- **Frontend:** [login-page.jsx](file:///home/bear/Projects/HomeHub/frontend/src/pages/auth/login-page.jsx), [register-page.jsx](file:///home/bear/Projects/HomeHub/frontend/src/pages/auth/register-page.jsx), [forgot-password-page.jsx](file:///home/bear/Projects/HomeHub/frontend/src/pages/auth/forgot-password-page.jsx), [reset-password-page.jsx](file:///home/bear/Projects/HomeHub/frontend/src/pages/auth/reset-password-page.jsx), [auth-context.jsx](file:///home/bear/Projects/HomeHub/frontend/src/contexts/auth-context.jsx), [api.js](file:///home/bear/Projects/HomeHub/frontend/src/services/api.js), [protected-route.jsx](file:///home/bear/Projects/HomeHub/frontend/src/routes/protected-route.jsx), [public-only-route.jsx](file:///home/bear/Projects/HomeHub/frontend/src/routes/public-only-route.jsx).
- **Backend & DB:** [AuthController.java](file:///home/bear/Projects/HomeHub/backend/src/main/java/com/buildingcare/controller/AuthController.java), [AuthService.java](file:///home/bear/Projects/HomeHub/backend/src/main/java/com/buildingcare/service/AuthService.java), [EmailService.java](file:///home/bear/Projects/HomeHub/backend/src/main/java/com/buildingcare/service/EmailService.java), [PasswordResetRateLimiter.java](file:///home/bear/Projects/HomeHub/backend/src/main/java/com/buildingcare/security/PasswordResetRateLimiter.java), [JwtService.java](file:///home/bear/Projects/HomeHub/backend/src/main/java/com/buildingcare/security/JwtService.java), [JwtAuthenticationFilter.java](file:///home/bear/Projects/HomeHub/backend/src/main/java/com/buildingcare/security/JwtAuthenticationFilter.java), [SecurityConfig.java](file:///home/bear/Projects/HomeHub/backend/src/main/java/com/buildingcare/config/SecurityConfig.java). Bảng `users`, `roles`, `user_roles`, `refresh_tokens`, `password_reset_tokens`.
- **Phân quyền & Luồng hoạt động:** 8 endpoint `/api/auth/{login,register,forgot-password,reset-password,refresh,logout,change-password,me}`. Đăng nhập hỗ trợ username hoặc email; tự đăng ký luôn ép vai trò `RESIDENT` và tạo/liên kết `Resident` + `ResidentInvitation` trùng email/SĐT; Refresh Token xoay vòng (rotation) và lưu hash SHA-256 trong DB.
- **Lỗi & Thiếu sót phát hiện:**
  1. **Lệch chính sách mật khẩu:** `RegisterRequest` và `ResetPasswordRequest` yêu cầu `>= 8` ký tự gồm chữ hoa, thường, số; nhưng [ChangePasswordRequest.java](file:///home/bear/Projects/HomeHub/backend/src/main/java/com/buildingcare/dto/auth/ChangePasswordRequest.java) và `changePasswordSchema` ([forms.js](file:///home/bear/Projects/HomeHub/frontend/src/schemas/forms.js#L68-L77)) chỉ yêu cầu `min(6)` và Backend không kiểm tra `confirmPassword`.
  2. **Lộ `refreshToken` trong JSON body:** `AuthService.buildAuthResponse` vẫn trả chuỗi raw `refreshToken` trong payload JSON dù đã set cookie `HttpOnly` `bc_refresh_token` (`AuthController`), làm giảm ý nghĩa chống XSS của `HttpOnly` cookie.
  3. **Rò rỉ side-channel khi quên mật khẩu:** Nếu SMTP đã cấu hình nhưng gửi lỗi, `EmailService` ném `503` chỉ khi email thuộc tài khoản `ACTIVE`, còn email không tồn tại/bị khóa lại trả `200 OK`.
  4. **`X-Forwarded-For` dễ giả mạo & rò bộ nhớ Rate Limiter:** `AuthController` lấy IP đầu tiên của `X-Forwarded-For` cho phép bypass rate-limit theo IP; `PasswordResetRateLimiter` lưu `ConcurrentHashMap` không dọn key cũ.
  5. **Lỗi UX ở `ResetPasswordPage`:** Bất kỳ lỗi `400` nào (kể cả mật khẩu yếu) đều set `tokenError`, ẩn luôn form nhập mật khẩu mới và hiện màn hình link hết hạn.
  6. **Interceptor Axios thiếu `_retry` cho queue & chặn refresh ở `/auth/change-password`:** Request nằm trong `failedQueue` của [api.js](file:///home/bear/Projects/HomeHub/frontend/src/services/api.js#L75-L88) không được gán `originalRequest._retry = true`; `/auth/change-password` nằm trong danh sách `isAuthEndpoint` nên nếu access token hết hạn khi đổi mật khẩu sẽ bị lỗi 401 thay vì tự refresh.
  7. **`JwtService.isTokenValid` bỏ qua `isEnabled()`:** Chỉ kiểm tra `isAccountNonLocked()`, chưa kiểm tra `isEnabled()`.
  8. **Tài khoản đa vai trò bị cắt 1 nhánh UI:** `getHomePathForUser` ([auth-context.jsx](file:///home/bear/Projects/HomeHub/frontend/src/contexts/auth-context.jsx#L149-L156)) và `PortalLayout.getMenuItems` ([portal-layout.jsx](file:///home/bear/Projects/HomeHub/frontend/src/layouts/portal-layout.jsx#L30-L83)) dùng `if/else` đơn nhánh nên user có nhiều vai trò chỉ thấy menu của vai trò ưu tiên cao nhất.
  9. **Thiếu Handler ở `GlobalExceptionHandler`:** Thiếu handler cho `MethodArgumentTypeMismatchException`, `MissingServletRequestParameterException`, `HttpRequestMethodNotSupportedException`, `IllegalArgumentException` (như `page=-1`) — đều rơi vào lỗi `500`.

### Module 2: Dashboard
- **Frontend:** [admin-dashboard-page.jsx](file:///home/bear/Projects/HomeHub/frontend/src/pages/admin/admin-dashboard-page.jsx), [accountant-dashboard-page.jsx](file:///home/bear/Projects/HomeHub/frontend/src/pages/accountant/accountant-dashboard-page.jsx), [technician-dashboard-page.jsx](file:///home/bear/Projects/HomeHub/frontend/src/pages/technician/technician-dashboard-page.jsx), [resident-dashboard-page.jsx](file:///home/bear/Projects/HomeHub/frontend/src/pages/resident/resident-dashboard-page.jsx).
- **Backend:** [DashboardReportController.java](file:///home/bear/Projects/HomeHub/backend/src/main/java/com/buildingcare/controller/DashboardReportController.java), [DashboardService.java](file:///home/bear/Projects/HomeHub/backend/src/main/java/com/buildingcare/service/DashboardService.java).
- **Lỗi & Thiếu sót phát hiện:**
  1. **Sai lệch số liệu `TechnicianPerformanceDto`:** `buildTechnicianPerformance()` ([DashboardService.java](file:///home/bear/Projects/HomeHub/backend/src/main/java/com/buildingcare/service/DashboardService.java#L171-L183)) đếm `assignedCount` cho mọi phân công có `is_current = true` kể cả đã `RESOLVED`/`CLOSED`, nhưng UI Admin & Technicians lại hiển thị là `"Tổng việc đang giao"` / `"Việc hiện tại"`.
  2. **Biểu đồ doanh thu không giới hạn thời gian:** `InvoiceRepository.getMonthlyRevenueStats()` lấy toàn bộ lịch sử không lọc năm/giới hạn số tháng.
  3. **Nhiều truy vấn tuần tự:** `getAdminDashboard()` chạy 7 query `countByStatus` riêng lẻ thay vì 1 query `GROUP BY status`; `getResidentDashboard()` gọi `findAllById(aptIds)` không lọc `deletedAt IS NULL`.
  4. **Thiếu cảnh báo vận hành trên Dashboard Manager/Admin:** Chưa có thẻ KPI riêng cho hồ sơ cư trú chờ duyệt (`residency_requests`), phản ánh quá hạn SLA, và hóa đơn quá hạn.

### Module 3: Quản lý tài khoản và nhân viên
- **Frontend:** [users-page.jsx](file:///home/bear/Projects/HomeHub/frontend/src/pages/admin/users-page.jsx), [technicians-page.jsx](file:///home/bear/Projects/HomeHub/frontend/src/pages/admin/technicians-page.jsx), [profile-page.jsx](file:///home/bear/Projects/HomeHub/frontend/src/pages/shared/profile-page.jsx).
- **Backend:** [UserController.java](file:///home/bear/Projects/HomeHub/backend/src/main/java/com/buildingcare/controller/UserController.java), [UserService.java](file:///home/bear/Projects/HomeHub/backend/src/main/java/com/buildingcare/service/UserService.java), [UserRepository.java](file:///home/bear/Projects/HomeHub/backend/src/main/java/com/buildingcare/repository/UserRepository.java).
- **Lỗi & Thiếu sót phát hiện:**
  1. **Đứt luồng khi Admin tạo user `RESIDENT` (Cross-module bug):** `UserService.createUser` và `assignRoles` không tự tạo/liên kết bản ghi `Resident`, khiến tài khoản `RESIDENT` do Admin tạo bị lỗi `403` ở mọi chức năng cư dân (`getResidentByUserIdOrThrow`).
  2. **UI thiếu tính năng dù Backend đã có:** `PUT /api/users/{id}` và `GET /api/roles` chưa được gọi ở `users-page.jsx` (Admin không có nút Sửa thông tin tài khoản, danh sách role hardcode trên FE).
  3. **Thiếu vòng đời quản trị user:** Chưa có soft-delete user (dù bảng `users` có `deleted_at`), chưa có Admin đặt lại mật khẩu cho nhân viên, và `ProfilePage` chỉ đọc không cho tự cập nhật họ tên/SĐT/avatar.
  4. **Validation & Query:** `UserService` không chuẩn hóa lowercase `email`, không validate định dạng/trùng SĐT như `AuthService.register`; `searchUsers` bị N+1 query khi tải `userRoles`; `UpdateStatusRequest` thiếu `@NotNull` và `@Valid`; Admin có thể tự gỡ quyền `ADMIN` của chính mình; `TechniciansPage` hiển thị raw enum `ACTIVE` và không có tìm kiếm/phân trang.

### Module 4: Quản lý tòa nhà, tầng và căn hộ
- **Frontend:** [floors-page.jsx](file:///home/bear/Projects/HomeHub/frontend/src/pages/admin/floors-page.jsx), [apartments-page.jsx](file:///home/bear/Projects/HomeHub/frontend/src/pages/admin/apartments-page.jsx).
- **Backend:** [BuildingController.java](file:///home/bear/Projects/HomeHub/backend/src/main/java/com/buildingcare/controller/BuildingController.java), [BuildingService.java](file:///home/bear/Projects/HomeHub/backend/src/main/java/com/buildingcare/service/BuildingService.java), [Building.java](file:///home/bear/Projects/HomeHub/backend/src/main/java/com/buildingcare/entity/Building.java), [Floor.java](file:///home/bear/Projects/HomeHub/backend/src/main/java/com/buildingcare/entity/Floor.java), [Apartment.java](file:///home/bear/Projects/HomeHub/backend/src/main/java/com/buildingcare/entity/Apartment.java).
- **Điểm tốt:** Sinh mã tự động (`A1205`), khóa đổi vị trí/mã căn hộ khi đã phát sinh dữ liệu liên kết, đối chiếu chéo `code + floorNumber` và tra cứu quên mã.
- **Lỗi & Thiếu sót phát hiện:**
  1. **Căn hộ đã soft-delete khóa vĩnh viễn mã & vị trí:** `createApartment` kiểm tra trùng không lọc `deletedAt IS NULL` và constraint DB `uk_apartments_code` / `uk_apartments_building_floor_num` áp dụng lên cả dòng đã `deleted_at != NULL`.
  2. **Thiếu `@PreAuthorize` trên các endpoint đọc danh mục:** `GET /api/buildings`, `/api/apartments/directory`, `/api/apartments/lookup`, `/api/apartments/lookup-by-location` chưa gắn `@PreAuthorize`, cho phép `TECHNICIAN` đọc toàn bộ danh mục tòa/căn hộ.
  3. **Thiếu Sửa/Xóa Building & Xóa Floor trên UI/API:** `PUT /api/buildings/{id}` có trên Backend nhưng UI `floors-page.jsx` chưa dùng; chưa có xóa/ngừng hoạt động tòa nhà hoặc tầng.
  4. **N+1 queries nặng ở `toBuildingDto`, `toFloorDto`, `toApartmentDto`:** Mỗi dòng căn hộ trong bảng phân trang chạy thêm truy vấn lịch sử cư trú, chủ sở hữu và 6 truy vấn `hasApartmentUsageHistory`.
  5. **Lỗi nhỏ:** `Floor.building` cho phép `NULL` ở schema/entity; `floors-page.jsx` tính mặc định `floorNumber: floors.length + 1` sai khi không lọc theo tòa nhà.

### Module 5: Quản lý cư dân và liên kết căn hộ
- **Frontend:** [residents-page.jsx](file:///home/bear/Projects/HomeHub/frontend/src/pages/admin/residents-page.jsx), [residency-requests-page.jsx](file:///home/bear/Projects/HomeHub/frontend/src/pages/admin/residency-requests-page.jsx), [resident-apartment-page.jsx](file:///home/bear/Projects/HomeHub/frontend/src/pages/resident/resident-apartment-page.jsx).
- **Backend:** [ResidencyController.java](file:///home/bear/Projects/HomeHub/backend/src/main/java/com/buildingcare/controller/ResidencyController.java), [ResidencyVerificationService.java](file:///home/bear/Projects/HomeHub/backend/src/main/java/com/buildingcare/service/ResidencyVerificationService.java), [BuildingService.java](file:///home/bear/Projects/HomeHub/backend/src/main/java/com/buildingcare/service/BuildingService.java). Bảng `residents`, `apartment_owners`, `apartment_residents`, `residency_requests`, `residency_documents`, `resident_invitations`, `residency_relationship_logs`.
- **Điểm tốt:** Tách rõ sở hữu (`apartment_owners` kèm %) và cư trú (`apartment_residents`), chống gửi trùng bằng `active_dedupe_key`, quy trình `PENDING`/`NEED_MORE_INFO`/`APPROVED`/`REJECTED`/`CANCELLED`, tiếp nhận `OFFLINE`, lời mời gia đình, lịch sử bất biến, `@Scheduled` hết hạn thuê.
- **Lỗi & Thiếu sót phát hiện:**
  1. **NPE `500` khi cập nhật cư dân tự đăng ký ([BuildingService.java](file:///home/bear/Projects/HomeHub/backend/src/main/java/com/buildingcare/service/BuildingService.java#L343)):** Cư dân tự đăng ký có `idCardNumber == null`; khi Admin/Manager gọi `PUT /api/residents/{id}`, dòng `!resident.getIdCardNumber().equalsIgnoreCase(idCard)` gây `NullPointerException`.
  2. **Lệch mô hình khi Admin gán trực tiếp ở `ResidentsPage` (`BuildingService.assignResidentToApartment`):** Chọn `OWNER` chỉ tạo `ApartmentResident`, **không** tạo `ApartmentOwner` và không ghi `residency_relationship_logs`; `moveApartment` cũng không kiểm tra cư dân đã có mặt tại căn mới chưa.
  3. **Tiếp nhận `OFFLINE` tạo user bị khóa vĩnh viễn nếu thiếu email:** `createOfflineRequest` tạo mật khẩu ngẫu nhiên `UUID` nhưng không gửi email thiết lập mật khẩu hay trả thông tin kích hoạt; nếu không có email thì cư dân cũng không dùng được `/forgot-password`.
  4. **Thiếu `ownershipCertificateNo` trên giao diện cư dân** ([resident-apartment-page.jsx](file:///home/bear/Projects/HomeHub/frontend/src/pages/resident/resident-apartment-page.jsx)) dù Backend & Admin UI đều có.
  5. **Chưa có UI cho `endOwnership` và `renewTenancy`** dù Backend + `endpoints.js` đã triển khai.
  6. **Lỗi đối chiếu SĐT không chuẩn hóa trong `getMyInvitations` & `toInvitationDto`:** SĐT không bỏ dấu chấm/gạch ngang trước khi so sánh với `inviteePhone` đã chuẩn hóa; `findMatchingResident` khi chỉ nhập SĐT bỏ sót cư dân đã có tài khoản (`userIsNull`).
  7. **Thiếu kiểm tra xung đột sớm & trạng thái tài liệu:** `submitRequest` cho `OWNERSHIP` + `alsoResiding=true` không kiểm tra xung đột `ApartmentResident` (chỉ báo 409 lúc Manager duyệt); `resubmitRequest` cũng bỏ qua kiểm tra xung đột và không reset trạng thái tài liệu từng bị `REJECTED`; `endOwnership` không tự kết thúc `ApartmentResident` tương ứng nếu cần; cho phép nộp & duyệt hồ sơ sở hữu/thuê với 0 tài liệu.
  8. **Tài liệu xác minh lưu đĩa cục bộ (`private-uploads`) không có Cloudinary/S3:** Bị mất sạch khi container Render Free khởi động lại; chưa kiểm tra magic bytes file tải lên; download dùng `ContentDisposition.inline()`.

### Module 6: Quản lý phương tiện
- **Frontend:** [vehicles-page.jsx](file:///home/bear/Projects/HomeHub/frontend/src/pages/admin/vehicles-page.jsx) (dùng cho cả `/admin/vehicles` và `/resident/vehicles`).
- **Backend:** [VehicleController.java](file:///home/bear/Projects/HomeHub/backend/src/main/java/com/buildingcare/controller/VehicleController.java), [VehicleService.java](file:///home/bear/Projects/HomeHub/backend/src/main/java/com/buildingcare/service/VehicleService.java), [Vehicle.java](file:///home/bear/Projects/HomeHub/backend/src/main/java/com/buildingcare/entity/Vehicle.java).
- **Lỗi & Thiếu sót phát hiện:**
  1. **Xe không tự ngừng hoạt động khi hết cư trú/chuyển căn:** `endResidency`, `moveApartment` và `expireOverdueTenancies` không vô hiệu hóa xe `ACTIVE` của cư dân rời đi → hóa đơn hàng loạt vẫn tiếp tục tính phí gửi xe.
  2. **Chuẩn hóa biển số không bỏ `-` / `.` & thiếu ràng buộc DB:** `29H1-12345` và `29H112345` được xem là 2 biển số khác nhau; kiểm tra trùng chỉ nằm ở Java nên có nguy cơ race condition.
  3. **Bất cập khi Admin đăng ký & sửa xe:** Admin chọn `residentId` không bị kiểm tra cư dân có thuộc căn hộ đó không; căn hộ chỉ có chủ sở hữu không cư trú (`alsoResiding=false`) bị lỗi `"Căn hộ chưa có cư dân để gắn phương tiện"`; `updateVehicle` không ghi `ActivityLog`, không cho kích hoạt lại và vẫn cho sửa xe `INACTIVE`.
  4. **Quyền sửa/hủy xe trong cùng căn hộ:** Cư dân bất kỳ hoặc chủ hộ của căn hộ có thể sửa/hủy xe của thành viên khác trong căn hộ; UI cư dân chưa ẩn nút đăng ký khi chưa có căn hộ xác minh, chưa có tìm kiếm/lọc/phân trang, và không có link từ Dashboard cư dân; `ACCOUNTANT` có quyền đọc API nhưng không có route/menu.

### Module 7 & 8: Quản lý phí dịch vụ, Hóa đơn và Thanh toán
- **Frontend:** [fees-page.jsx](file:///home/bear/Projects/HomeHub/frontend/src/pages/accountant/fees-page.jsx), [invoices-page.jsx](file:///home/bear/Projects/HomeHub/frontend/src/pages/accountant/invoices-page.jsx), [payments-page.jsx](file:///home/bear/Projects/HomeHub/frontend/src/pages/accountant/payments-page.jsx).
- **Backend:** [FinanceController.java](file:///home/bear/Projects/HomeHub/backend/src/main/java/com/buildingcare/controller/FinanceController.java), [FinanceService.java](file:///home/bear/Projects/HomeHub/backend/src/main/java/com/buildingcare/service/FinanceService.java), các bảng `fee_types`, `invoices`, `invoice_items`, `payments`, `payment_accounts`.
- **Điểm tốt:** Lưu snapshot đơn giá trong `invoice_items`, unique `(apartment_id, billing_year, billing_month)` chống trùng hóa đơn theo kỳ, unique `transaction_reference`, kiểm tra IDOR cho cư dân khi xem/thanh toán, hỗ trợ thanh toán một phần theo `ALLOW_PARTIAL_PAYMENT`, tính tự động `FIXED`, `PER_SQM`, `PER_VEHICLE` (`MOTORBIKE`, `CAR`).
- **Lỗi & Thiếu sót phát hiện:**
  1. **`FeesPage` lộ nút Thêm/Sửa cho `MANAGER` → lỗi `403`:** Router cho phép `MANAGER` vào `/admin/fees` nhưng `POST/PUT /api/fees` chỉ cho `ADMIN, ACCOUNTANT`; giao diện không ẩn nút nên `MANAGER` bấm lưu bị `403`.
  2. **Không có module chỉ số Điện / Nước (`CalculationMethod.USAGE`):** Chưa có bảng `utility_meters` / `meter_readings`. Tạo hóa đơn hàng loạt bỏ qua hoàn toàn phí `USAGE`, chỉ nhập tay được ở hóa đơn đơn lẻ.
  3. **Không có khóa concurrency khi xác nhận thanh toán & không chặn tổng các `PENDING` payment:** `confirmPayment` thiếu `@Lock(PESSIMISTIC_WRITE)` hoặc `@Version`; `createPayment` không cộng dồn các giao dịch `PENDING` hiện có của hóa đơn nên có thể gửi nhiều yêu cầu thanh toán chờ trùng số tiền.
  4. **Lỗi `amount >= 1000` khiến nợ lẻ `< 1.000đ` không thể tất toán:** `FinanceDtos.CreatePaymentRequest` ép `@DecimalMin("1000.0")`.
  5. **Lỗi nghiệp vụ Quá hạn (`OVERDUE`):** Chưa có `@Scheduled` tự động chuyển quá hạn (chỉ có nút bấm tay); `markOverdueInvoices()` load `findAll()` toàn bảng về Java; khi xác nhận thanh toán một phần cho hóa đơn đang `OVERDUE`, trạng thái bị reset về `PARTIALLY_PAID` dù đã quá hạn.
  6. **Lỗi giao diện `InvoicesPage`:** Kế toán tạo thanh toán bị hardcode `autoConfirm: !residentMode` (ngay cả khi chọn `BANK_TRANSFER`); không có input chọn `dueDate`, `feeTypeIds` khi tạo hàng loạt, hoặc `customUnitPrice`; nếu các dòng phí nhập tay có `quantity <= 0`, FE tự âm thầm fallback tạo tất cả các phí tự động; giao diện cư dân thiếu tìm kiếm/lọc/phân trang và không xem được danh sách giao dịch thanh toán của riêng mình (`GET /api/payments/my`).
  7. **Thiếu tính năng tài chính thiết yếu:** Tạo hàng loạt chỉ chạy cho căn `OCCUPIED` (bỏ qua căn `EMPTY` có chủ sở hữu vẫn phải đóng phí quản lý); `VehicleType.OTHER` (xe đạp điện) không được tính phí tự động; không có Sửa/Hủy hóa đơn nháp/lỗi; không có Xóa phí hoặc quản lý nhiều tài khoản nhận tiền trên UI (`PaymentsPage` chỉ sửa `accounts[0]`); không có phiếu thu / xuất hóa đơn PDF; không thông báo cho Kế toán khi cư dân gửi chứng từ chuyển khoản mới.
  8. **N+1 queries:** `getMyInvoices()` và `searchInvoices()`/`searchPayments()` gây N+1 khi tải `items`, `payments`, `paymentAccount`, `createdBy`, `recordedBy`.

### Module 9 & 10: Quản lý phản ánh & Công việc kỹ thuật
- **Frontend:** [complaints-list-page.jsx](file:///home/bear/Projects/HomeHub/frontend/src/pages/admin/complaints-list-page.jsx), [create-complaint-page.jsx](file:///home/bear/Projects/HomeHub/frontend/src/pages/resident/create-complaint-page.jsx), [complaint-detail-page.jsx](file:///home/bear/Projects/HomeHub/frontend/src/pages/shared/complaint-detail-page.jsx), [technician-tasks-page.jsx](file:///home/bear/Projects/HomeHub/frontend/src/pages/technician/technician-tasks-page.jsx).
- **Backend:** [ComplaintController.java](file:///home/bear/Projects/HomeHub/backend/src/main/java/com/buildingcare/controller/ComplaintController.java), [ComplaintService.java](file:///home/bear/Projects/HomeHub/backend/src/main/java/com/buildingcare/service/ComplaintService.java), 7 bảng `complaints`, `complaint_categories`, `complaint_assignments`, `complaint_attachments`, `complaint_comments`, `complaint_status_history`, `complaint_ratings`.
- **Điểm tốt:** State machine chuyển trạng thái rõ ràng (`PENDING → CONFIRMED → ASSIGNED → IN_PROGRESS / WAITING_RESIDENT → RESOLVED → CLOSED/reopen` hoặc `REJECTED`), ghi lịch sử bất biến, hỗ trợ ảnh theo giai đoạn (`REPORT`, `BEFORE_FIX`, `AFTER_FIX`), bình luận và đánh giá 1–5 sao.
- **Lỗi & Thiếu sót phát hiện:**
  1. **Rủi ro lỗi `500` khi phân công kỹ thuật đồng thời:** Bảng `complaint_assignments` không có partial unique constraint cho `(complaint_id) WHERE is_current = true` và `assignTechnician` không khóa lock; nếu 2 quản lý phân công cùng lúc sẽ sinh 2 dòng `is_current=true` làm `findByComplaintIdAndCurrentTrue` ném `IncorrectResultSizeDataAccessException`.
  2. **Rủi ro tràn độ dài cột `notifications.content` (`500` ký tự):** `ComplaintService.rejectComplaint` và `reopenComplaint` nối tiền tố vào `reason`/`note` (vốn tối đa 500 ký tự) rồi lưu vào `notifications.content` (`VARCHAR(500)`), có thể gây lỗi DB khi lý do dài tối đa.
  3. **Thiếu SLA tự động & cảnh báo quá hạn:** `dueDate` chỉ nhập tay, chưa tính mặc định theo `ComplaintPriority`, chưa có `@Scheduled` quét quá hạn để cảnh báo Manager/Technician, và không hiện badge/lọc quá hạn trên danh sách.
  4. **Chưa có lịch bảo trì định kỳ / quản lý thiết bị tòa nhà:** Không có entity/tính năng quản lý thiết bị (thang máy, PCCC, máy bơm...) và lịch bảo trì định kỳ.
  5. **Lỗ hổng nhỏ trong xử lý nghiệp vụ:** `AssignmentStatus.RETURNED` có trong enum nhưng chưa dùng (KTV không thể trả lại việc giao nhầm); vẫn cho bình luận và thêm ảnh trên phản ánh đã `CLOSED`/`REJECTED`; bình luận mới không gửi thông báo; `createComplaint` chưa giới hạn số lượng & URL ảnh như `AiComplaintSubmissionService`; giao lại việc không cập nhật `dueDate` nếu để trống; N+1 query ở `searchComplaints` khi lấy `currentAssignment`; `TechnicianTasksPage` chưa có lọc theo trạng thái/ưu tiên/từ khóa; ảnh trên `ComplaintDetailPage` chưa nhóm tách bạch `BEFORE_FIX` / `AFTER_FIX`.

### Module 11: Thông báo (Announcements & Notifications)
- **Frontend:** [announcements-page.jsx](file:///home/bear/Projects/HomeHub/frontend/src/pages/admin/announcements-page.jsx), [resident-notifications-page.jsx](file:///home/bear/Projects/HomeHub/frontend/src/pages/resident/resident-notifications-page.jsx), [portal-layout.jsx](file:///home/bear/Projects/HomeHub/frontend/src/layouts/portal-layout.jsx).
- **Backend:** [CommunicationController.java](file:///home/bear/Projects/HomeHub/backend/src/main/java/com/buildingcare/controller/CommunicationController.java), [NotificationService.java](file:///home/bear/Projects/HomeHub/backend/src/main/java/com/buildingcare/service/NotificationService.java).
- **Lỗi & Thiếu sót phát hiện:**
  1. **Lỗ hổng lộ thông báo nhắm mục tiêu (`GET /api/announcements`):** `searchAnnouncements` trả về toàn bộ thông báo cho mọi người dùng đã đăng nhập mà không lọc theo `targetType` (`APARTMENT` / `ROLE`), `targetApartmentId` hay `targetRole`. Cư dân căn A0101 có thể đọc thông báo gửi riêng cho căn A0201 hoặc cho `TECHNICIAN`.
  2. **Chỉ `RESIDENT` có chuông & trang thông báo:** Backend gửi thông báo cho `MANAGER` và `TECHNICIAN`, `PortalLayout` cũng gọi `/api/notifications/unread-count` cho mọi vai trò, nhưng `notificationsPath` chỉ mở cho `RESIDENT` (`ADMIN`, `MANAGER`, `ACCOUNTANT`, `TECHNICIAN` không xem được thông báo).
  3. **Badge chưa đọc không đồng bộ realtime/sau khi đọc:** `PortalLayout` chỉ fetch `unreadCount` 1 lần khi mount nên khi cư dân bấm "Đánh dấu đã đọc" số badge trên header không giảm ngay.
  4. **Thiếu tính năng trên `AnnouncementsPage`:** Thiếu tùy chọn `ROLE` khi tạo thông báo dù Backend hỗ trợ, thiếu sửa/xóa thông báo, danh sách căn hộ dropdown giới hạn 200, chưa lọc theo loại thông báo trên UI.

### Module 12: Lịch sử hoạt động & Audit Log + Cấu hình hệ thống
- **Frontend:** [settings-logs-page.jsx](file:///home/bear/Projects/HomeHub/frontend/src/pages/admin/settings-logs-page.jsx).
- **Backend:** [UserController.java](file:///home/bear/Projects/HomeHub/backend/src/main/java/com/buildingcare/controller/UserController.java#L90-L113), [ActivityLogService.java](file:///home/bear/Projects/HomeHub/backend/src/main/java/com/buildingcare/service/ActivityLogService.java), [SettingService.java](file:///home/bear/Projects/HomeHub/backend/src/main/java/com/buildingcare/service/SettingService.java).
- **Lỗi & Thiếu sót phát hiện:**
  1. **`ip_address` luôn `null`:** `ActivityLogService.log(...)` không thu thập IP request dù entity/DTO/DB đều có cột `ip_address`.
  2. **UI không dùng bộ lọc `keyword` / `entityType` của API `/api/activity-logs`:** Đồng thời Backend thiếu lọc theo khoảng ngày (`from`/`to`), `action`, `userId` và xuất CSV log.
  3. **3/5 cấu hình seed là cấu hình chết:** `BUILDING_NAME`, `BUILDING_ADDRESS` và `MAX_UPLOAD_SIZE_MB` chưa được đọc để áp dụng ở UI/Backend (`FileStorageService` đọc `@Value` tĩnh 5MB).
  4. **Thiếu validation giá trị khi `PUT /api/settings/{key}`:** Không kiểm tra kiểu số/boolean theo key và thiếu `@Size(max=500)`.

### Module 13: AI Complaint Assistant (Gemini)
- **Frontend:** [ai-complaint-assistant-page.jsx](file:///home/bear/Projects/HomeHub/frontend/src/pages/resident/ai-complaint-assistant-page.jsx), [chat-message-list.jsx](file:///home/bear/Projects/HomeHub/frontend/src/components/ai-complaint/chat-message-list.jsx), [complaint-draft-card.jsx](file:///home/bear/Projects/HomeHub/frontend/src/components/ai-complaint/complaint-draft-card.jsx), [ai-complaint-helpers.js](file:///home/bear/Projects/HomeHub/frontend/src/utils/ai-complaint-helpers.js).
- **Backend:** [AiComplaintController.java](file:///home/bear/Projects/HomeHub/backend/src/main/java/com/buildingcare/controller/AiComplaintController.java), [GeminiLlmClient.java](file:///home/bear/Projects/HomeHub/backend/src/main/java/com/buildingcare/service/ai/GeminiLlmClient.java), [AiComplaintAssistantService.java](file:///home/bear/Projects/HomeHub/backend/src/main/java/com/buildingcare/service/ai/AiComplaintAssistantService.java), [AiComplaintSubmissionService.java](file:///home/bear/Projects/HomeHub/backend/src/main/java/com/buildingcare/service/ai/AiComplaintSubmissionService.java), [AiChatRateLimiter.java](file:///home/bear/Projects/HomeHub/backend/src/main/java/com/buildingcare/security/AiChatRateLimiter.java).
- **Điểm tốt:** Bảo mật tốt (chỉ `RESIDENT`, API key chỉ ở Backend qua header `x-goog-api-key`, sanitize HTML/URL, kiểm tra quyền căn hộ, `clientRequestId` chống gửi trùng, cảnh báo khẩn cấp đã sửa false-positive `"nước chảy"`, lưu phiên `sessionStorage` theo `userId` và xóa khi logout, fallback form truyền thống giữ nguyên text). E2E Playwright 4/4 pass với Gemini HTTP stub.
- **Lỗi & Thiếu sót phát hiện:**
  1. **Chưa xác minh với Google Gemini API thật:** Do môi trường chưa có `AI_API_KEY` thật; hơn nữa [render.yaml](file:///home/bear/Projects/HomeHub/render.yaml#L67-L69) và `.env.example` đang cấu hình `gemini-3.8-flash` / `gemini-3.1-flash-lite` — cần kiểm tra lại model ID thực tế được Google Gemini API hỗ trợ khi bật trên Production để tránh lỗi `404`.
  2. **Tin nhắn AI lượt sau ghi đè chỉnh sửa thủ công trên Draft Card:** `mergeAiDraftResponse` ([ai-complaint-helpers.js](file:///home/bear/Projects/HomeHub/frontend/src/utils/ai-complaint-helpers.js#L73-L90)) ưu tiên `resDraft.title || prevDraft.title`, nên nếu cư dân sửa tay tiêu đề/mô tả rồi chat thêm 1 câu với AI thì dữ liệu sửa tay bị ghi đè.
  3. **Rate limiter in-memory reset khi restart & `DISALLOWED_CONTENT` cắt nhầm ký tự `<` / `>`:** `AiChatRateLimiter` mất trạng thái khi container Render restart và không tự dọn key cũ; regex `<[^>]+>` có thể cắt nhầm đoạn văn có cặp dấu `< ... >` thông thường.
  4. **Thiếu validate URL ảnh nội bộ/Cloudinary trong `AiComplaintSubmissionService.validateAttachments`:** Chấp nhận mọi URL `http://` hoặc `https://` thay vì giới hạn domain upload hợp lệ.

### Module 14: Báo cáo và thống kê
- **Frontend:** [reports-page.jsx](file:///home/bear/Projects/HomeHub/frontend/src/pages/accountant/reports-page.jsx).
- **Backend:** [DashboardReportController.java](file:///home/bear/Projects/HomeHub/backend/src/main/java/com/buildingcare/controller/DashboardReportController.java), [FinanceService.java](file:///home/bear/Projects/HomeHub/backend/src/main/java/com/buildingcare/service/FinanceService.java#L454-L469).
- **Lỗi & Thiếu sót phát hiện:**
  1. **Endpoint `/api/reports/financial` trùng hệt `/api/dashboard/accountant`:** Chưa có báo cáo công nợ theo căn hộ, tỷ lệ thu theo từng loại phí, hay lọc theo kỳ/khoảng thời gian.
  2. **Xuất CSV thiếu bộ lọc trên UI & thiếu chống CSV Injection:** `reports-page.jsx` chưa truyền `year`/`month` cho `/api/reports/invoices/export`; `FinanceService.escapeCsv` chưa chống tiền tố công thức `=`, `+`, `-`, `@` và chưa sắp xếp thứ tự khi gọi `Pageable.unpaged()`.
  3. **Chưa có xuất Excel (`.xlsx`), PDF hóa đơn/phiếu thu, hay báo cáo vận hành kỹ thuật / tỷ lệ cư trú.**

---

## 3. Đánh giá kỹ thuật & bảo mật (11 hạng mục)

| Hạng mục | Đánh giá thực tế từ mã nguồn | Mức rủi ro |
|---|---|---|
| **1. Phân quyền Backend vs Frontend** | `@EnableMethodSecurity` + `@PreAuthorize` bảo vệ hầu hết API. Tuy nhiên: (a) `GET /api/buildings`, `/api/apartments/directory`, `/lookup`, `/lookup-by-location`, `/api/payment-accounts` thiếu `@PreAuthorize` nên `TECHNICIAN` truy cập được; (b) `GET /api/announcements` không lọc đối tượng nhận; (c) `FeesPage` hiện nút Thêm/Sửa cho `MANAGER` dù Backend chặn 403. | **Cao** |
| **2. Kiểm soát truy cập theo căn hộ (IDOR)** | `BuildingService.requireResidentApartmentAccess` chặn tốt IDOR ở Complaint, AI Complaint, Invoice, Payment, Apartment detail. **Điểm hở:** `VehicleService` cho phép mọi cư dân/chủ hộ cùng căn hộ sửa/xóa xe của thành viên khác; `Announcements` rò rỉ thông báo nhắm căn hộ cụ thể. | **Trung bình–Cao** |
| **3. JWT & Vòng đời phiên** | Access Token lưu RAM (chống XSS), Refresh Token lưu `HttpOnly` cookie + SHA-256 hash DB có rotation & thu hồi khi logout/đổi mật khẩu/khóa user. **Điểm yếu:** vẫn trả `refreshToken` trong JSON body; `JwtService` chưa kiểm tra `isEnabled()`; queued 401 requests trong Axios thiếu `_retry = true`. | **Trung bình** |
| **4. BCrypt & Bảo vệ thông tin nhạy cảm** | Mật khẩu hash BCrypt; AI API key chỉ nằm ở Backend; `sessionStorage` không lưu JWT/secret. **Rủi ro lớn trên Production:** [render.yaml](file:///home/bear/Projects/HomeHub/render.yaml#L54-L57) và [application-render.yml](file:///home/bear/Projects/HomeHub/backend/src/main/resources/application-render.yml#L15-L17) bật mặc định `APP_SEED_ENABLED=true`, `app.demo-accounts.enabled=true` với mật khẩu `"1"` — cực kỳ nguy hiểm nếu deploy Production công khai mà không đổi. | **Nghiêm trọng (P0)** |
| **5. SQL Injection & Validation đầu vào** | Tất cả truy vấn dùng Spring Data JPA / JPQL parameterized (không nối chuỗi SQL). Cần bổ sung `@NotNull`/`@Valid` ở `UpdateStatusRequest`, chuẩn hóa SĐT/email đồng nhất ở `UserService` & `BuildingService`, validation giá trị `SystemSetting`, kiểm tra `Confirm` password và đồng bộ policy mật khẩu ở `ChangePassword`. | **Thấp–Trung bình** |
| **6. Transaction & Ràng buộc Database** | Dùng `@Transactional` tốt ở các luồng tạo/duyệt tài chính và cư trú. **Điểm yếu concurrency:** thiếu khóa `PESSIMISTIC_WRITE` / `@Version` ở `confirmPayment`; thiếu partial unique index cho `(complaint_id) WHERE is_current = true` ở `complaint_assignments`; thiếu unique DB cho biển số xe đang `ACTIVE`; soft-delete `apartments` & `residents` & `users` bị khóa bởi unique index toàn cục. | **Cao** |
| **7. Index & Hiệu năng truy vấn** | `apartment_management.sql` có index tốt cho MySQL, **nhưng JPA Entity không khai báo `@Index`**, nên `ddl-auto=update` trên Render PostgreSQL **không tạo bất kỳ non-unique index nào**. Xuất hiện nhiều N+1 queries ở `BuildingService`, `ComplaintService`, `FinanceService`, `UserService` và `markOverdueInvoices()` đọc toàn bảng `findAll()`. | **Cao** |
| **8. Upload file & Lưu trữ trên Production** | Giới hạn 5MB + kiểm tra extension & `Content-Type` header. **Lỗ hổng nghiêm trọng:** (a) không kiểm tra magic bytes; (b) `render.yaml` dùng free ephemeral disk và **chưa cấu hình Cloudinary** → ảnh upload & tài liệu cư trú bị mất khi restart, đồng thời ảnh `/uploads/...` bị lỗi 404/HTML trên Vercel khi Frontend và Backend khác domain; (c) `residency_documents` chưa hỗ trợ object storage riêng (S3/R2/Cloudinary authenticated). | **Nghiêm trọng (P0)** |
| **9. CORS & Cấu hình Production** | `SecurityConfig` hỗ trợ `allowedOriginPatterns` và `allowCredentials=true`; `render.yaml` set `JWT_COOKIE_SECURE=true`, `SameSite=None`. Cần đảm bảo `CORS_ALLOWED_ORIGINS` Production không mở quá rộng pattern `*.vercel.app` khi lên hệ thống thật (nên giới hạn domain Vercel chính thức). | **Trung bình** |
| **10. Logging, Backup & Khôi phục** | Chưa có structured JSON logging / correlation ID; `activity_logs.ip_address` luôn `null`; chưa có chiến lược backup tự động PostgreSQL (gói Free Render DB hết hạn sau 30 ngày và không có automated backup); chưa có script migration PostgreSQL đầy đủ cho toàn bộ 32 bảng (hiện mới có mỗi file AI migration). | **Cao** |
| **11. Xử lý lỗi API & Thông báo người dùng** | `GlobalExceptionHandler` trả lỗi tiếng Việt nhất quán. Cần bổ sung handler cho `400 TypeMismatch` / `MissingParam` / `405 MethodNotSupported` để tránh rơi về `500`, và sửa một số lỗi UX trên FE (`ResetPasswordPage`, `FeesPage` cho `MANAGER`, NPE `updateResident`). | **Trung bình** |

---

## 4. Kiểm tra các luồng nghiệp vụ liên module (End-to-End Business Flows)

| Luồng nghiệp vụ liên module | Trạng thái hiện tại | Điểm đứt đoạn / Lệch dữ liệu phát hiện |
|---|---|---|
| **1. Đăng ký cư dân → Xác minh căn hộ → Liên kết → Quản lý thành viên** | Hoạt động chính ở luồng tự đăng ký + duyệt online (`ResidencyVerificationService`) | **Đứt đoạn ở 3 nhánh:** (a) Admin tạo user `RESIDENT` qua `UserService` không tạo bản ghi `Resident`; (b) Manager/Admin tiếp nhận `OFFLINE` không cấp link kích hoạt/đặt mật khẩu cho cư dân mới; (c) Gán cư dân trực tiếp ở `ResidentsPage` (`OWNER`) không tạo `ApartmentOwner` và không ghi `residency_relationship_logs`; (d) Xác minh cư dân có thể duyệt hồ sơ với 0 tài liệu và `getMyInvitations` bị lệch khi SĐT có dấu chấm/gạch ngang. |
| **2. Tạo hóa đơn → Thông báo cư dân → Thanh toán → Kế toán xác nhận → Công nợ** | Hoạt động tốt luồng cơ bản + snapshot đơn giá | **Đứt đoạn / Lệch dữ liệu:** (a) Phí `USAGE` (điện/nước) không có bảng chỉ số công tơ nên tạo hàng loạt bỏ qua hoàn toàn; (b) Hóa đơn quá hạn (`OVERDUE`) phải bấm tay và thanh toán một phần làm mất trạng thái `OVERDUE`; (c) Cư dân nộp chứng từ chuyển khoản không gửi thông báo cho Kế toán; (d) Khoản nợ lẻ `< 1.000đ` bị chặn bởi `@DecimalMin("1000.0")`; (e) Không có phiếu thu / xuất hóa đơn PDF. |
| **3. Tạo phản ánh → AI hỗ trợ → Xác nhận → Quản lý → Kỹ thuật → Xử lý → Đánh giá** | Hoạt động xuyên suốt, dữ liệu AI tách bạch an toàn | **Điểm yếu cần hoàn thiện:** (a) Chỉnh sửa thủ công trên Draft Card bị ghi đè nếu cư dân tiếp tục chat thêm lượt mới với AI; (b) Thiếu tính SLA tự động theo độ ưu tiên & cảnh báo quá hạn cho Manager/KTV; (c) KTV không có trạng thái trả lại việc (`RETURNED` chưa dùng); (d) Admin/Manager/KTV không có giao diện xem danh sách thông báo dù Backend có tạo thông báo cho họ; (e) Lỗi nguy cơ tràn `500` ký tự ở notification khi từ chối/mở lại phản ánh. |
| **4. Đăng ký phương tiện → Quản lý căn hộ → Tính phí gửi xe** | Có liên kết trực tiếp giữa `vehicles` và `FinanceService` | **Đứt đoạn dữ liệu:** (a) Khi cư dân hết hạn thuê, chuyển căn hoặc kết thúc cư trú, xe `ACTIVE` không tự ngưng hoạt động → tiếp tục bị tính phí gửi xe tháng sau; (b) `VehicleType.OTHER` (xe đạp điện) không có nhánh tính phí tự động trong `resolveAutoQuantity`; (c) Căn hộ chỉ có chủ sở hữu (chưa có người ở) không cho Admin đăng ký xe nếu không truyền `residentId`. |
| **5. Lập lịch bảo trì thiết bị → Giao nhân viên → Thực hiện → Lưu lịch sử** | **Chưa có** | Hệ thống mới chỉ xử lý sự cố bị động (reactive) từ phản ánh cư dân, hoàn toàn chưa có module quản lý tài sản/thiết bị chung cư và lịch bảo trì định kỳ (preventative maintenance). |

---

## 5. Tổng hợp danh sách lỗi & thiếu sót theo mức độ ưu tiên

- **P0 (Critical — Phải xử lý trước khi vận hành thật):**
  1. Tắt tài khoản demo mật khẩu `"1"` trên Production (`render.yaml`, `application-render.yml`) và bắt buộc cấu hình `JWT_SECRET` thực tế.
  2. Khắc phục lưu trữ file ephemeral trên Render + lỗi URL ảnh `/uploads/...` giữa Vercel ↔ Render (bật Cloudinary/S3 cho cả ảnh phản ánh/thanh toán lẫn tài liệu cư trú bảo mật).
  3. Vá NPE `500` ở `BuildingService.updateResident` khi cập nhật cư dân tự đăng ký (`idCardNumber == null`).
  4. Vá lỗ hổng bảo mật `GET /api/announcements` (lọc theo `targetType`/`targetApartmentId`/`targetRole`) và gắn `@PreAuthorize` cho các endpoint đọc danh mục ở `BuildingController`/`ResidencyController`.
  5. Đồng bộ `UserService` tự tạo/liên kết `Resident` khi Admin tạo user `RESIDENT`, và sửa `BuildingService.assignResidentToApartment` tạo đúng `ApartmentOwner` + `ResidencyRelationshipLog`.
  6. Bổ sung khóa concurrency (`@Lock`/`@Version`) cho `confirmPayment`, chặn tổng `PENDING` payments vượt công nợ, sửa ngưỡng `< 1.000đ`, và giữ trạng thái `OVERDUE` khi thanh toán một phần hóa đơn quá hạn.
  7. Chuẩn hóa PostgreSQL schema + migration đầy đủ (kèm index & partial unique constraints cho `uk_apartments_*`, `complaint_assignments.is_current`, `vehicles.active`).

- **P1 (High — Quan trọng cho vận hành chung cư 60 căn):**
  - Module ghi nhận chỉ số Điện / Nước (`USAGE`) phục vụ lập hóa đơn hàng loạt.
  - `@Scheduled` tự động đánh dấu hóa đơn quá hạn & quét phản ánh quá hạn SLA kèm thông báo.
  - Giao diện Thông báo (bell + trang danh sách) cho `MANAGER`, `ADMIN`, `TECHNICIAN`, `ACCOUNTANT` + đồng bộ badge realtime/khi đọc.
  - Tự động deactivate hoặc cảnh báo phương tiện khi kết thúc cư trú/hết hạn thuê; hỗ trợ tính phí `VehicleType.OTHER`.
  - Hoàn thiện UI/API còn khuyết: sửa User, luồng kích hoạt tài khoản tiếp nhận `OFFLINE`, `endOwnership`/`renewTenancy` UI, `ownershipCertificateNo` trên UI cư dân, ẩn nút Thêm/Sửa phí với `MANAGER`, bỏ `refreshToken` khỏi JSON body, đồng bộ chính sách mật khẩu mạnh ở đổi mật khẩu, sửa AI `mergeAiDraftResponse` không ghi đè chỉnh sửa thủ công, và kiểm chứng gọi **Google Gemini API thật** với model hợp lệ.

- **P2 (Medium — Nâng cao quản trị & trải nghiệm):**
  - Module Bảo trì định kỳ & Quản lý thiết bị tòa nhà (thang máy, PCCC, máy bơm, máy phát điện).
  - Phiếu thu / Hóa đơn PDF, xuất Excel `.xlsx`, báo cáo công nợ theo căn hộ, bộ lọc năm/tháng khi xuất báo cáo, chống CSV injection.
  - Hoàn thiện tìm kiếm/lọc trên `SettingsLogsPage` (kèm thu thập `ip_address`), `ResidentInvoicesPage`, `ResidentVehiclesPage`, `TechnicianTasksPage`, và xử lý N+1 queries.
  - Cho phép KTV trả lại công việc (`RETURNED`), tách ảnh `BEFORE_FIX` / `AFTER_FIX`, và hoàn thiện vòng đời sửa/hủy hóa đơn/thông báo/tòa nhà.

- **P3 (Low — Tối ưu mở rộng trong tương lai):**
  - AI hỏi đáp nội quy tòa nhà (RAG từ tài liệu nội bộ), QR Code căn hộ, PWA cho điện thoại, OCR chỉ số/chứng từ khi thật sự cần.
