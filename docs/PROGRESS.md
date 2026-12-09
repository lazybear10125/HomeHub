# Tiến độ triển khai dự án BuildingCare

- **Giai đoạn hiện tại:** Hoàn tất toàn bộ 6 giai đoạn, Authentication, Quản lý Quan hệ Cư dân – Căn hộ & **HomeHub AI – Smart Complaint Assistant**
- **Cập nhật lần cuối:** 2026-12-09

## 1. Đã hoàn thành
- [x] **Giai đoạn 1 — Khảo sát & Thiết kế:** Cấu trúc thư mục, schema chuẩn hóa (`database/apartment_management.sql`), `docs/ERD.md`, `docs/DATABASE.md`, `docs/USE_CASE.md`.
- [x] **Giai đoạn 2 — Database & Backend:** Spring Boot 3.5.15 + Java 21 + 26 JPA Entities + 26 Repositories + JWT Security (Access Token + HttpOnly Refresh Token rotation) + GlobalExceptionHandler + 10 Controllers + 12 Services + FileUploadService (local/Cloudinary) + DataInitializer.
- [x] **Giai đoạn 3 — Frontend:** React 18 + Vite + JS + Tailwind CSS + Axios interceptor refresh queue + AuthContext + ToastContext + UI components dùng chung + PortalLayout + ProtectedRoute.
- [x] **Giai đoạn 4 — Tích hợp nghiệp vụ:** Đầy đủ màn hình cho 5 vai trò (`ADMIN`, `MANAGER`, `ACCOUNTANT`, `TECHNICIAN`, `RESIDENT`) gồm Dashboard + Biểu đồ Recharts, Tầng/Căn hộ/Cư dân/Lịch sử cư trú, Phương tiện, Phản ánh (state machine + ảnh + bình luận + đánh giá), Phí/Hóa đơn/Thanh toán QR & đối soát, Thông báo & Nhật ký.
- [x] **Giai đoạn 4b — Phân hệ Authentication hoàn chỉnh (Frontend + Backend + DB):**
  - **Login (`/login`):** Đăng nhập bằng email hoặc tên đăng nhập, BCrypt, JWT + HttpOnly refresh cookie, kiểm tra trạng thái khóa/ngừng hoạt động, điều hướng theo vai trò, lưu ghi nhớ tên đăng nhập.
  - **Register (`/register`):** Đăng ký tài khoản cư dân (`RESIDENT` bắt buộc từ Backend, chống tự nâng quyền, không tự gán căn hộ khi chưa xác minh), kiểm tra trùng email & số điện thoại, chính sách mật khẩu mạnh, xác nhận điều khoản qua Modal.
  - **Forgot Password (`/forgot-password`):** Rate limit chống spam theo IP & email, sinh token ngẫu nhiên `SecureRandom` lưu SHA-256 hash trong bảng `password_reset_tokens` có thời hạn, gửi email qua `JavaMailSender` (không tiết lộ email có tồn tại, không giả lập gửi email khi thiếu SMTP).
  - **Reset Password (`/reset-password?token=...`):** Xác thực token hợp lệ/chưa dùng/chưa hết hạn, cập nhật mật khẩu BCrypt, vô hiệu hóa token & thu hồi toàn bộ refresh token cũ.
  - **SweetAlert2:** Module dùng chung `frontend/src/utils/swal.js` đồng bộ màu sắc Ocean Design System (`authAlert`, `authToast`), giữ nguyên validation inline dưới Input.
- [x] **Giai đoạn 4c — Nghiệp vụ Đăng ký Cư dân & Quản lý Quan hệ Cư dân – Căn hộ:**
  - Tách biệt hoàn toàn `User`, `Resident`, `apartment_owners` (quyền sở hữu) và `apartment_residents` (quan hệ cư trú), hỗ trợ 1 người sở hữu nhiều căn hộ (không mặc định sinh sống), 1 căn hộ nhiều chủ sở hữu / nhiều người cư trú và lịch sử cư trú/thuê không bị ghi đè.
  - Tự động tạo/liên kết hồ sơ `Resident` khi đăng ký tài khoản `RESIDENT` (không gán căn hộ mặc định).
  - Quy trình khai báo & xác minh `OWNERSHIP`, `TENANCY`, `FAMILY_MEMBER` bằng **mã căn hộ (`apartmentCode`)** qua `GET /api/apartments/lookup` + `residency_requests` (không yêu cầu nhập số hợp đồng mua bán/thuê) + `residency_documents` (lưu tại thư mục private, tải qua endpoint kiểm tra JWT + quyền truy cập) + `residency_relationship_logs`, chống gửi trùng `PENDING` đồng thời bằng `active_dedupe_key`.
  - Migration SQL an toàn tại `database/migrations/20261208_apartment_code_and_residency.sql` (backfill mã căn hộ còn thiếu trước khi ép `NOT NULL` + `UNIQUE`).
  - Lời mời thành viên gia đình (`resident_invitations`): Chủ hộ/Manager mời -> thành viên xác nhận -> tạo yêu cầu `FAMILY_MEMBER` chờ Manager phê duyệt cuối cùng.
  - Vòng đời hợp đồng thuê: tự động (`@Scheduled`) hoặc Manager kích hoạt đánh dấu hợp đồng thuê quá hạn (`EXPIRED`) và gia hạn thuê (`renew`), không ảnh hưởng quyền sở hữu của chủ căn hộ.
  - Giao diện Frontend cho Resident (`resident-apartment-page.jsx`, `resident-dashboard-page.jsx`) và Manager (`residency-requests-page.jsx`) dùng SweetAlert2.
- [x] **Giai đoạn 4d — Nâng cấp chuẩn Quản lý Tòa nhà / Mã căn hộ tự động & Tiếp nhận OFFLINE:**
  - Bổ sung thực thể `Building` (`buildings`), gắn `building_id` cho `floors` (`UNIQUE(building_id, floor_number)`) và `building_id`, `floor_number`, `apartment_number` cho `apartments` (`UNIQUE(building_id, floor_number, apartment_number)`).
  - Sinh tự động `apartmentCode = building.code + pad2(floorNumber) + pad2(apartmentNumber)` (VD: `A1205`, `B0803`), khóa không cho đổi vị trí/mã căn hộ khi đã phát sinh dữ liệu liên kết, hiển thị chi tiết chủ sở hữu/cư trú/yêu cầu chờ duyệt/log trên `apartments-page.jsx`.
  - Đối chiếu chéo `apartmentCode + floorNumber` khi tra cứu/đăng ký, bổ sung tra cứu quên mã `GET /api/apartments/lookup-by-location` (không lộ PII chủ sở hữu).
  - Hỗ trợ `ownershipPercentage` (tổng đồng sở hữu `<= 100%`), `sponsorName` cho `FAMILY_MEMBER`, trạng thái `NEED_MORE_INFO`, `from_status -> to_status` + `reason` trên `residency_relationship_logs`.
  - Hỗ trợ Ban quản lý tiếp nhận hồ sơ trực tiếp tại văn phòng (`OFFLINE`, `createdBy=staff`, `channel=OFFLINE`, `POST /api/manager/residency-requests/offline`) đi qua hàng chờ xác minh chuẩn (`PENDING`).
  - Migration SQL idempotent tại `database/migrations/20261208_buildings_and_apartment_code_rules.sql`.
- [x] **Giai đoạn 4e — HomeHub AI Smart Complaint Assistant (Backend + Frontend + DB + E2E):**
  - Bổ sung 4 cột nullable (`ai_summary`, `ai_suggested_priority`, `ai_suggested_category_code`, `client_request_id`) và unique constraint `(resident_id, client_request_id)` vào `complaints`, kèm migration idempotent cho PostgreSQL và MySQL/MariaDB.
  - Backend tích hợp Gemini API qua `AiProperties`, `GeminiLlmClient` (header `x-goog-api-key`, JSON schema, fallback model, bounded retry, timeout, không lộ secret), `AiChatRateLimiter`, `AiComplaintAssistantService` (sanitize HTML/URL, phát hiện cảnh báo khẩn cấp, validate danh mục/ưu tiên/quyền căn hộ), `AiComplaintSubmissionService` (idempotent confirm theo `clientRequestId`).
  - Frontend bổ sung `/resident/complaints/ai-assistant` (`AiComplaintAssistantPage`, `ChatMessageList`, `ComplaintDraftCard`, `ai-complaint-helpers.js`) với `sessionStorage` theo `user.id`, xóa phiên khi đăng xuất, đính kèm ảnh, chuyển form truyền thống giữ nguyên nội dung, và trạng thái fallback khi AI không khả dụng.
- [x] **Giai đoạn 5 — Kiểm thử:** Đã viết và chạy bộ test JUnit + Mockito + MockMvc (`./mvnw clean test`: 10/10 test methods pass, 0 failures) bao phủ nghiệp vụ, RBAC/IDOR, 19 tình huống Authentication, tự sinh mã căn hộ/khóa sửa mã, tra cứu `code + floorNumber` & quên mã, `NEED_MORE_INFO`, đồng sở hữu `%`, `MEMBER` không được mời thành viên, và tiếp nhận `OFFLINE`; kiểm tra build production Frontend (`npm run build`: 0 lỗi).
- [x] **Giai đoạn 6 — Tài liệu & Triển khai:** `docs/API.md`, `docs/DATABASE.md`, `docs/ERD.md`, `docs/ARCHITECTURE.md`, `docs/SETUP.md`, `docs/PROGRESS.md`, `README.md`, `docker-compose.yml`, `Dockerfile`, `.env.example`.

## 2. File đã tạo & chỉnh sửa cho phân hệ Authentication
- **Backend tạo mới:**
  - `backend/src/main/java/com/buildingcare/entity/PasswordResetToken.java`
  - `backend/src/main/java/com/buildingcare/repository/PasswordResetTokenRepository.java`
  - `backend/src/main/java/com/buildingcare/dto/auth/RegisterRequest.java`
  - `backend/src/main/java/com/buildingcare/dto/auth/ForgotPasswordRequest.java`
  - `backend/src/main/java/com/buildingcare/dto/auth/ResetPasswordRequest.java`
  - `backend/src/main/java/com/buildingcare/service/EmailService.java`
  - `backend/src/main/java/com/buildingcare/security/PasswordResetRateLimiter.java`
  - `backend/src/main/java/com/buildingcare/exception/TooManyRequestsException.java`
  - `backend/src/main/java/com/buildingcare/exception/ServiceUnavailableException.java`
- **Backend & Database chỉnh sửa:**
  - `database/apartment_management.sql` (thêm bảng `password_reset_tokens`)
  - `backend/pom.xml` (thêm `spring-boot-starter-mail`)
  - `backend/src/main/resources/application.yml`, `backend/.env.example`, `docker-compose.yml`
  - `backend/src/main/java/com/buildingcare/config/SecurityConfig.java`
  - `backend/src/main/java/com/buildingcare/controller/AuthController.java`
  - `backend/src/main/java/com/buildingcare/service/AuthService.java`
  - `backend/src/main/java/com/buildingcare/service/BuildingService.java`
  - `backend/src/main/java/com/buildingcare/service/ComplaintService.java`
  - `backend/src/main/java/com/buildingcare/repository/UserRepository.java`
  - `backend/src/main/java/com/buildingcare/security/CustomUserDetailsService.java`
  - `backend/src/main/java/com/buildingcare/exception/GlobalExceptionHandler.java`
  - `backend/src/test/resources/application-test.yml`, `backend/src/test/java/com/buildingcare/BuildingCareIntegrationTest.java`
- **Frontend tạo mới:**
  - `frontend/src/utils/swal.js`
  - `frontend/src/components/auth/auth-button.jsx`
  - `frontend/src/components/auth/auth-input.jsx`
  - `frontend/src/components/auth/auth-layout.jsx`
  - `frontend/src/components/auth/register-showcase.jsx`
  - `frontend/src/pages/auth/register-page.jsx`
  - `frontend/src/pages/auth/forgot-password-page.jsx`
  - `frontend/src/pages/auth/reset-password-page.jsx`
- **Frontend chỉnh sửa:**
  - `frontend/package.json`, `frontend/package-lock.json` (thêm `sweetalert2`)
  - `frontend/src/index.css` (style SweetAlert2 theo Ocean Design System)
  - `frontend/src/app.jsx` (routes `/login`, `/register`, `/forgot-password`, `/reset-password`)
  - `frontend/src/contexts/auth-context.jsx`
  - `frontend/src/services/endpoints.js`, `frontend/src/services/api.js`
  - `frontend/src/schemas/forms.js`
  - `frontend/src/pages/auth/login-page.jsx`
  - Chuẩn hóa toàn bộ 43 file component/page/context/hook/layout/route còn lại trong `frontend/src/` sang `kebab-case` và cập nhật toàn bộ đường dẫn import.

## 3. API Authentication đã hoàn thành
| Method | Endpoint | Quyền | Chức năng |
|---|---|---|---|
| POST | `/api/auth/login` | Public | Đăng nhập bằng email hoặc username, cấp JWT + Refresh Cookie |
| POST | `/api/auth/register` | Public | Đăng ký tài khoản cư dân (`RESIDENT`) |
| POST | `/api/auth/forgot-password` | Public | Tạo reset token (hash SHA-256), rate limit & gửi email |
| POST | `/api/auth/reset-password` | Public | Đặt lại mật khẩu mới & vô hiệu hóa token/phiên cũ |
| POST | `/api/auth/refresh` | Public | Làm mới Access Token (rotation) |
| POST | `/api/auth/logout` | Public | Thu hồi Refresh Token & xóa cookie |
| POST | `/api/auth/change-password` | Authenticated | Đổi mật khẩu khi đã đăng nhập |
| GET | `/api/auth/me` | Authenticated | Lấy hồ sơ người dùng hiện tại |

## 4. Cấu hình môi trường cần cung cấp khi chạy thực tế
- **Database & Security:** `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`, `APP_SEED_ENABLED`, `APP_SEED_PASSWORD`.
- **SMTP Mail (bắt buộc để Forgot Password gửi email thật):** `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_FROM`, `MAIL_SMTP_AUTH`, `MAIL_SMTP_STARTTLS`, `FRONTEND_URL` (link reset mật khẩu trỏ về Frontend, mặc định `http://localhost:5173`). Nếu chưa cấu hình `MAIL_HOST`, API `/api/auth/forgot-password` sẽ trả `503 Service Unavailable` thay vì giả lập thành công.
- **Tài khoản cư dân mới đăng ký:** Khi đăng ký tự do qua `/register`, tài khoản mới chỉ có vai trò `RESIDENT` và chưa gắn hồ sơ `Resident`/căn hộ (`residentId = null`) cho đến khi Ban quản lý (`ADMIN`/`MANAGER`) xác minh và liên kết tại mục Cư dân.
