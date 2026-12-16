# TỔNG HỢP CHỨC NĂNG HỆ THỐNG HOMEHUB (BUILDINGCARE)

> Tài liệu này được trích xuất 100% từ mã nguồn thực tế tại `/home/bear/Projects/HomeHub` (`backend` Spring Boot + `frontend` React/Vite/Capacitor Android). Không đưa vào các chức năng chỉ nằm trên tài liệu cũ hoặc chưa triển khai.

---

## 1. Phân loại Actor & Thành phần ngoài

### 1.1. 5 Vai trò chính (RoleCode)
1. **ADMIN** (`ROLE_ADMIN`): Quản trị hệ thống toàn diện (tài khoản, phân quyền, cấu hình hệ thống, nhật ký hoạt động, cấu hình Google Sheets, kiểm tra tích hợp) + kế thừa quyền vận hành của Quản lý và Kế toán trên các endpoint cho phép `hasAnyRole('ADMIN', ...)`.
2. **MANAGER** (`ROLE_MANAGER`): Ban quản lý chung cư (tòa nhà, tầng, căn hộ, cư dân, xác thực cư trú, hợp đồng, phương tiện, tiếp nhận/phân công/nghiệm thu phản ánh, tài sản, lịch bảo trì, thông báo, tài liệu, đồng bộ dữ liệu vận hành).
3. **ACCOUNTANT** (`ROLE_ACCOUNTANT`): Kế toán (loại phí, biểu giá điện/nước bậc thang & đồng giá, kỳ chốt chỉ số, ghi/xác nhận chỉ số, lập/phát hành/hủy hóa đơn, xác nhận/từ chối thanh toán, tài khoản ngân hàng nhận tiền, báo cáo tài chính & xuất CSV/XLSX).
4. **TECHNICIAN** (`ROLE_TECHNICIAN`): Kỹ thuật viên (xem & nhận/trả nhiệm vụ phản ánh, cập nhật trạng thái xử lý & đính kèm ảnh trước/sau sửa chữa, ghi chỉ số điện/nước theo kỳ được giao, quét công tơ bằng AI OCR, xem tài sản & ghi nhận nhật ký bảo trì, phân tích phản ánh bằng AI).
5. **RESIDENT** (`ROLE_RESIDENT`): Cư dân (xem căn hộ & hồ sơ cá nhân, nộp/bổ sung/hủy yêu cầu xác thực cư trú, mời thành viên/chấp nhận lời mời, xem hợp đồng, đăng ký/cập nhật/hủy phương tiện, xem chỉ số điện nước, xem hóa đơn/tải PDF-PNG & gửi thanh toán chuyển khoản, tạo phản ánh thường hoặc qua trợ lý AI, đánh giá/bình luận phản ánh, xem thông báo, tải tài liệu).

### 1.2. Guest (Chưa đăng nhập)
- Đăng nhập (`POST /api/auth/login`)
- Đăng ký tài khoản cư dân (`POST /api/auth/register`)
- Yêu cầu đặt lại mật khẩu (`POST /api/auth/forgot-password`)
- Đặt lại mật khẩu bằng token (`POST /api/auth/reset-password`)
- Làm mới Access Token (`POST /api/auth/refresh`) / Đăng xuất (`POST /api/auth/logout`)
- Kiểm tra trạng thái hệ thống (`GET /api/health`)

### 1.3. Các dịch vụ bên ngoài (External Services)
1. **Google Gemini API** (`GeminiLlmClient` -> `generativelanguage.googleapis.com`): Trợ lý AI hỏi đáp (`HomeHubAiService`), trợ lý AI tạo phản ánh (`AiComplaintAssistantService`), AI OCR đọc chỉ số công tơ điện/nước (`UtilityMeterAiService`).
2. **Google Sheets API v4 & Drive API v3** (`HttpGoogleSheetsClient` -> `oauth2.googleapis.com`, `sheets.googleapis.com`, `googleapis.com/drive`): Đồng bộ dữ liệu 2 chiều (Export/Import/Conflict Resolution) trên 20 module.
3. **SMTP Mail Server** (`EmailService` -> `JavaMailSender`): Gửi email đặt lại mật khẩu (`sendPasswordResetEmail`).
4. **Cloudinary** (`FileStorageService` -> `api.cloudinary.com`): Lưu trữ ảnh upload khi cấu hình `app.cloudinary.*` (fallback về local disk `./uploads` và `./private-uploads`).

### 1.4. Các tác vụ tự động của hệ thống (`@Scheduled`)
1. `ScheduledOperationsService.runMonthlyUtilityPeriodGeneration` (`0 0 6 1 * *`): Tự động tạo kỳ ghi điện/nước đầu tháng.
2. `ScheduledOperationsService.processUtilityPeriodRemindersAndLocks` (`0 0 8 * * *`): Nhắc hạn và tự động khóa kỳ ghi chỉ số quá hạn.
3. `ScheduledOperationsService.runOverdueInvoiceSweep` (`0 15 0 * * *`): Quét và chuyển trạng thái hóa đơn quá hạn sang `OVERDUE`.
4. `ScheduledOperationsService.scanOverdueComplaintSla` (`0 0 * * * *`): Quét phản ánh quá hạn SLA hàng giờ để gửi cảnh báo.
5. `ScheduledOperationsService.scanUpcomingMaintenanceSchedules` (`0 30 7 * * *`): Nhắc lịch bảo trì sắp đến hạn (trong 3 ngày).
6. `ScheduledOperationsService.runContractExpiryAndAlertSweep` (`0 0 8 * * *`): Cập nhật hợp đồng hết hạn (`EXPIRED`) và gửi cảnh báo sắp hết hạn.
7. `ResidencyVerificationService.expireOverdueTenancies` (`0 5 0 * * *`): Hết hạn cư trú thuê (`TENANT`) quá ngày kết thúc và vô hiệu hóa xe liên quan.
8. `GoogleSheetsPollingService.runOutboxWorker` (mỗi 60s): Xử lý hàng đợi `GoogleSheetsSyncQueue` đẩy lên Google Sheets.
9. `GoogleSheetsPollingService.runScheduledSync` (mỗi 30s): Kiểm tra lịch đồng bộ tự động Google Sheets.

---

## 2. Chức năng dùng chung & Phân biệt Nền tảng / Công nghệ

### 2.1. Chức năng dùng chung (Authenticated Users)
- Quản lý phiên & hồ sơ: `GET /api/auth/me`, `POST /api/auth/change-password`, `GET /api/settings/public`, `POST /api/files/upload`.
- Thông báo & Bảng tin: `GET /api/announcements`, `GET /api/announcements/{id}`, `GET /api/notifications`, `GET /api/notifications/unread-count`, `PATCH /api/notifications/{id}/read`, `PATCH /api/notifications/read-all`.
- Tài liệu chung cư: `GET /api/documents`, `GET /api/documents/{id}/download`.
- Chat thời gian thực: Toàn bộ `ChatController` (`/api/chat/**`) và STOMP WebSocket (`/ws-chat`).
- Trợ lý AI HomeHub: `GET /api/ai/assistant/status`, `POST /api/ai/assistant/ask`.

### 2.2. Chỉ có trên Web vs Chỉ có trên Android (Capacitor)
| Tiêu chí | Web Client | Android Client (Capacitor 8) |
|---|---|---|
| Lưu trữ Refresh Token | HttpOnly Cookie (`bc_refresh_token`) + `localStorage` hint | Hardware-backed `SecureStorage` + gửi `{ refreshToken }` trong body |
| Điều hướng chính | Sidebar trái có thể thu gọn (`PortalLayout`) | Bottom Navigation 4 tab + Sheet "Tiện ích" (`NativeBottomNav`) |
| Nút Back vật lý & Deep Link | Browser history | `handleAndroidHardwareBack` + `appUrlOpen` (`DeepLinkListener`) |
| Chụp ảnh / Chọn file | `<input type="file">` | `@capacitor/camera` + `@capacitor/filesystem` + `HomeHubDocumentPlugin.openDocument` |
| In hóa đơn / Bảo trì | `window.print()` (A4 `@media print`) | Mở PDF qua `FileProvider` (`Xem PDF`), ẩn nút in bảo trì |
| Service Worker | Đăng ký `/sw.js` ở production | Tự động hủy đăng ký Service Worker |

### 2.3. Chức năng Realtime, AI & Đồng bộ dữ liệu
- **Realtime**: Chat phòng cộng đồng (`COMMUNITY`), chat tầng (`FLOOR`), chat nội bộ (`INTERNAL_MANAGEMENT`, `INTERNAL_TECHNICIAN`), chat 1-1 (`DIRECT`), nhóm tùy chỉnh (`CUSTOM_GROUP`), trạng thái online/offline (`PRESENCE_CHANGED`), đã đọc (`READ_UPDATED`), ghim/thu hồi/sửa/xóa tin nhắn qua WebSocket STOMP `/ws-chat`.
- **AI (Gemini)**:
  - AI tạo phản ánh cho cư dân (`POST /api/ai/complaints/chat`, `POST /api/ai/complaints/confirm`).
  - AI OCR đọc chỉ số công tơ điện/nước (`POST /api/utility-readings/ai-scan`).
  - AI trợ lý hỏi đáp theo ngữ cảnh vai trò (`POST /api/ai/assistant/ask`).
  - AI phân tích phản ánh cho nhân viên kỹ thuật/quản lý (`POST /api/ai/assistant/complaints/{id}/analyze`).
- **Đồng bộ dữ liệu**: Đồng bộ 2 chiều Google Sheets qua `SyncChangeEvent` -> `GoogleSheetsSyncQueue` + import/preview/apply + xử lý xung đột (`GoogleSheetsConflict`).

---

## 3. Danh sách chức năng chi tiết theo 5 vai trò

### 3.1. Phân hệ Xác thực & Tài khoản (Guest / Authenticated / ADMIN)
| Mã | Tên chức năng | Actor | Controller / Endpoint | Điều kiện & Xử lý chính | Ngoại lệ |
|---|---|---|---|---|---|
| F-AUTH-01 | Đăng nhập | Guest | `AuthController.login` (`POST /api/auth/login`) | Kiểm tra username/email + password qua `AuthenticationManager`, kiểm tra `UserStatus != LOCKED`, cấp JWT Access + Refresh Token, ghi `ActivityLog` | `UnauthorizedException` (sai thông tin / bị khóa) |
| F-AUTH-02 | Đăng ký tài khoản cư dân | Guest | `AuthController.register` (`POST /api/auth/register`) | Validate mật khẩu khớp, SĐT VN, không trùng email/SĐT/username; tạo `User` với role `RESIDENT` + `Resident`; tự động liên kết `ResidentInvitation` đang chờ theo SĐT | `ConflictException`, `BusinessException` |
| F-AUTH-03 | Quên & Đặt lại mật khẩu | Guest | `AuthController.forgotPassword`, `resetPassword` | Rate limit IP; tạo token hash trong `PasswordResetToken`; gửi mail qua `EmailService`; xác thực token chưa dùng & chưa hết hạn | `BusinessException`, `ServiceUnavailableException` (chưa cấu hình SMTP) |
| F-AUTH-04 | Làm mới Token & Đăng xuất | Guest / User | `AuthController.refresh`, `logout` | Kiểm tra `RefreshToken` chưa thu hồi & chưa hết hạn; xoay vòng Refresh Token mới hoặc thu hồi khi logout | `UnauthorizedException` |
| F-AUTH-05 | Đổi mật khẩu & Xem hồ sơ | All Authenticated | `AuthController.changePassword`, `me` | Kiểm tra mật khẩu hiện tại, mật khẩu mới khác mật khẩu cũ, thu hồi cookie phiên cũ | `BusinessException` |
| F-ADM-01 | Quản lý tài khoản & Phân quyền | ADMIN | `UserController` (`/api/users/**`, `/api/roles`) | CRUD user, khóa/mở khóa (`ACTIVE`/`LOCKED`), gán danh sách `RoleCode`, gửi link reset mật khẩu, đồng bộ phòng chat qua `ChatMembershipSyncEvent` | `ConflictException`, `BusinessException`, `ResourceNotFoundException` |
| F-ADM-02 | Nhật ký hoạt động & Cấu hình | ADMIN | `UserController` (`/api/activity-logs`, `/api/settings/**`) | Tra cứu `ActivityLog` theo từ khóa/loại/thời gian; xem & cập nhật `SystemSetting` (`INVOICE_DUE_DAYS`, `MAX_UPLOAD_SIZE_MB`, `ALLOW_PARTIAL_PAYMENT`, `CONTRACT_ALERT_DAYS`) | `BusinessException`, `ResourceNotFoundException` |
| F-ADM-03 | Kiểm tra sức khỏe tích hợp | ADMIN | `IntegrationHealthController` (`/api/integrations/status`, `test-all`) | Kiểm tra kết nối Gemini AI và Google Sheets/Drive (chỉ có API Backend, Frontend chưa gọi) | `ServiceUnavailableException` |

### 3.2. Phân hệ Tòa nhà, Căn hộ, Cư dân, Cư trú & Hợp đồng (ADMIN, MANAGER, RESIDENT)
| Mã | Tên chức năng | Actor | Controller / Endpoint | Điều kiện & Xử lý chính | Ngoại lệ |
|---|---|---|---|---|---|
| F-BLD-01 | Quản lý Tòa nhà, Tầng, Căn hộ | ADMIN, MANAGER (Accountant chỉ xem tầng/căn hộ) | `BuildingController` (`/api/buildings/**`, `/api/floors/**`, `/api/apartments/**`) | CRUD tòa nhà/tầng/căn hộ; chuẩn hóa số căn hộ, sinh `apartmentCode`; không cho xóa nếu còn dữ liệu con/lịch sử; đẩy `SyncChangeEvent` | `ConflictException`, `BusinessException`, `ResourceNotFoundException` |
| F-RES-01 | Quản lý hồ sơ Cư dân & Gán cư trú | ADMIN, MANAGER | `BuildingController` (`/api/residents/**`), `ResidencyController` (`/api/residents/{id}/send-activation`) | Tìm kiếm, tạo/cập nhật cư dân; gán cư trú (`assignResident`), kết thúc cư trú (`endResidency`), chuyển căn hộ (`moveApartment`), gửi kích hoạt tài khoản; đồng bộ phòng chat tầng | `ConflictException`, `BusinessException`, `ResourceNotFoundException` |
| F-RES-02 | Yêu cầu xác thực cư trú (Online & Offline) | RESIDENT (nộp/bổ sung/hủy), MANAGER/ADMIN (duyệt/từ chối/yêu cầu bổ sung/tạo offline) | `ResidencyController` (`/api/residency-requests/**`, `/api/manager/residency-requests/**`) | Cư dân tra cứu căn hộ, tạo `ResidencyRequest` (`OWNERSHIP`/`TENANCY`/`FAMILY_MEMBER`), upload `ResidencyDocument` (CCCD/Hợp đồng/Sổ hồng); BQL thẩm định -> tạo `ApartmentOwner`/`ApartmentResident` + `ResidencyRelationshipLog` | `ConflictException` (trùng yêu cầu / >100% sở hữu), `BusinessException`, `ForbiddenException` |
| F-RES-03 | Lời mời thành viên căn hộ | RESIDENT (chủ hộ/chính), MANAGER/ADMIN | `ResidencyController` (`/api/residents/me/invitations/**`) | Chủ hộ/cư dân chính gửi lời mời theo SĐT (`ResidentInvitation`); người được mời chấp nhận -> sinh `ResidencyRequest` | `ForbiddenException`, `ConflictException`, `BusinessException` |
| F-RES-04 | Gia hạn thuê & Kết thúc sở hữu | ADMIN, MANAGER | `ResidencyController` (`/api/manager/tenancies/**`, `/api/manager/ownerships/**`) | Gia hạn `TENANT`, chạy quét hết hạn quá ngày, kết thúc `ApartmentOwner` | `BusinessException`, `ResourceNotFoundException` |
| F-CTR-01 | Quản lý Hợp đồng căn hộ | ADMIN, MANAGER (quản lý), RESIDENT (xem hợp đồng của mình) | `ContractController` (`/api/contracts/**`) | Tạo/sửa hợp đồng (`SALE`/`RENT`/`OTHER`), upload bản scan PDF/ảnh, xác minh (`verify` -> đồng bộ sang sở hữu/cư trú nếu cấu hình), yêu cầu bổ sung, từ chối, gia hạn, chấm dứt, cảnh báo sắp hết hạn | `ConflictException`, `BusinessException`, `ForbiddenException` |
| F-VEH-01 | Quản lý Phương tiện | ADMIN, MANAGER, RESIDENT (ACCOUNTANT chỉ xem) | `VehicleController` (`/api/vehicles/**`) | Đăng ký xe (`MOTORBIKE`/`CAR`/`OTHER`), kiểm tra regex biển số VN, tránh trùng biển số `ACTIVE`, cập nhật, hủy kích hoạt (`INACTIVE`) | `ConflictException`, `BusinessException`, `ForbiddenException` |

### 3.3. Phân hệ Tài chính & Điện nước (ACCOUNTANT, ADMIN, MANAGER, TECHNICIAN, RESIDENT)
| Mã | Tên chức năng | Actor | Controller / Endpoint | Điều kiện & Xử lý chính | Ngoại lệ |
|---|---|---|---|---|---|
| F-FIN-01 | Quản lý Loại phí & Tài khoản thanh toán | ADMIN, ACCOUNTANT (Manager/Resident chỉ xem) | `FinanceController` (`/api/fees/**`, `/api/payment-accounts/**`) | Tạo/cập nhật `FeeType` (`FIXED`, `PER_SQM`, `PER_VEHICLE`, `USAGE`) và `PaymentAccount` (VietQR) | `ConflictException`, `ResourceNotFoundException` |
| F-UTL-01 | Quản lý Biểu giá điện/nước (Tariff) | ADMIN, ACCOUNTANT (Manager chỉ xem) | `UtilityMeterController` (`/api/utility-readings/tariffs/**`) | Tạo/cập nhật biểu giá `FLAT` hoặc bậc thang `TIERED` (`UtilityTariffTier`), bật/tắt trạng thái, lưu `UtilityTariffHistory` | `ConflictException`, `BusinessException` |
| F-UTL-02 | Quản lý Kỳ chốt & Ghi chỉ số điện/nước | ADMIN, MANAGER, ACCOUNTANT, TECHNICIAN, RESIDENT (chỉ xem) | `UtilityMeterController` (`/api/utility-readings/**`) | Tạo & khóa/mở khóa `UtilityBillingPeriod`; ghi hàng loạt (`batch`), kỹ thuật viên nộp chỉ số (`technician-submit`), AI OCR đọc ảnh công tơ (`ai-scan`), kiểm tra bất thường giảm chỉ số (`ANOMALY`), xác nhận chỉ số (`confirm`), xuất báo cáo XLSX | `BusinessException` (kỳ khóa, đã xuất hóa đơn), `ForbiddenException` |
| F-FIN-02 | Quản lý & Phát hành Hóa đơn | ADMIN, ACCOUNTANT (Manager xem all; Resident xem của mình & tải PDF/PNG) | `FinanceController` (`/api/invoices/**`), `UtilityMeterController.generateUtilityInvoices`, `DashboardReportController` | Tạo hóa đơn lẻ, sinh hàng loạt (`generate-batch`), sinh hóa đơn từ kỳ điện/nước (`generate-invoices`), cập nhật/hủy hóa đơn chưa thanh toán, quét quá hạn (`mark-overdue`), xuất PDF/PNG | `ConflictException`, `BusinessException`, `ForbiddenException` |
| F-FIN-03 | Thanh toán & Xác nhận Thanh toán | RESIDENT (nộp chuyển khoản), ACCOUNTANT/ADMIN (tạo tiền mặt/CK & xác nhận/từ chối) | `FinanceController` (`/api/payments/**`), `DashboardReportController.downloadPaymentReceiptPdf` | Cư dân gửi thanh toán `BANK_TRANSFER` kèm ảnh chứng từ; Kế toán xác nhận (`confirm` -> cập nhật `paidAmount`, `remainingAmount`, `InvoiceStatus`) hoặc từ chối (`reject`); tải biên lai PDF | `BusinessException` (vượt số nợ, không cho trả từng phần), `ConflictException`, `ForbiddenException` |
| F-RPT-01 | Dashboard & Báo cáo tài chính | ADMIN, MANAGER, ACCOUNTANT, TECHNICIAN, RESIDENT | `DashboardReportController` (`/api/dashboard/**`, `/api/reports/**`) | Dashboard riêng theo vai trò; báo cáo doanh thu/công nợ; xuất CSV & XLSX hóa đơn | `ForbiddenException` |

### 3.4. Phân hệ Phản ánh, Kỹ thuật, Tài sản & Bảo trì (RESIDENT, MANAGER, ADMIN, TECHNICIAN)
| Mã | Tên chức năng | Actor | Controller / Endpoint | Điều kiện & Xử lý chính | Ngoại lệ |
|---|---|---|---|---|---|
| F-CMP-01 | Tạo & Theo dõi Phản ánh | RESIDENT | `ComplaintController` (`/api/complaints/**`, `/api/complaint-ratings`), `AiComplaintController` (`/api/ai/complaints/**`) | Tạo phản ánh thường hoặc qua AI chat (`confirm` idempotent theo `clientRequestId`), đính kèm ảnh `REPORT`, bình luận, đánh giá (`ComplaintRating`) sau khi `RESOLVED`/`CLOSED` | `BusinessException`, `ConflictException`, `ForbiddenException` |
| F-CMP-02 | Thẩm định, Phân công & Nghiệm thu Phản ánh | ADMIN, MANAGER | `ComplaintController` (`confirm`, `reject`, `assign`, `close`, `reopen`) | Xác nhận hoặc từ chối phản ánh `PENDING`; phân công `ComplaintAssignment` cho kỹ thuật viên; đóng hoặc mở lại phản ánh `RESOLVED` | `BusinessException`, `ResourceNotFoundException` |
| F-CMP-03 | Xử lý Nhiệm vụ Phản ánh | TECHNICIAN | `ComplaintController` (`my-tasks`, `accept`, `return`, `status`, `addAttachment`, `addComment`) | Xem danh sách nhiệm vụ, nhận việc (`accept`), trả lại (`return`), cập nhật trạng thái (`IN_PROGRESS`, `WAITING_RESIDENT`, `RESOLVED`), đính kèm ảnh `BEFORE_FIX`/`AFTER_FIX` | `BusinessException` (sai chuyển trạng thái), `ForbiddenException` |
| F-MNT-01 | Quản lý Tài sản & Lịch bảo trì | ADMIN, MANAGER (CRUD), TECHNICIAN (xem & ghi log) | `MaintenanceController` (`/api/maintenance/**`) | Quản lý `BuildingAsset`, lập `MaintenanceSchedule` định kỳ, ghi nhận `MaintenanceLog` kết quả & chi phí bảo trì | `ResourceNotFoundException`, `BusinessException` |

### 3.5. Phân hệ Truyền thông, Chat, AI & Đồng bộ Google Sheets
| Mã | Tên chức năng | Actor | Controller / Endpoint | Điều kiện & Xử lý chính | Ngoại lệ |
|---|---|---|---|---|---|
| F-COM-01 | Bảng tin & Thông báo | ADMIN, MANAGER (đăng bảng tin), All (xem & đọc thông báo) | `CommunicationController` (`/api/announcements/**`, `/api/notifications/**`) | Đăng bảng tin theo `ALL_RESIDENTS`/`APARTMENT`/`ROLE`; tự động sinh `Notification` cho người nhận; đếm chưa đọc & đánh dấu đã đọc | `BusinessException`, `ForbiddenException` |
| F-DOC-01 | Quản lý Tài liệu chung cư | ADMIN, MANAGER (upload/xóa), All (xem/tải bản published) | `BuildingDocumentController` (`/api/documents/**`) | Upload tài liệu (`REGULATION`, v.v.), xuất bản/ẩn, tải file về | `ForbiddenException`, `ResourceNotFoundException` |
| F-CHT-01 | Chat thời gian thực | All Authenticated | `ChatController`, `ChatWebSocketController` | Danh sách phòng mặc định & phòng trực tiếp/nhóm; gửi tin nhắn văn bản & đa phương tiện (tối đa 5 file), sửa/xóa/thu hồi/ghim (tối đa 10 ghim), đánh dấu đã đọc/chưa đọc, chặn người dùng, quản lý thành viên/ban/hạn chế trong nhóm | `ForbiddenException`, `BusinessException` (rate limit, file limit) |
| F-AI-01 | Trợ lý AI HomeHub & Phân tích Phản ánh | All (hỏi đáp), ADMIN/MANAGER/TECHNICIAN (phân tích phản ánh) | `HomeHubAiController` (`/api/ai/assistant/**`) | Hỏi đáp theo ngữ cảnh dữ liệu thực của user/role; phân tích nguyên nhân & hướng xử lý phản ánh | `ServiceUnavailableException`, `ForbiddenException` |
| F-SYN-01 | Đồng bộ Google Sheets 2 chiều | ADMIN (cấu hình, test, ensure-tabs, retry, resolve conflict), MANAGER/ACCOUNTANT/TECHNICIAN (xem, trigger sync, preview/apply import theo phạm vi) | `GoogleSheetsSyncController` (`/api/integrations/google-sheets/**`) | Cấu hình `spreadsheetId` & lịch đồng bộ, kiểm tra tab, xuất incremental/full, preview & apply import (chỉ cột cho phép), phát hiện & giải quyết xung đột (`KEEP_HOMEHUB`/`APPLY_SHEET`/`DISMISS`), xem `GoogleSheetsSyncLog` | `BusinessException`, `ServiceUnavailableException` |

---

## 4. Chức năng chưa hoàn thiện / Cần lưu ý
1. **FCM Push Notification (Android)**: Frontend (`notification-adapter.js`) có khởi tạo `@capacitor/push-notifications` và `getPushToken()`, nhưng `android/app/google-services.json` không có trong repo và Backend không có endpoint lưu device token, nên ứng dụng dùng `@capacitor/local-notifications` thay thế.
2. **Integration Health UI**: Backend có `HealthController` (`GET /api/health`) và `IntegrationHealthController` (`GET /api/integrations/status`, `POST /api/integrations/test-all`), nhưng Frontend chưa có màn hình gọi 2 endpoint của `IntegrationHealthController`.
