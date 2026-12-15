# 13. HẠN CHẾ HỆ THỐNG, SAI LỆCH TÀI LIỆU & ĐIỂM CHƯA XÁC MINH

Tài liệu này tổng hợp trung thực mọi hạn chế, điểm nối dây một phần, sai lệch giữa tài liệu cũ với mã nguồn hiện tại, và các thành phần chưa thể xác minh live trong môi trường kiểm thử cục bộ.

---

## 1. Các thành phần Backend/Frontend đã có nhưng nối dây một phần hoặc chưa gọi ở UI

| STT | Thành phần | Mô tả thực tế trong code | Mức độ ảnh hưởng |
|---|---|---|---|
| 1 | `IntegrationHealthController` (`/api/integrations/status`, `/api/integrations/test-all`) | Controller tồn tại đầy đủ ở Backend cho `ADMIN` kiểm tra DB, Gemini AI, Cloudinary, Google Sheets, nhưng **không có** hàm gọi trong `endpoints.js` và không có màn hình UI tương ứng. | Trung bình (quản trị viên phải gọi trực tiếp API/Swagger nếu muốn dùng) |
| 2 | Các hàm `endpoints.js` không có UI gọi | 4 hàm có trong Frontend/Backend nhưng chưa có page nào gọi trực tiếp: `usersApi.roles()` (`GET /api/roles` — `UsersPage` đang hardcode mảng `ALL_ROLES`), `communicationApi.announcementDetail(id)` (`GET /api/announcements/{id}`), `complaintsApi.addAttachment()` (`POST /api/complaints/{id}/attachments` — UI gửi ảnh khi `create`/`updateStatus`), `authApi.me()` (`GET /api/auth/me` — mới khai báo `refreshProfile()` trong `AuthContext`, `ProfilePage` đọc từ context). | Thấp |
| 3 | Phân quyền upload file Hợp đồng trên Resident UI vs Backend | `ContractController` quy định `POST /api/contracts/{id}/document` với `@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")`, trong khi `ContractsPage.jsx` ở `residentMode` chỉ nên xem/tải về (`GET /api/contracts/my`, `/document/download`); nếu cư dân cố upload file hợp đồng từ API đó sẽ bị `403` (luồng đúng của cư dân là nộp qua `ResidencyRequest` hoặc BQL upload). | Thấp (cần đồng bộ rõ nghiệp vụ UI nếu cho cư dân upload bổ sung hợp đồng) |
| 4 | Phân quyền lập/khóa kỳ Điện Nước đối với `ACCOUNTANT` | `UtilityMeterController`: `POST /api/utility-readings/periods` và `PATCH /api/utility-readings/periods/{id}/lock` gắn `@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")` — **không bao gồm `ACCOUNTANT`**. Tuy nhiên trên UI, `UtilityReadingsPage` cũng hiển thị cho tuyến `/accountant/utility-readings`; nếu Kế toán bấm tạo/khóa kỳ sẽ nhận `403 Forbidden`. | Trung bình |
| 5 | `PATCH /api/users/{id}/status` và STOMP `sendMessage` thiếu `@Valid` | `UserController.updateStatus` nhận `UpdateStatusRequest` không gắn `@Valid`; `ChatWebSocketController.sendMessage` nhận `@Payload SendChatMessageRequest` không gắn `@Valid` (đều dựa vào kiểm tra thủ công trong Service `UserService`/`ChatMessageService`). | Thấp |

---

## 2. Các hạn chế kỹ thuật / UX đang tồn tại trong code

1. **Xử lý lỗi `ResetPasswordPage.jsx`:** Khi `POST /api/auth/reset-password` trả HTTP `400`, trang này đặt `setTokenError(msg)` và ẩn luôn form nhập mật khẩu, dù lỗi `400` có thể là lỗi mật khẩu mới không khớp hoặc không đạt quy tắc chứ không phải token hết hạn.
2. **Hỗ trợ đa vai trò trên một tài khoản (`PortalLayout.jsx` & `AuthContext`):** Hàm `getHomePathForUser(user)` và `getMenuItems(user)` dùng cấu trúc `if/else if` ưu tiên đơn nhánh (`ADMIN`/`MANAGER` → `ACCOUNTANT` → `TECHNICIAN` → `RESIDENT`). Nếu một tài khoản được Admin gán đồng thời cả `MANAGER` và `ACCOUNTANT` (hoặc `RESIDENT`), giao diện chỉ hiển thị menu của vai trò có thứ tự ưu tiên cao nhất mà chưa có nút chuyển đổi workspace.
3. **Tái thử hàng đợi 401 trong `api.js`:** Khi nhiều request cùng gặp `401` lúc Access Token hết hạn, `processQueue` chạy lại các request đang đợi nhưng chỉ request đầu tiên được gắn `originalRequest._retry = true`.
4. **Rate Limiter lưu trong bộ nhớ JVM:** `AiChatRateLimiter`, `ChatRateLimiter` và `PasswordResetRateLimiter` sử dụng `ConcurrentHashMap` nội bộ. Nếu triển khai đa instance (horizontal scaling) sau này, bộ đếm sẽ không đồng bộ giữa các container (hiện tại Render đang chạy 1 instance nên hoạt động đúng).
5. **Chênh lệch Flyway Migration `V6` giữa PostgreSQL và MySQL:**
   - Trong `db/migration/postgresql/V6__ai_utility_meter_and_tariffs.sql`, file có đầy đủ các lệnh `ALTER TABLE utility_meter_readings ADD COLUMN ...` cho các cột AI Vision & Tariff và `ALTER TABLE invoice_items ADD COLUMN calculation_detail_json TEXT`.
   - Trong `db/migration/mysql/V6__ai_utility_meter_and_tariffs.sql`, file chỉ chạy `MODIFY COLUMN` cho `current_index` & `recorded_at`, không có `ADD COLUMN` cho các cột mới mà trông cậy vào Hibernate `JPA_DDL_AUTO` (`validate` trên Docker Compose MySQL sẽ gặp lỗi nếu database khởi tạo chỉ từ SQL thuần mà chưa có cột mới!).
   - Thực tế `render.yaml` đang chạy `JPA_DDL_AUTO=update` và `FLYWAY_ENABLED` mặc định `false`, đồng thời dựa vào `PostgresSchemaHardener` để bổ sung partial unique index khi khởi động PostgreSQL.
6. **File dư thừa ngoài phạm vi chính thức:** Thư mục `frontend/ios/` và `scripts/build-ios-testflight.sh` vẫn tồn tại trong repository dù phạm vi phát hành chính thức chỉ gồm Web & Android.

---

## 3. Các thành phần đã triển khai nhưng CHƯA kiểm chứng Live ngoài Internet

Trong quá trình kiểm thử và audit hệ thống cục bộ, các dịch vụ bên ngoài sau đây được thay thế bằng cấu hình cục bộ (H2 / stub HTTP / fallback logic), do đó **chưa được kiểm chứng kết nối thực tế tới hạ tầng Production**:

| Dịch vụ / Hạ tầng | Trạng thái trong code | Lý do chưa kiểm chứng live |
|---|---|---|
| **Render Web Service & Managed PostgreSQL** (`render.yaml`) | Có Dockerfile, `application-render.yml`, `PostgresSchemaHardener`, healthcheck `/api/health`. | Chưa kiểm thử trực tiếp trên instance Render thật trong phiên làm việc cục bộ. |
| **Vercel Frontend Production** (`vercel.json`, `frontend/vercel.json`) | Đã cấu hình rewrite SPA & `npm run build` pass. | Chưa deploy live lên Vercel. |
| **Google Gemini API** (`gemini-2.5-flash`, `gemini-2.5-flash-lite`) | Đã cài đủ cho AI Complaint, Utility Vision OCR, HomeHub AI Assistant, kèm fallback an toàn. | Kiểm thử E2E & unit chạy không phụ thuộc quota/key live; chất lượng OCR thực tế với đồng hồ thật chưa đo trên môi trường live. |
| **Google Sheets API v4** (`GoogleSheetsSyncService`, `PollingService`) | Đã pass `GoogleSheetsSyncServiceTest` dùng mock/stub. | Test live `GoogleSheetsLiveVerificationTest` bị `@Disabled` / skip khi chạy `./mvnw test` (1 test skipped) do thiếu Service Account key & Spreadsheet live. |
| **Cloudinary File Storage** (`FileStorageService`) | Có nhánh upload HTTPS tới Cloudinary khi cấu hình `CLOUDINARY_*`. | Test cục bộ dùng Local Storage (`uploads/` và `private-uploads/`). |
| **SMTP Email Server** (`AuthService`) | Có cấu hình gửi mail `JavaMailSender` cho Quên mật khẩu & Kích hoạt. | Chưa kiểm chứng gửi mail tới hộp thư thật. |
| **Firebase Cloud Messaging (FCM)** & **Android Release Signing (.AAB)** | Có plugin `PushNotifications`, `HomeHubDocument.isPushConfigured()` và cấu hình Gradle đọc `keystore.properties` / `ANDROID_KEYSTORE_*`. | Tệp `frontend/android/app/google-services.json` và khóa ký `keystore.properties` không có trong repo; mới build & verify thành công bản `app-debug.apk`. |

---

## 4. Đối chiếu sai lệch so với Bộ tài liệu cũ trong `docs/`

Nếu đọc lại các file tài liệu cũ như `docs/DATABASE.md`, `docs/API.md`, `docs/ARCHITECTURE.md`, `docs/PROGRESS.md`, cần lưu ý các thông tin đã **lỗi thời**:
- **`docs/DATABASE.md` & `database/apartment_management.sql`**: Ghi nhận 32 bảng, thực tế hiện tại là **55 bảng** (+23 bảng thuộc Điện nước AI & Biểu giá, Bảo trì tài sản, Hợp đồng căn hộ, Tài liệu tòa nhà, Chat thời gian thực, Google Sheets).
- **`docs/API.md`**: Thiếu hoàn toàn hơn một nửa tổng số API hiện tại (Utility, Maintenance, Contract, Building Document, HomeHub AI Assistant, Chat REST/STOMP, Google Sheets Sync, Invoice PDF/PNG, Receipt PDF, Excel export).
- **`docs/ARCHITECTURE.md`**: Chỉ mô tả Web-only 3 tầng với MySQL/MariaDB, chưa có kiến trúc đa nền tảng Capacitor Android (`src/platform/*`), STOMP WebSocket và PostgreSQL Production.
- **`docs/PROGRESS.md`**: Ghi tài khoản cư dân tự đăng ký chưa gắn `Resident` (`residentId = null`); thực tế `AuthService.register()` hiện tự động tìm khớp hoặc tạo mới bản ghi `Resident` ngay lúc đăng ký.
- **`docs/HOMEHUB_PRODUCT_BACKLOG.md`**: Từng xếp tính năng OCR công tơ điện/nước vào danh sách hoãn P3; thực tế tính năng này đã được triển khai đầy đủ (`UtilityMeterAiService` + `UtilityAiScanModal`).

---

## 5. Các giả định thiết kế khi lập bộ tài liệu

1. Tài liệu giả định các tham số môi trường Production (`JWT_SECRET`, `DB_*`, `GEMINI_API_KEY`, `GOOGLE_SHEETS_*`, `CLOUDINARY_*`, `ANDROID_KEYSTORE_*`) sẽ được nạp đúng lúc triển khai qua biến môi trường hoặc secret manager như khai báo trong `render.yaml` và `build.gradle`.
2. Toàn bộ mô tả cột CSDL trong `08-database-design.md` và `uml/04-class-diagrams.md` được tổng hợp trực tiếp từ **55 JPA Entity + 8 file Flyway PostgreSQL + 8 file Flyway MySQL**, ưu tiên phản ánh mô hình Entity hiện hành kết hợp với index/constraint thực tế do Flyway & `PostgresSchemaHardener` áp đặt.
