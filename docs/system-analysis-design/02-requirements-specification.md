# 02. ĐẶC TẢ YÊU CẦU HỆ THỐNG (REQUIREMENTS SPECIFICATION)

Tất cả yêu cầu chức năng (`FR-XXX`) và phi chức năng dưới đây được trích xuất **trực tiếp từ mã nguồn thực tế** (Controller, Service, Frontend Pages, Capacitor Android Adapters).

---

## I. YÊU CẦU CHỨC NĂNG (FUNCTIONAL REQUIREMENTS)

> Quy ước viết tắt Actor: `GUEST` (chưa đăng nhập), `AUTH` (mọi user đã đăng nhập), `ADMIN`, `MANAGER`, `ACCOUNTANT`, `TECHNICIAN`, `RESIDENT`.

### Nhóm 1: Xác thực, Tài khoản & Hệ thống (`FR-001` – `FR-012`)

#### `FR-001` – Đăng nhập hệ thống
- **Mô tả:** Người dùng xác thực bằng `username` và `password` để nhận Access Token (JWT) và Refresh Token.
- **Actor:** `GUEST`
- **Điều kiện đầu vào:** `username` (không rỗng), `password` (không rỗng), header tùy chọn `X-Client-Platform` (`web` hoặc `android`/`ios`).
- **Luồng xử lý chính:**
  1. Client gửi `POST /api/auth/login` với `LoginRequest`.
  2. `AuthService` xác thực thông tin qua `AuthenticationManager` / `UserRepository` (`BCrypt`), kiểm tra `UserStatus != LOCKED`.
  3. Sinh Access JWT (hạn `jwt.access-expiration-ms`, mặc định 15 phút) và Refresh JWT (hạn `jwt.refresh-expiration-ms`, mặc định 7 ngày), lưu bản ghi `RefreshToken` vào DB.
  4. Trên Web: set `HttpOnly` cookie `bc_refresh_token` và bật cờ `bc_has_session=1` trên Frontend. Trên Android Native: trả `refreshToken` trong payload JSON để lưu vào `SecureStorage`.
- **Luồng thay thế:** Không có.
- **Điều kiện ngoại lệ:** Sai mật khẩu/không tồn tại (`401`); tài khoản `LOCKED` (`401`/`403`); thiếu trường validation (`400`).
- **Kết quả đầu ra:** `AuthResponse` chứa `accessToken`, `expiresIn`, `user` (id, username, fullName, roles, residentId), điều hướng tới trang chủ theo vai trò.
- **Quyền truy cập:** Public (`permitAll`).

#### `FR-002` – Tự đăng ký tài khoản Cư dân
- **Mô tả:** Khách tạo mới tài khoản mang vai trò mặc định `RESIDENT` và tự động liên kết hoặc tạo mới hồ sơ `Resident`.
- **Actor:** `GUEST`
- **Điều kiện đầu vào:** `username` (3–60 ký tự, tùy chọn trong `RegisterRequest`; nếu bỏ trống hệ thống tự xử lý/kiểm tra), `fullName` (2–120), `email` (hợp lệ), `phone` (chuẩn SĐT VN `(0|+84)...` ở FE), `password` (8–100 ký tự gồm chữ hoa, thường, số), `confirmPassword`, `acceptTerms=true` ở FE.
- **Luồng xử lý chính:** `RegisterRequest` → `AuthService.register()` kiểm tra trùng username/email/phone → mã hóa BCrypt → gán vai trò `RESIDENT` → tìm/tạo `Resident` đồng bộ → tạo `RefreshToken` & trả `AuthResponse`.
- **Luồng thay thế:** Nếu đã có `Resident` cùng SĐT/email chưa gắn `user_id`, hệ thống gắn `User` mới vào hồ sơ `Resident` đó.
- **Điều kiện ngoại lệ:** `password != confirmPassword` (`400`); trùng username/email (`409`).
- **Kết quả đầu ra:** Tài khoản `ACTIVE` được đăng nhập ngay và chuyển về `/resident/dashboard`.
- **Quyền truy cập:** Public (`permitAll`).

#### `FR-003` – Làm mới phiên đăng nhập (Refresh Token) & Đăng xuất
- **Mô tả:** Cấp Access Token mới khi hết hạn và thu hồi Refresh Token khi đăng xuất hoặc bị thu hồi toàn cục.
- **Actor:** `AUTH` (hoặc client giữ cookie/token hợp lệ)
- **Điều kiện đầu vào:** Refresh token từ cookie `bc_refresh_token` (Web) hoặc body `RefreshTokenRequest` (Native).
- **Luồng xử lý chính:** `POST /api/auth/refresh` kiểm tra JWT Refresh, đối chiếu DB `RefreshToken` (`!revoked && expiresAt > now`), xoay vòng token (revoke token cũ, tạo token mới), trả `AuthResponse`. Khi `POST /api/auth/logout`, thu hồi token hiện tại và xóa cookie/SecureStorage.
- **Luồng thay thế:** Nếu client Android hết phiên (`401`), xóa `SecureStorage` và chuyển về `/login`.
- **Điều kiện ngoại lệ:** Refresh token thiếu, hết hạn, hoặc đã thu hồi (`401`).
- **Kết quả đầu ra:** Cặp token mới hoặc phiên bị xóa sạch.
- **Quyền truy cập:** Public endpoint có xác thực token.

#### `FR-004` – Quên mật khẩu & Đặt lại mật khẩu qua Email Token
- **Mô tả:** Người dùng yêu cầu gửi link đặt lại mật khẩu và nhập mật khẩu mới qua token một lần.
- **Actor:** `GUEST`
- **Điều kiện đầu vào:** `email` (khi quên mật khẩu); `token`, `newPassword`, `confirmPassword` (khi đặt lại).
- **Luồng xử lý chính:**
  1. `POST /api/auth/forgot-password`: qua `PasswordResetRateLimiter` (tối đa 3 lần/300s theo IP/email) → tạo `PasswordResetToken` (UUID) → gửi email HTML chứa link `/reset-password?token=...` (nếu SMTP bật).
  2. `POST /api/auth/reset-password`: xác thực token chưa hết hạn/chưa dùng → cập nhật mật khẩu BCrypt → đánh dấu token đã dùng → thu hồi tất cả `RefreshToken` cũ.
- **Luồng thay thế:** Admin có thể phát hành token reset trực tiếp qua `POST /api/users/{id}/send-reset`.
- **Điều kiện ngoại lệ:** Vượt rate limit (`429`); token sai/hết hạn (`400`). *(Ghi nhận lỗi giao diện: `ResetPasswordPage` hiện xem mọi lỗi `400` là lỗi token hỏng).*
- **Kết quả đầu ra:** Mật khẩu mới có hiệu lực.
- **Quyền truy cập:** Public (`permitAll`).

#### `FR-005` – Đổi mật khẩu cá nhân
- **Mô tả:** Người dùng đang đăng nhập tự đổi mật khẩu của mình.
- **Actor:** `AUTH`
- **Điều kiện đầu vào:** `currentPassword`, `newPassword` (`STRONG_PASSWORD_REGEX`), `confirmPassword`.
- **Luồng xử lý chính:** `POST /api/auth/change-password` kiểm tra mật khẩu cũ khớp BCrypt → kiểm tra khớp xác nhận → lưu mật khẩu mới → thu hồi toàn bộ `RefreshToken` (yêu cầu đăng nhập lại hoặc cập nhật phiên).
- **Luồng thay thế:** Không.
- **Điều kiện ngoại lệ:** Sai mật khẩu hiện tại hoặc mật khẩu mới yếu (`400`).
- **Kết quả đầu ra:** Thành công (`200`).
- **Quyền truy cập:** `authenticated()`.

#### `FR-006` – Quản lý danh sách & tạo tài khoản người dùng nội bộ
- **Mô tả:** Tìm kiếm, tạo mới, cập nhật thông tin tài khoản cho các vai trò hệ thống.
- **Actor:** `ADMIN`
- **Điều kiện đầu vào:** Từ khóa, bộ lọc `status`/`roleCode`, `CreateUserRequest` (`username`, `password` >=6, `fullName`, `email`, `phone`, `roles`), `UpdateUserRequest`.
- **Luồng xử lý chính:** `GET /api/users`, `POST /api/users`, `PUT /api/users/{id}` thao tác bảng `users`, `user_roles`; nếu gán role `RESIDENT` sẽ tự động `ensureResidentForUser` / đồng bộ `Resident`.
- **Luồng thay thế:** Lọc nhân viên kỹ thuật qua `GET /api/users/technicians` (mở cho cả `ADMIN`, `MANAGER`).
- **Điều kiện ngoại lệ:** Trùng username/email (`409`); thiếu role (`400`).
- **Kết quả đầu ra:** `UserResponse` / `PageResponse<UserResponse>`.
- **Quyền truy cập:** `ADMIN` (riêng `GET /api/users/technicians` cho `ADMIN`, `MANAGER`).

#### `FR-007` – Khóa / Mở khóa tài khoản & Phân quyền vai trò
- **Mô tả:** Khóa hoặc kích hoạt tài khoản; gán lại tập hợp vai trò; cấp link reset mật khẩu cho user khác.
- **Actor:** `ADMIN`
- **Điều kiện đầu vào:** `UserStatus` (`ACTIVE` | `LOCKED`), `Set<RoleCode>` (`AssignRolesRequest`).
- **Luồng xử lý chính:** `PATCH /api/users/{id}/status` cập nhật trạng thái user, nếu `LOCKED` thì thu hồi hết `RefreshToken` và đặt `Resident.status = "INACTIVE"`. `PUT /api/users/{id}/roles` ghi lại `user_roles` và đồng bộ membership phòng chat (`ChatMembershipSyncService`).
- **Luồng thay thế:** Không.
- **Điều kiện ngoại lệ:** Admin tự khóa chính mình bị chặn (`400`). Lưu ý `UpdateStatusRequest` ở Backend chưa gắn `@Valid`.
- **Kết quả đầu ra:** `UserResponse` đã cập nhật.
- **Quyền truy cập:** `ADMIN`.

#### `FR-008` – Quản lý cấu hình hệ thống & Nhật ký hoạt động
- **Mô tả:** Xem thông tin công khai tòa nhà; xem/cập nhật tham số vận hành hệ thống và tra cứu `ActivityLog`.
- **Actor:** `AUTH` (xem public settings), `ADMIN` (chỉnh settings & xem logs)
- **Điều kiện đầu vào:** `settingKey` (`BUILDING_NAME`, `BUILDING_ADDRESS`, `BUILDING_PHONE`, `BUILDING_LOGO_URL`, `ALLOW_PARTIAL_PAYMENT`, `INVOICE_DUE_DAYS`, `MAX_UPLOAD_SIZE_MB`, `CONTRACT_ALERT_DAYS`) và `settingValue`.
- **Luồng xử lý chính:** `GET /api/settings/public` dùng cho Header/Sidebar mọi vai trò; `GET /api/settings`, `PUT /api/settings/{key}` (validate dải giá trị trong `SettingService`) và `GET /api/activity-logs` phục vụ màn hình `SettingsLogsPage`.
- **Luồng thay thế:** Không.
- **Điều kiện ngoại lệ:** Giá trị cấu hình ngoài ngưỡng (`1..365` ngày, `1..50` MB, `true/false`) trả `400`.
- **Kết quả đầu ra:** Danh sách cấu hình hoặc `PageResponse<ActivityLogResponse>`.
- **Quyền truy cập:** `/api/settings/public` cho `authenticated()`, còn lại `ADMIN`.

---

### Nhóm 2: Quản lý Tòa nhà, Căn hộ, Cư dân, Cư trú, Hợp đồng & Xe (`FR-013` – `FR-027`)

#### `FR-013` – Quản lý Tòa nhà & Tầng
- **Mô tả:** Tạo, sửa, xem, xóa mềm/xóa tòa nhà và tầng lầu; xem danh sách căn hộ theo tầng.
- **Actor:** `ADMIN`, `MANAGER` (xem danh sách tòa nhà/tầng mở cho mọi `authenticated()`).
- **Điều kiện đầu vào:** `BuildingRequest` (`code`, `name`, `address`, `description`), `FloorRequest` (`floorNumber >= 1`, `name`).
- **Luồng xử lý chính:** CRUD qua `GET/POST/PUT/DELETE /api/buildings` và `/api/floors`; xóa tòa nhà/tầng kiểm tra ràng buộc dữ liệu con trước khi xóa.
- **Luồng thay thế:** `GET /api/buildings` được `RESIDENT` dùng khi chọn tòa nhà trong tra cứu căn hộ gửi yêu cầu cư trú.
- **Điều kiện ngoại lệ:** Trùng mã tòa nhà hoặc trùng số tầng trong cùng tòa (`409`).
- **Kết quả đầu ra:** `BuildingResponse`, `FloorResponse`.
- **Quyền truy cập:** Đọc danh sách: `authenticated()`; Thêm/Sửa/Xóa: `ADMIN`, `MANAGER`.

#### `FR-014` – Quản lý Căn hộ & Tra cứu vị trí căn hộ
- **Mô tả:** Tạo, sửa, xóa mềm căn hộ; tự sinh mã căn hộ chuẩn; lọc theo tòa/tầng/trạng thái; cho phép cư dân tra cứu căn hộ để xin cư trú.
- **Actor:** `ADMIN`, `MANAGER` (CRUD), `ACCOUNTANT` (xem), `RESIDENT` (xem căn hộ của mình & tra cứu công khai vị trí căn hộ).
- **Điều kiện đầu vào:** `ApartmentRequest` (`floorNumber`, `apartmentNumber`, `area >= 10.0`, `roomCount >= 1`, `status`).
- **Luồng xử lý chính:** `POST /api/apartments` tự sinh `apartmentCode` nếu trống (`<BuildingCode><2 chữ số tầng><2 chữ số căn>`), kiểm tra duy nhất trong vùng chưa xóa mềm (`deletedAt IS NULL`). Khi xóa `DELETE /api/apartments/{id}` kiểm tra không còn cư dân/chủ hộ active.
- **Luồng thay thế:** `RESIDENT` gọi `GET /api/apartments/my` xem các căn hộ đang ở/sở hữu, và `GET /api/apartments/lookup`, `GET /api/apartments/lookup-by-location` khi nộp yêu cầu cư trú.
- **Điều kiện ngoại lệ:** Trùng vị trí tầng/số phòng (`409`); xóa căn hộ đang có người ở (`400`).
- **Kết quả đầu ra:** `ApartmentResponse` (kèm danh sách cư dân/chủ hộ active khi xem chi tiết).
- **Quyền truy cập:** CRUD: `ADMIN`, `MANAGER`; Xem chung: `ADMIN`, `MANAGER`, `ACCOUNTANT`; Chi tiết `/api/apartments/{id}`: kiểm tra IDOR nếu là `RESIDENT`.

#### `FR-015` – Quản lý Hồ sơ Cư dân & Kích hoạt tài khoản
- **Mô tả:** Quản lý danh mục nhân khẩu `Resident`, sửa thông tin, liên kết user và cấp liên kết kích hoạt tài khoản cho cư dân tạo ngoại tuyến.
- **Actor:** `ADMIN`, `MANAGER`, `RESIDENT` (chỉ xem hồ sơ bản thân `GET /api/residents/me`).
- **Điều kiện đầu vào:** `ResidentRequest` (`fullName`, `idCardNumber`, `phone`, `email`, `gender`, `hometown`, `dateOfBirth`).
- **Luồng xử lý chính:** `GET/POST/PUT /api/residents*`; `POST /api/residents/{id}/send-activation` tạo tài khoản `User` (hoặc cấp reset token) nếu cư dân chưa kích hoạt đăng nhập.
- **Luồng thay thế:** Đồng bộ tự động sang Google Sheets (`RESIDENTS` — có ẩn bớt số điện thoại và chặn cột nhạy cảm `idCardNumber`).
- **Điều kiện ngoại lệ:** Trùng CCCD/email (`409`); `RESIDENT` gọi xem hồ sơ người khác (`403`).
- **Kết quả đầu ra:** `ResidentResponse` hoặc thông tin activation link.
- **Quyền truy cập:** Quản lý: `ADMIN`, `MANAGER`; `/me`: `RESIDENT`.

#### `FR-016` – Gán cư trú, Chuyển căn hộ & Kết thúc cư trú / sở hữu
- **Mô tả:** Gán cư dân vào căn hộ (`OWNER`, `TENANT`, `FAMILY_MEMBER`), chuyển căn hộ trực tiếp, kết thúc cư trú, gia hạn thời hạn thuê hoặc kết thúc quyền sở hữu.
- **Actor:** `ADMIN`, `MANAGER`
- **Điều kiện đầu vào:** `AssignResidentRequest`, `MoveApartmentRequest`, `EndResidencyRequest`, `RenewTenancyRequest`, `EndOwnershipRequest`.
- **Luồng xử lý chính:**
  - `POST /api/residents/assign`: tạo `ApartmentResident` (`ACTIVE`), cập nhật `Apartment.status` từ `EMPTY` sang `OCCUPIED`, đồng bộ phòng chat căn hộ/tầng (`ChatMembershipSyncService`).
  - `POST /api/residents/residencies/{id}/end`: đặt `ENDED` + ngừng hoạt động xe liên quan nếu không còn cư trú tại căn hộ + chuyển căn hộ về `EMPTY` nếu hết người ở.
  - `POST /api/residents/residencies/{id}/move`: kết thúc bản ghi cũ và mở bản ghi mới sang căn hộ mới.
  - `POST /api/manager/tenancies/{id}/renew` & `POST /api/manager/ownerships/{id}/end`.
- **Luồng thay thế:** Quét tự động hết hạn hợp đồng/thuê qua `POST /api/manager/tenancies/expire-overdue` hoặc cron hàng ngày.
- **Điều kiện ngoại lệ:** Căn hộ đang `MAINTENANCE` hoặc tỷ lệ sở hữu vượt 100% (`400`).
- **Kết quả đầu ra:** `ResidencyItemDto` / `ApartmentOwnerDto`.
- **Quyền truy cập:** `ADMIN`, `MANAGER`.

#### `FR-017` – Nộp, Bổ sung & Hủy yêu cầu xác thực cư trú (Online)
- **Mô tả:** Cư dân tự gửi yêu cầu xác nhận là chủ sở hữu, đồng sở hữu, người thuê hoặc người thân kèm giấy tờ đính kèm.
- **Actor:** `RESIDENT`
- **Điều kiện đầu vào:** `CreateResidencyRequest` (`apartmentCode`, `requestType`, `startDate`, `ownershipPercentage` nếu mua/đồng sở hữu, `landlordName`/`sponsorName`, `idCardNumber`), file tài liệu `ResidencyDocument` (CCCD, sổ hồng, hợp đồng thuê...).
- **Luồng xử lý chính:**
  1. `POST /api/residency-requests` tạo yêu cầu trạng thái `PENDING`, kênh `ONLINE`.
  2. `POST /api/residency-requests/{id}/documents` upload file vào vùng `private-uploads/residency`.
  3. Nếu BQL yêu cầu bổ sung (`NEED_MORE_INFO`), cư dân sửa & gọi `PUT /api/residency-requests/{id}/resubmit`.
  4. Cư dân có thể hủy khi đang chờ qua `POST /api/residency-requests/{id}/cancel` → `CANCELLED`.
- **Luồng thay thế:** Không.
- **Điều kiện ngoại lệ:** Tổng phần trăm sở hữu vượt 100% hoặc sai loại hồ sơ (`400`); tải file vượt dung lượng `MAX_UPLOAD_SIZE_MB` (`400`).
- **Kết quả đầu ra:** `ResidencyRequestResponse`.
- **Quyền truy cập:** `RESIDENT` (kiểm tra chủ sở hữu request).

#### `FR-018` – Tiếp nhận cư trú tại quầy (Offline) & Thẩm định yêu cầu cư trú
- **Mô tả:** BQL tạo hồ sơ cư trú trực tiếp (tự động duyệt nếu hợp lệ) hoặc phê duyệt/yêu cầu bổ sung/từ chối hồ sơ online.
- **Actor:** `ADMIN`, `MANAGER`
- **Điều kiện đầu vào:** `OfflineResidencyRequest`, hoặc `RequestMoreInfoRequest`/`RejectResidencyRequest`.
- **Luồng xử lý chính:**
  - `POST /api/manager/residency-requests/offline`: tạo hoặc ghép `Resident`, tạo `ResidencyRequest` kênh `OFFLINE` và tự động duyệt.
  - `POST /api/manager/residency-requests/{id}/approve`: tạo `ApartmentOwner` (nếu `OWNER`/`CO_OWNER`) và `ApartmentResident` (`ACTIVE`), cập nhật căn hộ `OCCUPIED`, gửi thông báo & đồng bộ phòng chat.
  - `POST /api/manager/residency-requests/{id}/request-more-info` → `NEED_MORE_INFO`.
  - `POST /api/manager/residency-requests/{id}/reject` → `REJECTED`.
- **Luồng thay thế:** Tải giấy tờ xác minh bảo mật qua `GET /api/residency-documents/{documentId}/download`.
- **Điều kiện ngoại lệ:** Hồ sơ đã xử lý trước đó (`409`/`400`); vượt 100% sở hữu (`400`).
- **Kết quả đầu ra:** `ResidencyRequestResponse`.
- **Quyền truy cập:** `ADMIN`, `MANAGER` (riêng download document cho thêm cư dân sở hữu request).

#### `FR-019` – Lời mời thành viên căn hộ (`ResidentInvitation`)
- **Mô tả:** Chủ hộ hoặc cư dân chính mời người thân/bạn ở cùng tham gia căn hộ qua thông tin SĐT/email; người được mời chấp nhận để hệ thống tự sinh yêu cầu cư trú.
- **Actor:** `RESIDENT` (chủ hộ/cư dân chính gửi mời, người được mời chấp nhận), `ADMIN`, `MANAGER`.
- **Điều kiện đầu vào:** `CreateInvitationRequest` (`apartmentCode`, `inviteeName`, `inviteeEmail`, `inviteePhone`).
- **Luồng xử lý chính:** `POST /api/residents/me/invitations` → tạo `ResidentInvitation` (`PENDING`) → người được mời xem qua `GET /api/residents/me/invitations` → `POST .../accept` chuyển `ACCEPTED` & tạo `ResidencyRequest` hoặc `ApartmentResident` tương ứng; người gửi có thể `POST .../cancel` (`CANCELLED`).
- **Luồng thay thế:** Quá hạn lời mời tự hết hiệu lực (`EXPIRED`).
- **Điều kiện ngoại lệ:** Người gửi không phải chủ hộ/cư dân hợp lệ (`403`); người nhận không khớp email/SĐT (`403`).
- **Kết quả đầu ra:** `InvitationResponse` / `ResidencyRequestResponse`.
- **Quyền truy cập:** `ADMIN`, `MANAGER`, `RESIDENT` (có kiểm tra quyền căn hộ & người được mời).

#### `FR-020` – Quản lý Hợp đồng Căn hộ (`ApartmentContract`)
- **Mô tả:** Khởi tạo, chỉnh sửa, tải lên bản PDF/ảnh hợp đồng, xác minh phê duyệt, yêu cầu bổ sung, từ chối, gia hạn và chấm dứt hợp đồng mua bán/thuê/dịch vụ.
- **Actor:** `ADMIN`, `MANAGER` (toàn quyền), `RESIDENT` (xem hợp đồng của mình `GET /api/contracts/my`, tải file hợp đồng lên và download).
- **Điều kiện đầu vào:** `SaveContractRequest` (`contractCode`, `contractType`: `PURCHASE`/`RENTAL`/`SERVICE`, `apartmentId`, `signerName`, `signerRole`, `startDate`, `endDate`, `contractValue`, `ownershipPercentage`), file scan hợp đồng.
- **Luồng xử lý chính:**
  1. Tạo hợp đồng ở `DRAFT` hoặc `PENDING` (`POST /api/contracts`), ghi `ContractHistory`.
  2. Upload chứng từ (`POST /api/contracts/{id}/document`).
  3. BQL thực hiện `verify` (→ `ACTIVE`, tự động gắn `ApartmentOwner` hoặc `ApartmentResident` + cập nhật căn hộ `OCCUPIED` + đồng bộ chat), `request-more-info` (`NEED_MORE_INFO`), `reject` (`REJECTED`), `extend` (gia hạn ngày kết thúc), hoặc `terminate` (`TERMINATED` & kết thúc cư trú/xe liên kết).
- **Luồng thay thế:** Cron `runContractExpiryAndAlertSweep()` hàng ngày lúc 08:00 tự động chuyển hợp đồng quá `endDate` sang `EXPIRED`, kết thúc cư trú thuê & gửi thông báo theo mốc `CONTRACT_ALERT_DAYS` (`30,15,7`).
- **Điều kiện ngoại lệ:** Không thể sửa hợp đồng đã `ACTIVE`/`TERMINATED`/`EXPIRED`; tỷ lệ sở hữu vượt 100%.
- **Kết quả đầu ra:** `ContractResponse`, bảng tổng hợp cảnh báo `ContractAlertSummaryDto`, file tải về qua `/document/download`.
- **Quyền truy cập:** Quản lý: `ADMIN`, `MANAGER`; Xem & upload bổ sung cá nhân: `RESIDENT` (kiểm tra người ký/chủ hộ).

#### `FR-021` – Quản lý Phương tiện (`Vehicle`)
- **Mô tả:** Đăng ký, cập nhật và hủy thẻ xe (`MOTORBIKE`, `CAR`, `OTHER`) gắn với căn hộ.
- **Actor:** `ADMIN`, `MANAGER`, `RESIDENT` (cho căn hộ của mình).
- **Điều kiện đầu vào:** `VehicleRequest` (`apartmentId`, `vehicleType`, `licensePlate`, `brand`, `model`, `color`).
- **Luồng xử lý chính:** `GET /api/vehicles`, `GET /api/vehicles/my`, `POST /api/vehicles`, `PUT /api/vehicles/{id}`, `DELETE /api/vehicles/{id}` (ngừng kích hoạt `status = INACTIVE`). Biển số xe đang `ACTIVE` không được trùng (case-insensitive).
- **Luồng thay thế:** Dữ liệu xe active được tự động đếm để tính phí gửi xe tháng trong `FinanceService`.
- **Điều kiện ngoại lệ:** Biển số đang hoạt động đã tồn tại (`409`); cư dân thao tác lên căn hộ không thuộc mình (`403`).
- **Kết quả đầu ra:** `VehicleResponse`.
- **Quyền truy cập:** Toàn tòa nhà: `ADMIN`, `MANAGER`; Theo căn hộ sở hữu/cư trú: `RESIDENT`.

---

### Nhóm 3: Điện Nước, Biểu phí, Hóa đơn, Thanh toán & Báo cáo (`FR-028` – `FR-041`)

#### `FR-028` – Quản lý Loại phí (`FeeType`)
- **Mô tả:** Khai báo đơn giá và phương pháp tính (`FIXED`, `PER_SQM`, `PER_VEHICLE`, `USAGE`) cho các loại phí chung cư.
- **Actor:** `ADMIN`, `ACCOUNTANT` (tạo/sửa); `MANAGER`, `RESIDENT` (chỉ đọc qua API nếu cần hiển thị).
- **Điều kiện đầu vào:** `FeeTypeRequest` (`code`, `name`, `unit`, `calculationMethod`, `defaultUnitPrice >= 0`, `category`).
- **Luồng xử lý chính:** `GET /api/fees`, `POST /api/fees`, `PUT /api/fees/{id}`.
- **Luồng thay thế:** Không.
- **Điều kiện ngoại lệ:** `MANAGER` gửi `POST`/`PUT /api/fees` bị chặn `403` từ Security/Method Security và Frontend ẩn nút.
- **Kết quả đầu ra:** `FeeTypeResponse`.
- **Quyền truy cập:** Đọc: `ADMIN`, `MANAGER`, `ACCOUNTANT`, `RESIDENT`; Tạo/Sửa: `ADMIN`, `ACCOUNTANT`.

#### `FR-029` – Quản lý Kỳ ghi chỉ số & Biểu giá bậc thang Điện/Nước
- **Mô tả:** Thiết lập kỳ ghi hàng tháng (`UtilityBillingPeriod`: hạn ghi, nhắc nhở, tự động khóa, nhân sự phụ trách) và cấu hình biểu giá điện/nước (`FLAT` hoặc `TIERED` kèm VAT và phụ thu).
- **Actor:** `ADMIN`, `ACCOUNTANT`, `MANAGER` (chỉ tạo/lịch sử/xem tổng quan tùy endpoint — chi tiết ở file 04).
- **Điều kiện đầu vào:** `BillingPeriodRequest`, `TariffRequest` (danh sách `TariffTierInput` liên tục không đứt quãng/chồng chéo).
- **Luồng xử lý chính:** `POST /api/utility-readings/periods` sinh sẵn dòng `UtilityMeterReading` trạng thái `NOT_RECORDED` cho mọi căn hộ đang hoạt động (`OCCUPIED` / có liên kết); `PATCH .../lock` khóa/mở khóa kỳ (mở khóa kỳ hoặc sửa kỳ `LOCKED` chịu kiểm tra role); CRUD bảng giá `/tariffs` lưu kèm `UtilityTariffHistory`.
- **Luồng thay thế:** Cron ngày 1 hàng tháng lúc 06:00 tự sinh kỳ `ELECTRICITY` & `WATER`; cron 08:00 hàng ngày nhắc nhở và khóa kỳ khi đến `lockAt`.
- **Điều kiện ngoại lệ:** Ngày kết thúc < ngày bắt đầu (`400`); bậc thang không hợp lệ (`400`).
- **Kết quả đầu ra:** `BillingPeriodResponse`, `TariffResponse`.
- **Quyền truy cập:** `ADMIN`, `ACCOUNTANT` (quản lý biểu giá & khóa); `ADMIN`, `MANAGER`, `ACCOUNTANT` (thiết lập kỳ).

#### `FR-030` – Ghi nhận, Quét AI OCR & Xác nhận Chỉ số Công tơ Điện/Nước
- **Mô tả:** Kỹ thuật viên hoặc Kế toán/Admin nhập chỉ số công tơ hàng loạt, từng căn hộ, hoặc chụp ảnh đồng hồ để Gemini Vision nhận diện tự động; Kế toán/Admin xác nhận chốt số tiêu thụ và tính thành tiền theo biểu giá hiệu lực.
- **Actor:** `ADMIN`, `ACCOUNTANT`, `MANAGER`, `TECHNICIAN` (nộp cho kỳ được giao), `RESIDENT` (chỉ xem `/my`).
- **Điều kiện đầu vào:** Ảnh đồng hồ + `apartmentId`, `utilityType`, `billingMonth`, `billingYear` (`POST /api/utility-readings/ai-scan`), `BatchMeterReadingRequest`, `TechnicianReadingRequest`, `ConfirmReadingRequest`.
- **Luồng xử lý chính:**
  1. `ai-scan`: `UtilityMeterAiService` gửi ảnh tới Gemini Vision (có fallback nếu AI unavailable) trả `aiDetectedIndex`, `aiConfidence`, `aiImageQuality`, cảnh báo `anomalyFlag` nếu chỉ số mới < chỉ số cũ.
  2. Kỹ thuật viên nộp `POST /api/utility-readings/technician-submit` → chuyển trạng thái `AI_SCANNED` hoặc `MANUAL_SUBMITTED` hoặc `ANOMALY`.
  3. Kế toán/Admin gọi `POST /api/utility-readings/{id}/confirm` (bắt buộc nhập lý do `anomalyResolutionNote` nếu chỉ số giảm) → tính tiêu thụ, áp bậc thang `UtilityTariff` → chuyển `CONFIRMED`.
- **Luồng thay thế:** Xuất báo cáo tiêu thụ `.xlsx` và xem biểu đồ 6 tháng qua `GET /api/utility-readings/report` và `/export-xlsx`.
- **Điều kiện ngoại lệ:** Kỳ đã `LOCKED` (`400`); chỉ số đã `BILLED` (`400`); Kỹ thuật viên nộp cho căn hộ/kỳ không phải nhiệm vụ của mình (`403`).
- **Kết quả đầu ra:** `MeterReadingRowDto` kèm JSON `tariffBreakdownJson`.
- **Quyền truy cập:** Chi tiết tại [04-actors-and-permissions.md](./04-actors-and-permissions.md).

#### `FR-031` – Lập, Cập nhật, Hủy & Phát hành Hóa đơn Hàng loạt / Hóa đơn Điện Nước
- **Mô tả:** Tạo hóa đơn thủ công, sinh hóa đơn hàng loạt cho toàn bộ căn hộ `OCCUPIED` theo `FeeType` hoặc sinh hóa đơn trực tiếp từ các chỉ số điện nước `CONFIRMED`; sửa hóa đơn chưa thu tiền; hủy hóa đơn và quét quá hạn.
- **Actor:** `ADMIN`, `ACCOUNTANT`; `MANAGER` (xem danh sách/chi tiết/export); `RESIDENT` (xem hóa đơn căn hộ của mình).
- **Điều kiện đầu vào:** `CreateInvoiceRequest`, `GenerateBatchInvoiceRequest`, `GenerateUtilityInvoicesRequest`, `UpdateInvoiceRequest`, `CancelInvoiceRequest`.
- **Luồng xử lý chính:**
  - `POST /api/invoices/generate-batch`: duyệt căn hộ `OCCUPIED` chưa có hóa đơn tháng/năm đó → tính phí quản lý theo `area`, phí xe `ACTIVE`, phí cố định và liên kết chỉ số điện nước đã `CONFIRMED` → sinh `Invoice` (`UNPAID`) + `InvoiceItem`, đánh dấu chỉ số thành `BILLED`, gửi thông báo cư dân.
  - `POST /api/invoices/generate-utility-invoices` (qua `/api/utility-readings/generate-invoices`): lập hóa đơn từ các reading `CONFIRMED`.
  - `POST /api/invoices/{id}/cancel`: chỉ cho phép khi `paidAmount == 0` và chưa `PAID`/`PARTIALLY_PAID`.
  - `POST /api/invoices/mark-overdue` (hoặc cron 00:15 hàng ngày): chuyển `UNPAID`/`PARTIALLY_PAID` quá `dueDate` sang `OVERDUE`.
- **Luồng thay thế:** Tải file hóa đơn dạng **PDF** (`GET /api/invoices/{id}/pdf`) hoặc ảnh **PNG** (`GET /api/invoices/{id}/png`) kèm QR chuyển khoản.
- **Điều kiện ngoại lệ:** Sửa/hủy hóa đơn đã phát sinh thanh toán (`400`); trùng hóa đơn tháng cùng căn hộ (`409`/`skipped`).
- **Kết quả đầu ra:** `InvoiceResponse`, `BatchInvoiceResultDto`, file nhị phân PDF/PNG.
- **Quyền truy cập:** Tạo/Sửa/Hủy/Sinh hàng loạt: `ADMIN`, `ACCOUNTANT`.

#### `FR-032` – Ghi nhận, Xác nhận & Từ chối Thanh toán + Xuất Biên lai PDF
- **Mô tả:** Cư dân gửi chứng từ chuyển khoản (`PENDING`), Kế toán/Admin tạo phiếu thu trực tiếp (tiền mặt/chuyển khoản có thể `autoConfirm`) hoặc duyệt/từ chối giao dịch; quản lý tài khoản ngân hàng nhận tiền của tòa nhà.
- **Actor:** `ADMIN`, `ACCOUNTANT`, `RESIDENT` (chỉ tạo giao dịch `BANK_TRANSFER` cho hóa đơn căn hộ mình & tải biên lai PDF).
- **Điều kiện đầu vào:** `CreatePaymentRequest` (`invoiceId`, `amount >= 0.01`, `paymentMethod`, `transactionReference`, `proofImageUrl`), `RejectPaymentRequest`, `PaymentAccountRequest`.
- **Luồng xử lý chính:**
  1. `POST /api/payments`: kiểm tra `ALLOW_PARTIAL_PAYMENT`, số tiền tối thiểu `1.000đ` (trừ khi trả hết phần còn lại), tổng `PENDING + amount <= remainingAmount`, không trùng `transactionReference`. Cư dân không bao giờ được `autoConfirm`.
  2. `POST /api/payments/{id}/confirm`: dùng lock bi quan (`findByIdForUpdate`) → chuyển payment sang `CONFIRMED`, cộng dồn `paidAmount`, giảm `remainingAmount`, cập nhật hóa đơn sang `PAID` / `PARTIALLY_PAID` / giữ `OVERDUE`, gửi thông báo & log.
  3. `POST /api/payments/{id}/reject`: chuyển `REJECTED` kèm lý do.
  4. `GET /api/payments/{id}/receipt/pdf`: sinh phiếu thu PDF bằng OpenPDF.
- **Luồng thay thế:** Cấu hình tài khoản ngân hàng (`GET/POST/PUT /api/payment-accounts`) để sinh QR VietQR động trên hóa đơn.
- **Điều kiện ngoại lệ:** Thanh toán vượt quá nợ còn lại (`400`); cư dân chọn phương thức `CASH` (`403`); trùng mã giao dịch (`409`).
- **Kết quả đầu ra:** `PaymentResponse`, file biên lai PDF.
- **Quyền truy cập:** Duyệt/từ chối/quản lý bank account: `ADMIN`, `ACCOUNTANT`; Gửi chứng từ & xem biên lai: `ADMIN`, `ACCOUNTANT`, `RESIDENT`.

#### `FR-033` – Báo cáo Tài chính & Xuất dữ liệu CSV / XLSX
- **Mô tả:** Thống kê tổng quan Dashboard theo 4 vai trò (`admin`, `accountant`, `technician`, `resident`) và báo cáo doanh thu, tỷ lệ thu, xuất danh sách hóa đơn ra CSV / Excel `.xlsx`.
- **Actor:** `ADMIN`, `MANAGER`, `ACCOUNTANT`, `TECHNICIAN`, `RESIDENT`.
- **Điều kiện đầu vào:** `year`, `month` (tùy chọn).
- **Luồng xử lý chính:** `GET /api/dashboard/{role}`, `GET /api/reports/financial`, `GET /api/reports/invoices/export` (CSV UTF-8), `GET /api/reports/invoices/export-xlsx` (Apache POI).
- **Luồng thay thế:** Không.
- **Điều kiện ngoại lệ:** Truy cập dashboard của vai trò khác (`403`).
- **Kết quả đầu ra:** Dashboard DTO, FinancialReportDto, file `.csv` / `.xlsx`.
- **Quyền truy cập:** Theo từng endpoint vai trò.

---

### Nhóm 4: Phản ánh Sự cố, Trợ lý AI & Bảo trì Kỹ thuật (`FR-042` – `FR-054`)

#### `FR-042` – Tạo Phản ánh Sự cố (Thủ công & Trợ lý AI hội thoại)
- **Mô tả:** Cư dân gửi phản ánh sự cố kèm danh mục, mức độ ưu tiên, vị trí và ảnh hiện trường (tối đa 5 ảnh); hỗ trợ giao diện chat AI từng bước trích xuất nháp phản ánh trước khi xác nhận gửi.
- **Actor:** `RESIDENT`
- **Điều kiện đầu vào:** `CreateComplaintRequest` hoặc hội thoại `AiComplaintDtos.ChatRequest` → `ConfirmAiComplaintRequest` (`clientRequestId` chống gửi trùng).
- **Luồng xử lý chính:**
  - Thủ công: `POST /api/complaints` → kiểm tra quyền cư dân trên căn hộ → lưu `Complaint` (`PENDING`), lưu `AttachmentStage.BEFORE`, ghi `ComplaintStatusHistory`, thông báo `MANAGER`.
  - AI Assistant: `POST /api/ai/complaints/chat` gọi Gemini có context danh mục & căn hộ → trả lời + cập nhật `draft` + phát hiện khẩn cấp (cháy nổ/chập điện/mắc kẹt thang máy) → `POST /api/ai/complaints/confirm` (idempotent theo `clientRequestId`) tạo `Complaint` gắn thêm cờ `aiGenerated=true`, `aiSummary`, `aiSuggestedCategoryCode`.
- **Luồng thay thế:** Cư dân có thể chuyển từ chế độ AI sang form truyền thống mà giữ nguyên dữ liệu đã điền.
- **Điều kiện ngoại lệ:** Căn hộ không thuộc cư dân (`403`); vượt giới hạn hoặc AI lỗi kết nối (trả fallback an toàn, không làm crash luồng).
- **Kết quả đầu ra:** `ComplaintResponse` với mã `PA-YYYY-NNN`.
- **Quyền truy cập:** `RESIDENT`.

#### `FR-043` – Xác nhận, Từ chối, Phân công & Nghiệm thu/Đóng/Mở lại Phản ánh
- **Mô tả:** BQL tiếp nhận xử lý phản ánh theo vòng đời chuẩn, điều phối kỹ thuật viên, nghiệm thu kết quả hoặc yêu cầu làm lại.
- **Actor:** `ADMIN`, `MANAGER`
- **Điều kiện đầu vào:** `ConfirmComplaintRequest`, `RejectComplaintRequest`, `AssignTechnicianRequest`, `ReopenComplaintRequest`.
- **Luồng xử lý chính:**
  1. `PENDING` → `confirmComplaint` (`CONFIRMED`, cho phép chỉnh `priority`) hoặc `rejectComplaint` (`REJECTED`).
  2. `CONFIRMED` / `ASSIGNED` → `assignTechnician`: chuyển các assignment `isCurrent=true` cũ sang `REASSIGNED`, tạo assignment mới `ASSIGNED` (lưu `dueDate`), cập nhật complaint sang `ASSIGNED`.
  3. Sau khi KTV báo `RESOLVED`: BQL gọi `closeComplaint` (`CLOSED`) hoặc `reopenComplaint` (`IN_PROGRESS`, xóa `resolvedAt`, thông báo lại KTV).
- **Luồng thay thế:** Cron SLA hàng giờ cảnh báo khi phản ánh mở quá `dueDate` (hoặc ngưỡng mặc định URGENT 4h, HIGH 24h, MEDIUM 48h, LOW 72h).
- **Điều kiện ngoại lệ:** Phân công cho user không có vai trò `TECHNICIAN` active (`400`); đóng phản ánh chưa `RESOLVED` (`400`).
- **Kết quả đầu ra:** `ComplaintResponse`, `AssignmentDto`.
- **Quyền truy cập:** `ADMIN`, `MANAGER`.

#### `FR-044` – Thực hiện Nhiệm vụ Kỹ thuật viên
- **Mô tả:** Kỹ thuật viên xem công việc được giao, bấm tiếp nhận (`ACCEPTED`) hoặc trả lại BQL (`RETURNED`), cập nhật tiến độ xử lý kèm ảnh sau sửa chữa (`AFTER_FIX`).
- **Actor:** `TECHNICIAN`
- **Điều kiện đầu vào:** `assignmentId`, `UpdateComplaintStatusRequest` (`IN_PROGRESS`, `WAITING_RESIDENT`, `RESOLVED`), `note`, ảnh đính kèm.
- **Luồng xử lý chính:**
  - `GET /api/complaint-assignments/my-tasks`
  - `POST /api/complaint-assignments/{id}/accept` → `ACCEPTED`
  - `POST /api/complaint-assignments/{id}/return` → `RETURNED`, đưa phản ánh về `CONFIRMED` để BQL phân công người khác.
  - `PATCH /api/complaints/{id}/status`: kiểm tra nghiêm ngặt bảng `TECHNICIAN_TRANSITIONS`; khi chuyển `RESOLVED` đặt `AssignmentStatus.COMPLETED` và ghi `resolvedAt`.
- **Luồng thay thế:** Bình luận trao đổi công việc qua `POST /api/complaint-comments`.
- **Điều kiện ngoại lệ:** KTV cập nhật nhiệm vụ không phải của mình (`403`); bước chuyển trạng thái không hợp lệ (`400`).
- **Kết quả đầu ra:** `AssignmentDto`, `ComplaintResponse`.
- **Quyền truy cập:** `TECHNICIAN` (riêng `PATCH /status` cho phép thêm `ADMIN`, `MANAGER`).

#### `FR-045` – Bình luận, Đính kèm & Đánh giá Phản ánh
- **Mô tả:** Các bên liên quan trao đổi bình luận trên hồ sơ phản ánh; cư dân chấm điểm 1–5 sao và nhận xét sau khi phản ánh đạt `RESOLVED` hoặc `CLOSED`.
- **Actor:** `ADMIN`, `MANAGER`, `TECHNICIAN` (bình luận), `RESIDENT` (bình luận & đánh giá).
- **Điều kiện đầu vào:** `CreateCommentRequest`, `CreateRatingRequest` (`rating` 1–5).
- **Luồng xử lý chính:** `POST /api/complaint-comments`, `POST /api/complaint-ratings` (mỗi phản ánh tối đa 1 `ComplaintRating` do cư dân tạo phản ánh gửi).
- **Luồng thay thế:** Không.
- **Điều kiện ngoại lệ:** Đánh giá khi phản ánh chưa xong hoặc gửi trùng (`400`/`409`).
- **Kết quả đầu ra:** `CommentDto`, `RatingDto`.
- **Quyền truy cập:** Kiểm tra theo `enforceReadAccess` & người tạo phản ánh.

#### `FR-046` – Quản lý Tài sản Tòa nhà & Bảo trì Phòng ngừa (`Maintenance`)
- **Mô tả:** Quản lý danh mục thiết bị tòa nhà (thang máy, PCCC, máy bơm...), sinh mã QR định danh thiết bị, lập lịch bảo trì định kỳ theo chu kỳ `frequencyDays`, và ghi nhận nhật ký bảo trì.
- **Actor:** `ADMIN`, `MANAGER` (tài sản, lịch & nhật ký), `TECHNICIAN` (xem lịch/tài sản và ghi nhật ký bảo trì).
- **Điều kiện đầu vào:** `AssetRequest`, `ScheduleRequest` (`frequencyDays` 1–3650), `LogRequest` (`result`, `cost`, `summary`).
- **Luồng xử lý chính:**
  - CRUD `/api/maintenance/assets`, `/api/maintenance/schedules`, `/api/maintenance/logs`.
  - Khi KTV/BQL ghi nhật ký gắn `scheduleId`, hệ thống cập nhật `lastCompletedAt` và tự tính `nextDueDate = performedDate + frequencyDays`.
  - Cron 07:30 hàng ngày nhắc các lịch sắp đến hạn trong 3 ngày tới.
- **Luồng thay thế:** `QrCodeSvg` hiển thị mã QR trên UI cho từng thiết bị.
- **Điều kiện ngoại lệ:** Trùng mã tài sản `code` (`409`).
- **Kết quả đầu ra:** `AssetResponse`, `ScheduleResponse`, `LogResponse`.
- **Quyền truy cập:** Tạo/sửa tài sản & lịch: `ADMIN`, `MANAGER`; Xem & ghi nhật ký: `ADMIN`, `MANAGER`, `TECHNICIAN`.

#### `FR-047` – Trợ lý AI Tổng quát & Phân tích Phản ánh cho Nhân viên (`HomeHubAi`)
- **Mô tả:** Mọi người dùng hỏi đáp trực tiếp với Trợ lý AI HomeHub dựa trên dữ liệu được phân quyền thực tế của chính mình; nhân viên kỹ thuật/BQL bấm phân tích nhanh hồ sơ phản ánh để nhận tóm tắt, gợi ý mức ưu tiên và mẫu phản hồi cư dân.
- **Actor:** `AUTH` (Ask Assistant), `ADMIN`/`MANAGER`/`TECHNICIAN` (Analyze Complaint).
- **Điều kiện đầu vào:** `AssistantAskRequest` (`question` tối đa 2000 ký tự, `history`), `complaintId`.
- **Luồng xử lý chính:** `POST /api/ai/assistant/ask` đi qua `AiChatRateLimiter` (20 req/60s/user) → `HomeHubAiService` nạp context đúng phạm vi vai trò (cư dân chỉ thấy căn hộ/hóa đơn/phản ánh/chỉ số/hợp đồng của mình; nhân sự chỉ thấy số liệu tổng hợp và task được giao) → gọi Gemini và trả câu trả lời.
- **Luồng thay thế:** Kiểm tra trạng thái bật/tắt AI qua `GET /api/ai/assistant/status`.
- **Điều kiện ngoại lệ:** Vượt rate limit (`429`); KTV phân tích phản ánh không được phân công (`403`).
- **Kết quả đầu ra:** `AssistantAskResponse`, `ComplaintAnalysisResponse`.
- **Quyền truy cập:** `/status`, `/ask`: `authenticated()`; `/complaints/{id}/analyze`: `ADMIN`, `MANAGER`, `TECHNICIAN`.

---

### Nhóm 5: Giao tiếp, Thông báo, Tài liệu, Chat Realtime & Đồng bộ Google Sheets (`FR-055` – `FR-076`)

#### `FR-055` – Đăng Bảng tin Thông báo Tòa nhà & Thông báo Cá nhân
- **Mô tả:** BQL đăng thông báo chung (`ALL_RESIDENTS`), theo vai trò (`ROLE`), hoặc theo nhóm căn hộ (`APARTMENT`); hệ thống gửi thông báo tự động (`Notification`) đến chuông của từng user liên quan.
- **Actor:** `ADMIN`, `MANAGER` (đăng bảng tin); `AUTH` (xem thông báo & đánh dấu đã đọc).
- **Điều kiện đầu vào:** `CreateAnnouncementRequest` (`title`, `content`, `targetType`, `targetRole`, `targetApartmentId`).
- **Luồng xử lý chính:** `POST /api/announcements` tạo `Announcement` và phân phối `Notification` hàng loạt; người dùng nhận qua `GET /api/notifications`, `GET /api/notifications/unread-count` (FE poll mỗi 30s) và đánh dấu đã đọc.
- **Luồng thay thế:** Trên Android Native, nhận Local Notification (và Push FCM nếu đã cấu hình `google-services.json`).
- **Điều kiện ngoại lệ:** Đọc/sửa thông báo của user khác (`403`).
- **Kết quả đầu ra:** `AnnouncementResponse`, `NotificationResponse`.
- **Quyền truy cập:** Đăng tin: `ADMIN`, `MANAGER`; Đọc/Đánh dấu đã đọc: `authenticated()` có lọc quyền hiển thị.

#### `FR-056` – Kho Tài liệu & Nội quy Tòa nhà (`BuildingDocument`)
- **Mô tả:** BQL tải lên, phân loại, xuất bản/ẩn và xóa tài liệu nội quy, PCCC, hướng dẫn; mọi thành viên tải xuống các tài liệu đã xuất bản.
- **Actor:** `ADMIN`, `MANAGER` (Upload/Delete/Xem cả nháp); `ACCOUNTANT`, `TECHNICIAN`, `RESIDENT` (Xem & Tải tài liệu `published = true`).
- **Điều kiện đầu vào:** Multipart `file` + `title`, `category`, `description`, `published`.
- **Luồng xử lý chính:** `POST /api/documents` lưu file vào `private-uploads/residency` (hoặc storage provider) → `GET /api/documents` lọc theo quyền → `GET /api/documents/{id}/download`.
- **Luồng thay thế:** Trên Android Native, file tải về được mở trực tiếp bằng `HomeHubDocument.openDocument` (hoặc Share sheet nếu chưa cài app đọc PDF).
- **Điều kiện ngoại lệ:** User thường tải tài liệu `published=false` (`403`).
- **Kết quả đầu ra:** `BuildingDocumentDto` / `Resource` tải về.
- **Quyền truy cập:** Quản lý: `ADMIN`, `MANAGER`; Đọc bản công khai: `authenticated()`.

#### `FR-057` – Chat Thời gian thực (Hệ thống, Nhóm tùy biến, 1-1 & Kiểm duyệt)
- **Mô tả:** Hệ thống chat nổi (Floating Chat Widget) đồng bộ phòng chat tự động (Toàn chung cư, Theo tầng, Theo căn hộ, Cư dân–BQL, BQL nội bộ) + chat 1-1 + tạo nhóm riêng, hỗ trợ STOMP WebSocket realtime, ảnh/PDF đính kèm, trích dẫn trả lời, chỉnh sửa, thu hồi, xóa mềm, ghim tin nhắn, trạng thái đã xem, chặn 1-1 và hạn chế/cấm thành viên.
- **Actor:** `AUTH` (tất cả vai trò đã đăng nhập, phân quyền phòng theo `ChatMembershipSyncService` và `memberRole`).
- **Điều kiện đầu vào:** `SendChatMessageRequest` (`content <= 4000`, `clientMessageId` chống lặp), file đính kèm (tối đa 5 file × 5MB).
- **Luồng xử lý chính:**
  1. Kết nối STOMP tới `/ws-chat` kèm JWT ở STOMP header `CONNECT`, xác thực qua `WebSocketAuthChannelInterceptor`.
  2. Gửi tin nhắn qua `/app/chat/rooms/{roomId}/send` (hoặc REST fallback `POST /api/chat/rooms/{id}/messages`), qua `ChatRateLimiter` (20 tin/15s và chặn spam lặp 3 lần/12s).
  3. Server lưu DB `chat_messages` + `chat_message_attachments`, phát sự kiện realtime tới `/topic/chat.room.{roomId}` và `/user/queue/chat`.
  4. Hỗ trợ chỉnh sửa (`PUT`), thu hồi (`POST .../recall`), xóa (`DELETE`), ghim/bỏ ghim (`POST/DELETE .../pin`), đánh dấu đã đọc (`POST .../read`), tìm kiếm danh bạ (`GET /api/chat/contacts`), chặn user (`POST /api/chat/users/{id}/block`), hạn chế/ban thành viên (`restrict`, `ban`, `unban`).
- **Luồng thay thế:** Nếu mất kết nối WebSocket tạm thời, Frontend tự fallback sang REST `POST` và tự động kết nối lại sau mỗi `3000ms`.
- **Điều kiện ngoại lệ:** Gửi vào phòng không phải thành viên hoặc bị `isBanned` / `isRestricted` (`403`); bị chặn 1-1 (`403`/`400`); vượt giới hạn gửi tin (`429`).
- **Kết quả đầu ra:** `ChatRoomDto`, `ChatMessageDto`, sự kiện realtime `ChatSocketEvent`.
- **Quyền truy cập:** `authenticated()` + kiểm tra membership & moderation theo từng phòng.

#### `FR-058` – Đồng bộ Google Sheets Hai chiều & Giải quyết Xung đột
- **Mô tả:** Kết nối tới Google Spreadsheet cấu hình, xuất dữ liệu 20 module ra các tab sheet (Export/Push), xem trước và nhập thay đổi từ Sheet về DB (Import Preview & Apply), chạy hàng đợi retry tự động và xử lý xung đột phiên bản/dữ liệu.
- **Actor:** `ADMIN` (cấu hình kết nối & đồng bộ 20 module), `MANAGER` (13 module), `ACCOUNTANT` (7 module), `TECHNICIAN` (5 module). `RESIDENT` bị cấm hoàn toàn.
- **Điều kiện đầu vào:** `UpdateConfigRequest` (`spreadsheetId`, `syncMode`, `syncIntervalSeconds` 30–86400), `ImportPreviewRequest`, `ResolveConflictRequest`.
- **Luồng xử lý chính:**
  - `GET /api/integrations/google-sheets/overview`, `PUT .../config`, `POST .../test-connection`, `GET .../inspect`, `POST .../ensure-tabs`.
  - Khi các Service nghiệp vụ phát `SyncChangeEvent`, bản ghi được xếp vào `google_sheets_sync_queue`; người dùng cũng có thể chủ động bấm `POST .../sync`, `POST .../retry-failed`.
  - Nhập ngược: `POST .../import/preview` → phát hiện khác biệt/xung đột ghi `GoogleSheetsConflict` → `POST .../import/apply` và `POST .../conflicts/{id}/resolve`.
- **Luồng thay thế:** `IntegrationHealthController` (`/api/integrations/status`, `/test-all`) phục vụ kiểm tra sức khỏe DB, AI, Cloudinary, Google Sheets (chưa có trang UI riêng gọi trực tiếp).
- **Điều kiện ngoại lệ:** Cư dân hoặc nhân sự truy cập module ngoài phạm vi vai trò (`403`); thiếu credentials Google Service Account (`503`/trạng thái lỗi cấu hình).
- **Kết quả đầu ra:** `OverviewResponse`, `SyncResultResponse`, `ImportPreviewResponse`, danh sách log/conflict.
- **Quyền truy cập:** `ADMIN`, `MANAGER`, `ACCOUNTANT`, `TECHNICIAN` (lọc chi tiết theo `GoogleSheetsMappingService`).

#### `FR-059` – Trải nghiệm Native Android Capacitor (Nút Back, Camera, FileProvider, Deep Link, Offline Banner)
- **Mô tả:** Tối ưu ứng dụng khi chạy trong WebView Android Capacitor: giữ phiên an toàn trong Android Keystore, thanh điều hướng đáy + sheet tiện ích, chụp ảnh/chọn ảnh có xin quyền runtime, mở PDF qua `Intent.ACTION_VIEW`, nhận deep link `com.homehub.buildingcare://`, xử lý nút Back vật lý theo tầng UI và banner cảnh báo mất mạng.
- **Actor:** Mọi vai trò khi sử dụng Android App.
- **Điều kiện đầu vào:** Thiết bị Android API >= 24 (`minSdkVersion 24`).
- **Luồng xử lý chính:** `initializePlatformShell()` khởi tạo StatusBar (`#007d9c`), SplashScreen, Keyboard inset (`--hh-keyboard-height`), Network listener, Deep Link listener và Hardware Back stack (Swal → Modal → Chat back → Chat close → Router back → double-tap minimizeApp).
- **Luồng thay thế:** Khi chạy trên Web, tự động kích hoạt Service Worker `/sw.js` (ở mode prod) và Sidebar truyền thống.
- **Điều kiện ngoại lệ:** Thiết bị không cài ứng dụng đọc PDF sẽ tự chuyển qua `@capacitor/share` nhờ bắt mã lỗi `NO_VIEWER_FOUND` từ `HomeHubDocumentPlugin`.
- **Kết quả đầu ra:** Trải nghiệm native mượt mà và an toàn trên Android.
- **Quyền truy cập:** Mọi người dùng Android App.

---

## II. YÊU CẦU PHI CHỨC NĂNG (NON-FUNCTIONAL REQUIREMENTS)

| Mã | Nhóm | Yêu cầu thực tế quan sát được từ mã nguồn |
|---|---|---|
| `NFR-01` | **Bảo mật & Xác thực** | Stateless JWT (Access + Refresh rotation), mật khẩu băm `BCrypt`, `Register`/`Reset`/`ChangePassword` bắt buộc >=8 ký tự gồm chữ hoa, chữ thường, chữ số (`STRONG_PASSWORD_REGEX`). Web dùng `HttpOnly` Refresh Cookie (`SameSite=Lax/None`), Android lưu Refresh Token trong Keystore (`SecureStorage`), scrub sạch token khỏi `localStorage`. CORS whitelist nghiêm ngặt trong `SecurityConfig`, không chấp nhận `*` hoặc `https://*.vercel.app`. |
| `NFR-02` | **Phân quyền & Chống IDOR** | Kết hợp URL filter (`SecurityConfig`) + `@PreAuthorize` trên Controller + kiểm tra quyền sở hữu tài nguyên trong từng Service (`requireResidentApartmentAccess`, `enforceReadAccess`, `requireActiveMembership`). Tài liệu nhạy cảm (hợp đồng, giấy tờ CCCD, tài liệu nội quy, file chat) lưu ở `private-uploads/` và trả về qua API có xác thực. |
| `NFR-03` | **Chống spam & Brute-force** | 3 Rate Limiter sliding-window trong bộ nhớ (`PasswordResetRateLimiter`: 3 req/5 phút; `AiChatRateLimiter`: 20 req/60s; `ChatRateLimiter`: 20 tin/15s + chặn gửi lặp 3 lần/12s). Có cơ chế tự dọn dẹp bộ nhớ theo ngưỡng kích thước. |
| `NFR-04` | **Toàn vẹn dữ liệu & Giao dịch** | Sử dụng `@Transactional` ở tầng Service, pessimistic lock (`findByIdForUpdate` / `PESSIMISTIC_WRITE`) tại `createPayment`, `confirmPayment`, `assignTechnician`, `returnTask`, `createInvoice`...; partial unique index trên PostgreSQL cho `apartments` (soft delete), `vehicles` (ACTIVE), `complaint_assignments` (`is_current`). |
| `NFR-05` | **Hiệu năng & Tối ưu mạng** | Frontend React chia trang, debounce tìm kiếm (`useDebounce` 350ms), timeout Axios 60s, deduplicate `refreshAuthSession()` tránh bão gọi `/refresh`, `beforeConnect` STOMP làm mới JWT trước khi mở socket. Index tổng hợp trên các cột lọc thường xuyên (`status`, `due_date`, `billing_year`, `billing_month`, `(room_id, id DESC)`). |
| `NFR-06` | **Khả năng mở rộng & Bảo trì** | Kiến trúc phân lớp rõ ràng (`Controller → Service → Repository → Entity`), event-driven decoupling cho đồng bộ Google Sheets (`SyncChangeEvent`), trừu tượng hóa `StorageProvider` (Local vs Cloudinary) và `frontend/src/platform/*` (tách riêng Web vs Native). |
| `NFR-07` | **Khả năng sẵn sàng & Xử lý lỗi** | Endpoint `GET /api/health` phục vụ health check Render/Docker; `ErrorBoundary` bọc toàn ứng dụng React; `NetworkStatusBanner` cảnh báo mất mạng real-time; cơ chế fallback khi Gemini AI hoặc WebSocket STOMP gián đoạn tạm thời. |
| `NFR-08` | **Khả năng sử dụng & Responsive** | Thiết kế Ocean Design System thống nhất (`#007d9c`), hỗ trợ đủ Loading/Empty/Error state, Desktop Sidebar + Tablet Drawer + Mobile Bottom Navigation (`NativeBottomNav`) kèm safe-area & biến bàn phím `--hh-keyboard-height`. |
| `NFR-09` | **Tương thích trình duyệt & Android** | Web build target chuẩn ES/Vite cho trình duyệt hiện đại (Chrome, Edge, Safari, Firefox) + PWA (`manifest.webmanifest`). Android hỗ trợ từ Android 7.0 (`minSdkVersion 24`) đến Android 16 (`targetSdkVersion 36`), `allowBackup=false`, `usesCleartextTraffic=false` ở bản release. |
| `NFR-10` | **Sao lưu & Phục hồi dữ liệu** | Hỗ trợ quy trình vận hành & backup tài liệu hóa tại `docs/HOMEHUB_OPERATIONS_AND_BACKUP_RUNBOOK.md`, đồng bộ dự phòng bảng tính ra Google Sheets 20 module, tách biệt seed demo khỏi profile `prod`/`production`/`render`. |
