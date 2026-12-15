# 06. PHÂN TÍCH NGHIỆP VỤ CHI TIẾT TỪNG MODULE (22 MODULE ĐỘC LẬP)

Tài liệu phân tích riêng rẽ toàn bộ **22 module thực tế** đang tồn tại trong mã nguồn HomeHub theo đúng chuẩn 12 mục, **không gộp các module có nghiệp vụ khác nhau**.

---

## Module 1: Xác thực & Quản lý Phiên (`Authentication & Session`)
1. **Mục đích:** Đăng nhập, tự đăng ký tài khoản cư dân, quên/đặt lại/đổi mật khẩu, phát hành và xoay vòng JWT Access/Refresh Token đa nền tảng (Web Cookie & Android SecureStorage).
2. **Actor:** Guest, Mọi User đã đăng nhập (`AUTH`).
3. **Chức năng:** Login, Register, Forgot Password, Reset Password, Refresh Token, Logout, Change Password, Get Current Profile (`/me`).
4. **Dữ liệu đầu vào:** `LoginRequest`, `RegisterRequest`, `ForgotPasswordRequest`, `ResetPasswordRequest`, `ChangePasswordRequest`, `RefreshTokenRequest` / cookie `bc_refresh_token`, header `X-Client-Platform`.
5. **Dữ liệu đầu ra:** `AuthResponse` (`accessToken`, `expiresIn`, `refreshToken` cho native, `user`), HTTP `Set-Cookie`.
6. **Quy trình nghiệp vụ:** Xác thực BCrypt → kiểm tra `UserStatus != LOCKED` → tạo `RefreshToken` DB + JWT Access/Refresh → lưu cookie hoặc trả body (native) → xoay vòng mỗi lần `/refresh` → thu hồi toàn bộ khi đổi/reset mật khẩu.
7. **Quy tắc nghiệp vụ:** `BR-037`, `BR-039`, `BR-040`, `BR-042`.
8. **Quan hệ module khác:** Liên kết `Resident` khi tự đăng ký; cập nhật thành viên chat qua `User`; cung cấp `CustomUserDetails` cho mọi module và WebSocket.
9. **API liên quan:** `AuthController` (`/api/auth/login`, `/register`, `/forgot-password`, `/reset-password`, `/refresh`, `/logout`, `/change-password`, `/me`).
10. **Entity & Bảng DB:** `users`, `roles`, `user_roles`, `refresh_tokens`, `password_reset_tokens`, `residents`.
11. **Quyền truy cập:** Public cho login/register/forgot/reset/refresh/logout; Authenticated cho change-password và `/me`.
12. **Trạng thái hoàn thiện:** **[Đã triển khai & kiểm chứng]** trên test cục bộ (`AuthIntegrationTest`, Playwright E2E). Gửi email SMTP thực tế phụ thuộc biến `MAIL_*` nên thuộc nhóm **[Đã triển khai – chưa kiểm chứng live]**; `authApi.me()` chưa được trang FE nào chủ động gọi ngoài `AuthContext`.

---

## Module 2: Quản lý Người dùng, Vai trò & Cấu hình Hệ thống (`User, Role, Settings & Audit`)
1. **Mục đích:** Quản trị danh sách tài khoản nhân sự/cư dân, khóa/mở khóa, phân vai trò, cấp reset password, cấu hình tham số tòa nhà và tra cứu nhật ký hoạt động.
2. **Actor:** `ADMIN` (chủ yếu), `MANAGER`/`ACCOUNTANT` (xem kỹ thuật viên / xem settings), `AUTH` (xem `/settings/public`).
3. **Chức năng:** Tìm kiếm/tạo/sửa user, đổi status, gán role, phát hành reset link, liệt kê kỹ thuật viên, xem/sửa `SystemSetting`, tra cứu `ActivityLog`.
4. **Dữ liệu đầu vào:** `CreateUserRequest`, `UpdateUserRequest`, `UpdateStatusRequest`, `AssignRolesRequest`, `UpdateSettingRequest`, filter `ActivityLog`.
5. **Dữ liệu đầu ra:** `UserResponse`, `RoleResponse`, `SystemSettingDto`, `ActivityLogResponse`.
6. **Quy trình nghiệp vụ:** Tạo user → gán `UserRole` → đồng bộ `Resident` (nếu có `RESIDENT`) và đồng bộ `ChatMember`; ghi `ActivityLog` ở mọi thao tác trọng yếu.
7. **Quy tắc nghiệp vụ:** `BR-037`–`BR-041`, `BR-085`.
8. **Quan hệ module khác:** Tất cả module nghiệp vụ đều gọi `ActivityLogService.log(...)`; `FinanceService`, `ContractService`, `FileStorageService` đọc `SettingService`.
9. **API liên quan:** `UserController` (`/api/users*`, `/api/roles`, `/api/activity-logs`, `/api/settings*`).
10. **Entity & Bảng DB:** `users`, `roles`, `user_roles`, `system_settings`, `activity_logs`, `residents`.
11. **Quyền truy cập:** Toàn quyền quản trị `ADMIN`; `/users/technicians` mở thêm `MANAGER`; `/settings` đọc mở thêm `MANAGER`/`ACCOUNTANT`; `/settings/public` mở cho mọi user.
12. **Trạng thái hoàn thiện:** **[Đã triển khai & kiểm chứng]**. Lưu ý nhỏ: `GET /api/roles` chưa gọi ở UI và `PATCH /api/users/{id}/status` thiếu `@Valid`.

---

## Module 3: Dashboard & Báo cáo Tài chính (`Dashboard & Financial Reports`)
1. **Mục đích:** Tổng hợp KPI vận hành theo đúng vai trò (`ADMIN`/`MANAGER`, `ACCOUNTANT`, `TECHNICIAN`, `RESIDENT`) và báo cáo tài chính/xuất CSV/Excel.
2. **Actor:** Tất cả 5 vai trò.
3. **Chức năng:** Dashboard theo 4 nhóm vai trò, báo cáo tài chính theo tháng/năm, xuất danh sách hóa đơn `.csv` và `.xlsx`.
4. **Dữ liệu đầu vào:** `year`, `month` (tùy chọn).
5. **Dữ liệu đầu ra:** `AdminDashboardDto`, `AccountantDashboardDto`, `TechnicianDashboardDto`, `ResidentDashboardDto`, binary CSV/XLSX.
6. **Quy trình nghiệp vụ:** Tổng hợp count & sum từ `ApartmentRepository`, `InvoiceRepository`, `PaymentRepository`, `ComplaintRepository`, `ResidencyRequestRepository`, `UtilityMeterReadingRepository`, `MaintenanceScheduleRepository`.
7. **Quy tắc nghiệp vụ:** Chỉ thống kê số liệu thuộc phạm vi vai trò; cư dân chỉ tổng hợp từ căn hộ của mình.
8. **Quan hệ module khác:** Phụ thuộc dữ liệu từ Building, Finance, Complaint, Maintenance, Residency, Utility.
9. **API liên quan:** `DashboardReportController` (`/api/dashboard/*`, `/api/reports/financial`, `/api/reports/invoices/export`, `/api/reports/invoices/export-xlsx`).
10. **Entity & Bảng DB:** Đọc tổng hợp từ `apartments`, `residents`, `invoices`, `payments`, `complaints`, `complaint_assignments`, `residency_requests`, `utility_meter_readings`, `maintenance_schedules`.
11. **Quyền truy cập:** `/dashboard/admin` (`ADMIN`,`MANAGER`), `/dashboard/accountant` (`ADMIN`,`ACCOUNTANT`), `/dashboard/technician` (`TECHNICIAN`), `/dashboard/resident` (`RESIDENT`), `/reports/*` (`ADMIN`,`MANAGER`,`ACCOUNTANT`).
12. **Trạng thái hoàn thiện:** **[Đã triển khai & kiểm chứng]**.

---

## Module 4: Quản lý Tòa nhà & Tầng (`Building & Floor Management`)
1. **Mục đích:** Thiết lập cấu trúc vật lý chung cư gồm các tòa nhà và các tầng lầu.
2. **Actor:** `ADMIN`, `MANAGER` (CRUD), `ACCOUNTANT` (xem tầng), `ALL AUTH` (xem tòa nhà).
3. **Chức năng:** Danh sách tòa nhà, tạo/sửa/xóa tòa nhà, danh sách tầng theo tòa, tạo/sửa/xóa tầng, xem căn hộ thuộc tầng.
4. **Dữ liệu đầu vào:** `BuildingRequest`, `FloorRequest`.
5. **Dữ liệu đầu ra:** `BuildingResponse`, `FloorResponse`, `ApartmentResponse`.
6. **Quy trình nghiệp vụ:** Tạo tòa → tạo tầng (`floorNumber >= 1`) → xóa chỉ khi không còn dữ liệu con ràng buộc → đồng bộ phòng chat tòa/tầng.
7. **Quy tắc nghiệp vụ:** `BR-001`–`BR-004`.
8. **Quan hệ module khác:** Cha của `Apartment`, `BuildingAsset`, `ChatRoom`; đồng bộ Google Sheets `BUILDINGS`, `FLOORS`.
9. **API liên quan:** `BuildingController` (`/api/buildings*`, `/api/floors*`).
10. **Entity & Bảng DB:** `buildings`, `floors`.
11. **Quyền truy cập:** Tạo/Sửa/Xóa: `ADMIN`, `MANAGER`; Xem tầng: `ADMIN`, `MANAGER`, `ACCOUNTANT`; Xem tòa: `authenticated()`.
12. **Trạng thái hoàn thiện:** **[Đã triển khai & kiểm chứng]**.

---

## Module 5: Quản lý Căn hộ (`Apartment Management`)
1. **Mục đích:** Quản lý thông tin đơn vị căn hộ, diện tích, số phòng, trạng thái sử dụng và tra cứu vị trí.
2. **Actor:** `ADMIN`, `MANAGER` (CRUD), `ACCOUNTANT` (xem), `RESIDENT` (xem căn hộ mình & tra cứu khi đăng ký cư trú).
3. **Chức năng:** Phân trang/lọc căn hộ, tạo/sửa/xóa mềm căn hộ, xem chi tiết kèm cư dân/chủ hộ, `/my`, `/directory`, `/lookup`, `/lookup-by-location`.
4. **Dữ liệu đầu vào:** `ApartmentRequest` (`floorNumber`, `apartmentNumber`, `apartmentCode`, `area`, `roomCount`, `status`).
5. **Dữ liệu đầu ra:** `ApartmentResponse`, `ApartmentLookupDto`, `ApartmentDirectoryItemDto`.
6. **Quy trình nghiệp vụ:** Tự sinh `apartmentCode` nếu trống → kiểm tra duy nhất slot chưa xóa mềm → cho phép xóa mềm nếu không có cư trú/sở hữu active.
7. **Quy tắc nghiệp vụ:** `BR-007`–`BR-011`.
8. **Quan hệ module khác:** Liên kết trung tâm với hầu hết các module (Cư trú, Hợp đồng, Xe, Hóa đơn, Điện nước, Phản ánh, Chat).
9. **API liên quan:** `BuildingController` (`/api/apartments*`), `ResidencyController` (`/api/apartments/directory`, `/lookup*`).
10. **Entity & Bảng DB:** `apartments` (kế thừa/có `deleted_at`).
11. **Quyền truy cập:** CRUD `ADMIN`/`MANAGER`; Đọc `ADMIN`/`MANAGER`/`ACCOUNTANT`; Cư dân kiểm tra IDOR qua `requireResidentApartmentAccess`.
12. **Trạng thái hoàn thiện:** **[Đã triển khai & kiểm chứng]**.

---

## Module 6: Quản lý Cư dân & Quan hệ Cư trú / Sở hữu (`Resident & Residency Operations`)
1. **Mục đích:** Quản lý danh mục nhân khẩu `Resident` và vòng đời ở/sở hữu trực tiếp tại căn hộ (gán, chuyển căn, kết thúc cư trú, gia hạn thuê, kết thúc sở hữu, kích hoạt tài khoản).
2. **Actor:** `ADMIN`, `MANAGER`, `RESIDENT` (xem `/me` và căn hộ của mình `/me/apartments`).
3. **Chức năng:** CRUD Resident, Assign vào căn hộ, End Residency, Move Apartment, Renew Tenancy, End Ownership, Expire Overdue Tenancies, Send Activation.
4. **Dữ liệu đầu vào:** `ResidentRequest`, `AssignResidentRequest`, `EndResidencyRequest`, `MoveApartmentRequest`, `RenewTenancyRequest`, `EndOwnershipRequest`.
5. **Dữ liệu đầu ra:** `ResidentResponse`, `ResidencyItemDto`, `ApartmentOwnerDto`, `MyApartmentOverviewDto`.
6. **Quy trình nghiệp vụ:** Gán cư trú → chuyển căn hộ sang `OCCUPIED` → đồng bộ chat căn hộ/tầng → khi kết thúc hoặc chuyển đi thì đóng bản ghi cũ, tắt xe liên quan nếu hết cư trú, trả căn hộ về `EMPTY` nếu không còn ai.
7. **Quy tắc nghiệp vụ:** `BR-015`–`BR-018`, `BR-022`.
8. **Quan hệ module khác:** Kết nối `User`, `Apartment`, `Vehicle`, `ChatRoom`, `Contract`, `GoogleSheets` (`RESIDENTS`, `APARTMENT_RELATIONSHIPS`).
9. **API liên quan:** `BuildingController` (`/api/residents*`), `ResidencyController` (`/api/residents/me/apartments`, `/residents/{id}/send-activation`, `/manager/tenancies/*`, `/manager/ownerships/*`).
10. **Entity & Bảng DB:** `residents`, `apartment_residents`, `apartment_owners`.
11. **Quyền truy cập:** Quản trị `ADMIN`, `MANAGER`; Cá nhân `RESIDENT` (chặn IDOR xem hồ sơ người khác).
12. **Trạng thái hoàn thiện:** **[Đã triển khai & kiểm chứng]**.

---

## Module 7: Xác thực Cư trú & Lời mời Thành viên (`Residency Verification & Invitations`)
1. **Mục đích:** Tiếp nhận, thẩm định hồ sơ đăng ký cư trú online kèm giấy tờ chứng minh; tiếp nhận hồ sơ tại quầy offline; và mời thành viên/người ở ghép vào căn hộ.
2. **Actor:** `RESIDENT`, `ADMIN`, `MANAGER`.
3. **Chức năng:** Nộp yêu cầu online, upload/download giấy tờ (`ResidencyDocument`), yêu cầu bổ sung, nộp lại, hủy, phê duyệt/từ chối, nhập hồ sơ offline, tạo/chấp nhận/hủy lời mời (`ResidentInvitation`).
4. **Dữ liệu đầu vào:** `CreateResidencyRequest`, `ResubmitResidencyRequest`, `OfflineResidencyRequest`, `RequestMoreInfoRequest`, `RejectResidencyRequest`, `CreateInvitationRequest`, `MultipartFile`.
5. **Dữ liệu đầu ra:** `ResidencyRequestResponse`, `ResidencyDocumentDto`, `InvitationResponse`.
6. **Quy trình nghiệp vụ:** Resident nộp yêu cầu + upload file → BQL thẩm định (`approve` / `request-more-info` / `reject`) → nếu `approve` tự sinh `ApartmentOwner`/`ApartmentResident` và đồng bộ chat; hoặc chủ hộ mời thành viên → người được mời bấm `accept`.
7. **Quy tắc nghiệp vụ:** `BR-017`, `BR-019`–`BR-021`.
8. **Quan hệ module khác:** Tạo/cập nhật dữ liệu cho Module 6 (`ApartmentOwner`, `ApartmentResident`), sử dụng `FileStorageService` (private storage), `NotificationService`.
9. **API liên quan:** `ResidencyController` (`/api/residency-requests*`, `/api/residency-documents/*`, `/api/residents/me/invitations*`, `/api/manager/residency-requests*`).
10. **Entity & Bảng DB:** `residency_requests`, `residency_documents`, `resident_invitations`.
11. **Quyền truy cập:** Thẩm định & Offline: `ADMIN`/`MANAGER`; Gửi/Bổ sung/Hủy yêu cầu & Accept mời: `RESIDENT`; Tạo/Hủy mời & Tải tài liệu: `ADMIN`/`MANAGER`/`RESIDENT` (kèm IDOR check).
12. **Trạng thái hoàn thiện:** **[Đã triển khai & kiểm chứng]**.

---

## Module 8: Quản lý Hợp đồng Căn hộ (`Apartment Contract Management`)
1. **Mục đích:** Quản lý vòng đời hợp đồng mua bán, cho thuê và dịch vụ căn hộ, lưu bản scan/PDF bảo mật, xác minh tạo quyền sở hữu/cư trú và cảnh báo hết hạn.
2. **Actor:** `ADMIN`, `MANAGER`, `RESIDENT` (xem hợp đồng liên quan & upload/tải tài liệu của mình — lưu ý Controller `/document` POST giới hạn `ADMIN`/`MANAGER`, `RESIDENT` tải về qua `/document/download`).
3. **Chức năng:** CRUD hợp đồng (`DRAFT`/`PENDING`), upload/download file hợp đồng, xác minh (`verify`), yêu cầu bổ sung, từ chối, gia hạn (`extend`), chấm dứt (`terminate`), bảng tổng hợp cảnh báo (`alerts-summary`).
4. **Dữ liệu đầu vào:** `SaveContractRequest`, `VerifyContractRequest`, `ExtendContractRequest`, `ReasonRequest`, file PDF/ảnh.
5. **Dữ liệu đầu ra:** `ContractResponse` (kèm `ContractHistoryDto`), `ContractAlertSummaryDto`, binary file.
6. **Quy trình nghiệp vụ:** Soạn/nhập hợp đồng → đính kèm file → BQL xác minh (`ACTIVE`) tự liên kết `ApartmentOwner`/`ApartmentResident` → theo dõi hết hạn tự động qua cron `runContractExpiryAndAlertSweep` → gia hạn hoặc chấm dứt (đóng cư trú & tắt xe).
7. **Quy tắc nghiệp vụ:** `BR-029`–`BR-034`.
8. **Quan hệ module khác:** Tự động cập nhật `ApartmentOwner`, `ApartmentResident`, `Apartment`, `Vehicle`, `Notification`, `GoogleSheets` (`CONTRACTS`).
9. **API liên quan:** `ContractController` (`/api/contracts*`).
10. **Entity & Bảng DB:** `apartment_contracts`, `contract_histories`.
11. **Quyền truy cập:** Toàn quyền quản lý `ADMIN`, `MANAGER`; `RESIDENT` chỉ gọi `/my`, `/{id}`, `/{id}/document/download` nếu là `signerResident` hoặc `ApartmentOwner` active.
12. **Trạng thái hoàn thiện:** **[Đã triển khai & kiểm chứng]** (`contracts-invoices-sheets.spec.mjs`, `ContractServiceTest`). *Lưu ý nhỏ:* Frontend `ContractsPage residentMode` có nút gọi upload document nhưng Backend `POST /api/contracts/{id}/document` chỉ mở `@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")`.

---

## Module 9: Quản lý Phương tiện (`Vehicle Management`)
1. **Mục đích:** Quản lý xe máy, ô tô và phương tiện khác đăng ký tại các căn hộ để kiểm soát ra vào và tính phí gửi xe hàng tháng.
2. **Actor:** `ADMIN`, `MANAGER`, `ACCOUNTANT` (xem danh sách), `RESIDENT` (quản lý xe căn hộ mình).
3. **Chức năng:** Lọc/tìm kiếm xe, xem `/my`, đăng ký xe mới, sửa thông tin, ngừng hoạt động xe (`DELETE`).
4. **Dữ liệu đầu vào:** `VehicleRequest` (`apartmentId`, `vehicleType`, `licensePlate`, `brand`, `model`, `color`).
5. **Dữ liệu đầu ra:** `VehicleResponse`.
6. **Quy trình nghiệp vụ:** Kiểm tra quyền căn hộ (nếu `RESIDENT`) + kiểm tra trùng biển số active → lưu `Vehicle` (`ACTIVE`) → phát sự kiện đồng bộ Sheets → khi xóa chuyển `VehicleStatus.INACTIVE`.
7. **Quy tắc nghiệp vụ:** `BR-023`.
8. **Quan hệ module khác:** Đầu vào tính phí `PER_VEHICLE` trong `FinanceService`; bị tự động vô hiệu hóa khi `ContractService`/`ResidencyVerificationService` chấm dứt cư trú; đồng bộ `VEHICLES`.
9. **API liên quan:** `VehicleController` (`/api/vehicles*`).
10. **Entity & Bảng DB:** `vehicles`.
11. **Quyền truy cập:** Xem toàn bộ: `ADMIN`, `MANAGER`, `ACCOUNTANT`; Thêm/Sửa/Xóa: `ADMIN`, `MANAGER`, `RESIDENT` (IDOR check căn hộ).
12. **Trạng thái hoàn thiện:** **[Đã triển khai & kiểm chứng]**.

---

## Module 10: Quản lý Loại phí (`Fee Type Management`)
1. **Mục đích:** Định nghĩa các đầu mục phí, đơn vị tính, đơn giá mặc định và phương pháp tính (`FIXED`, `PER_SQM`, `PER_VEHICLE`, `USAGE`).
2. **Actor:** `ADMIN`, `ACCOUNTANT` (tạo/sửa); `MANAGER`, `RESIDENT` (chỉ đọc).
3. **Chức năng:** Liệt kê danh mục phí (tất cả hoặc `onlyActive`), tạo mới, cập nhật đơn giá/trạng thái active.
4. **Dữ liệu đầu vào:** `FeeTypeRequest`.
5. **Dữ liệu đầu ra:** `FeeTypeResponse`.
6. **Quy trình nghiệp vụ:** Khai báo loại phí chuẩn cho toàn tòa nhà (Service/Parking/Utility/Other) → đồng bộ Google Sheets (`FEE_TYPES`) → làm mẫu khi sinh hóa đơn hàng loạt.
7. **Quy tắc nghiệp vụ:** `BR-044`.
8. **Quan hệ module khác:** Được tham chiếu bởi `InvoiceItem`; đồng bộ Google Sheets `FEE_TYPES`.
9. **API liên quan:** `FinanceController` (`/api/fees`, `/api/fees/{id}`).
10. **Entity & Bảng DB:** `fee_types`.
11. **Quyền truy cập:** Đọc `ADMIN`, `MANAGER`, `ACCOUNTANT`, `RESIDENT`; Tạo/Sửa chỉ `ADMIN`, `ACCOUNTANT`.
12. **Trạng thái hoàn thiện:** **[Đã triển khai & kiểm chứng]**.

---

## Module 11: Quản lý Kỳ ghi, Biểu giá & Chỉ số Công tơ Điện/Nước + AI OCR (`Utility Metering & Tariffs`)
1. **Mục đích:** Quản lý kỳ ghi chỉ số hàng tháng (`UtilityBillingPeriod`), biểu giá cố định/bậc thang (`UtilityTariff`, `UtilityTariffTier`, `UtilityTariffHistory`), nhập/quét ảnh AI OCR và xác nhận chỉ số công tơ điện/nước (`UtilityMeterReading`).
2. **Actor:** `ADMIN`, `ACCOUNTANT`, `MANAGER`, `TECHNICIAN`, `RESIDENT`.
3. **Chức năng:** Tổng quan kỳ ghi, lập/khóa kỳ, CRUD biểu giá & xem lịch sử sửa giá, nhập chỉ số hàng loạt, AI Vision quét ảnh đồng hồ (`ai-scan`), kỹ thuật viên xem task & nộp số, kế toán xác nhận & tính tiền bậc thang, xuất báo cáo 6 tháng & Excel `.xlsx`, cư dân xem chỉ số của mình.
4. **Dữ liệu đầu vào:** `BillingPeriodRequest`, `TariffRequest`, `BatchMeterReadingRequest`, `TechnicianReadingRequest`, `ConfirmReadingRequest`, ảnh đồng hồ (`MultipartFile`).
5. **Dữ liệu đầu ra:** `UtilityOverviewDto`, `BillingPeriodResponse`, `TariffResponse`, `MeterReadingRowDto`, `AiMeterScanResponse`, `UtilityReportDto`, file `.xlsx`.
6. **Quy trình nghiệp vụ:** Tự sinh/thiết lập kỳ `OPEN` → tạo hàng chờ `NOT_RECORDED` → KTV chụp ảnh (`ai-scan`) & nộp (`technician-submit`) → Kế toán kiểm tra & `confirm` (tính bậc thang + VAT + phụ thu) → chờ xuất hóa đơn (`BILLED`). Cron tự tạo kỳ ngày 1, nhắc hạn & khóa khi tới `lockAt`.
7. **Quy tắc nghiệp vụ:** `BR-045`–`BR-047`.
8. **Quan hệ module khác:** Gọi `UtilityMeterAiService` (Gemini Vision); cấp dữ liệu `CONFIRMED` cho `FinanceService` xuất hóa đơn; đồng bộ `UTILITY_TARIFFS` và `UTILITY_METER_READINGS`.
9. **API liên quan:** `UtilityMeterController` (`/api/utility-readings/*`).
10. **Entity & Bảng DB:** `utility_billing_periods`, `utility_meter_readings`, `utility_tariffs`, `utility_tariff_tiers`, `utility_tariff_histories`.
11. **Quyền truy cập:** Chi tiết phân tầng Controller + Service theo từng vai trò (lưu ý `POST /periods` & `PATCH .../lock` hiện giới hạn `ADMIN`/`MANAGER` ở `@PreAuthorize`).
12. **Trạng thái hoàn thiện:** **[Đã triển khai & kiểm chứng]** (`utility-ai-billing.spec.mjs`). Kết nối Gemini Vision thật thuộc **[Đã triển khai – chưa kiểm chứng live]** (dùng mock/fallback trong test).

---

## Module 12: Quản lý Hóa đơn & Xuất Ấn phẩm (`Invoice Management & Document Export`)
1. **Mục đích:** Tạo, phát hành hàng loạt (theo `FeeType` hoặc từ chỉ số điện nước), cập nhật, hủy, đánh dấu quá hạn và xuất bản in PDF/PNG cho hóa đơn chung cư.
2. **Actor:** `ADMIN`, `ACCOUNTANT`, `MANAGER` (xem & tải), `RESIDENT` (xem & tải hóa đơn căn hộ mình).
3. **Chức năng:** Tìm kiếm/lọc hóa đơn, xem `/my`, xem chi tiết kèm `InvoiceItem` & `Payment`, tạo đơn lẻ, sinh hàng loạt (`generate-batch`), sinh từ điện nước (`generate-invoices`), sửa hóa đơn chưa thu tiền, hủy hóa đơn, quét quá hạn (`mark-overdue`), tải PDF (`OpenPDF`) & PNG (`PDFBox`).
4. **Dữ liệu đầu vào:** `CreateInvoiceRequest`, `UpdateInvoiceRequest`, `CancelInvoiceRequest`, `GenerateBatchInvoiceRequest`, `GenerateUtilityInvoicesRequest`.
5. **Dữ liệu đầu ra:** `InvoiceResponse`, `BatchInvoiceResultDto`, `byte[]` PDF/PNG.
6. **Quy trình nghiệp vụ:** Tổng hợp các dòng phí → lưu hóa đơn `UNPAID` + đánh dấu `UtilityMeterReading = BILLED` → thông báo cư dân → theo dõi `dueDate` chuyển `OVERDUE` lúc 00:15 hàng ngày.
7. **Quy tắc nghiệp vụ:** `BR-044`, `BR-048`–`BR-050`.
8. **Quan hệ module khác:** Nhận dữ liệu từ `Apartment`, `FeeType`, `Vehicle`, `UtilityMeterReading`; cung cấp công nợ cho `Payment`; đồng bộ `INVOICES`, `INVOICE_ITEMS`.
9. **API liên quan:** `FinanceController` (`/api/invoices*`), `DashboardReportController` (`/api/invoices/{id}/pdf`, `/api/invoices/{id}/png`), `UtilityMeterController` (`/api/utility-readings/generate-invoices`).
10. **Entity & Bảng DB:** `invoices`, `invoice_items`.
11. **Quyền truy cập:** Tạo/Sửa/Hủy/Sinh hàng loạt/Mark-overdue: `ADMIN`, `ACCOUNTANT`; Đọc/Tải PDF-PNG: `ADMIN`, `MANAGER`, `ACCOUNTANT`, `RESIDENT` (IDOR check).
12. **Trạng thái hoàn thiện:** **[Đã triển khai & kiểm chứng]**.

---

## Module 13: Quản lý Thanh toán & Tài khoản Thu hộ (`Payment & Bank Accounts`)
1. **Mục đích:** Ghi nhận giao dịch thanh toán tiền mặt/chuyển khoản, xác thực chứng từ chuyển khoản của cư dân, cập nhật công nợ hóa đơn, xuất biên lai PDF và cấu hình tài khoản ngân hàng tạo VietQR.
2. **Actor:** `ADMIN`, `ACCOUNTANT`, `MANAGER` (xem giao dịch & tài khoản ngân hàng), `RESIDENT` (gửi chứng từ chuyển khoản, xem TK ngân hàng, tải biên lai PDF).
3. **Chức năng:** Danh sách giao dịch, tạo thanh toán (có `autoConfirm` cho kế toán/admin), xác nhận/từ chối giao dịch, xuất phiếu thu PDF, CRUD `PaymentAccount`.
4. **Dữ liệu đầu vào:** `CreatePaymentRequest`, `RejectPaymentRequest`, `PaymentAccountRequest`.
5. **Dữ liệu đầu ra:** `PaymentResponse`, `PaymentAccountDto`, `byte[]` PDF receipt.
6. **Quy trình nghiệp vụ:** Khóa hóa đơn → kiểm tra rule trả góp & số dư khả dụng (trừ phần đang `PENDING`) + kiểm tra trùng mã giao dịch → tạo `Payment` `PENDING` → thông báo Kế toán → Kế toán `confirm` (cộng `paidAmount`, chuyển hóa đơn `PAID`/`PARTIALLY_PAID`) hoặc `reject` → phát sync `PAYMENTS` & `INVOICES`.
7. **Quy tắc nghiệp vụ:** `BR-051`–`BR-054`.
8. **Quan hệ module khác:** Trực tiếp cập nhật `Invoice`; đọc `SystemSetting` (`ALLOW_PARTIAL_PAYMENT`); đồng bộ `PAYMENTS`.
9. **API liên quan:** `FinanceController` (`/api/payments*`, `/api/payment-accounts*`), `DashboardReportController` (`/api/payments/{id}/receipt/pdf`).
10. **Entity & Bảng DB:** `payments`, `payment_accounts`.
11. **Quyền truy cập:** Duyệt/Từ chối/CRUD Bank Account: `ADMIN`, `ACCOUNTANT`; Tạo thanh toán & tải biên lai: `ADMIN`, `ACCOUNTANT`, `RESIDENT` (ràng buộc `BANK_TRANSFER` & IDOR căn hộ).
12. **Trạng thái hoàn thiện:** **[Đã triển khai & kiểm chứng]**.

---

## Module 14: Quản lý Phản ánh & Phân công Kỹ thuật (`Complaint & Assignment Workflow`)
1. **Mục đích:** Tiếp nhận phản ánh sự cố từ cư dân, xác nhận/từ chối, điều phối kỹ thuật viên, theo dõi SLA, cập nhật tiến độ sửa chữa, nghiệm thu đóng/mở lại, bình luận và đánh giá sao.
2. **Actor:** `RESIDENT`, `MANAGER`, `ADMIN`, `TECHNICIAN`.
3. **Chức năng:** Danh mục phản ánh, tạo mới, tìm kiếm/chi tiết, confirm/reject, phân công/chuyển người (`assign`), nhận việc/trả việc (`accept`/`return`), cập nhật trạng thái sửa (`IN_PROGRESS`/`WAITING_RESIDENT`/`RESOLVED`), close/reopen, bình luận, thêm ảnh, đánh giá 1–5 sao.
4. **Dữ liệu đầu vào:** `CreateComplaintRequest`, `ConfirmComplaintRequest`, `RejectComplaintRequest`, `AssignTechnicianRequest`, `UpdateComplaintStatusRequest`, `ReopenComplaintRequest`, `CreateCommentRequest`, `CreateRatingRequest`.
5. **Dữ liệu đầu ra:** `ComplaintResponse`, `AssignmentDto`, `CommentDto`, `RatingDto`, `CategoryResponse`.
6. **Quy trình nghiệp vụ:** `PENDING` → `CONFIRMED` → `ASSIGNED` → `IN_PROGRESS` (hoặc `WAITING_RESIDENT`) → `RESOLVED` → `CLOSED` (hoặc `REOPEN` → `IN_PROGRESS`), ghi nhận đầy đủ `ComplaintStatusHistory` và ảnh `BEFORE`/`AFTER_FIX`.
7. **Quy tắc nghiệp vụ:** `BR-064`–`BR-068`.
8. **Quan hệ module khác:** Cung cấp dữ liệu cho `HomeHubAiService` & `AiComplaintAssistantService`; nhắc SLA qua `ScheduledOperationsService`; đồng bộ `COMPLAINTS`, `TECHNICIAN_TASKS`.
9. **API liên quan:** `ComplaintController` (`/api/complaint-categories`, `/api/complaints*`, `/api/complaint-assignments*`, `/api/complaint-comments`, `/api/complaint-ratings`).
10. **Entity & Bảng DB:** `complaints`, `complaint_categories`, `complaint_attachments`, `complaint_assignments`, `complaint_comments`, `complaint_status_histories`, `complaint_ratings`.
11. **Quyền truy cập:** Theo từng hành động cụ thể ở Controller + `enforceReadAccess` trong `ComplaintService`.
12. **Trạng thái hoàn thiện:** **[Đã triển khai & kiểm chứng]**. *Lưu ý nhỏ:* `POST /api/complaints/{id}/attachments` có API riêng nhưng UI chủ yếu gửi ảnh kèm lúc `create`/`updateStatus`.

---

## Module 15: Trợ lý AI Tạo Phản ánh cho Cư dân (`AI Complaint Assistant`)
1. **Mục đích:** Giúp cư dân mô tả sự cố bằng ngôn ngữ tự nhiên; AI trò chuyện gạn lọc thông tin còn thiếu, nhận diện tình huống khẩn cấp, đề xuất danh mục/mức độ ưu tiên và tạo bản nháp phản ánh để cư dân xác nhận gửi 1 chạm.
2. **Actor:** `RESIDENT`, `GeminiLlmClient`.
3. **Chức năng:** Kiểm tra trạng thái AI (`status`), hội thoại từng lượt với nháp động (`chat`), xác nhận tạo phản ánh idempotent (`confirm`).
4. **Dữ liệu đầu vào:** `ChatRequest` (`conversationId`, `message`, `history`, `currentDraft`), `ConfirmAiComplaintRequest` (`clientRequestId`, thông tin phản ánh & ảnh).
5. **Dữ liệu đầu ra:** `StatusResponse`, `ChatResponse` (reply, updatedDraft, missingFields, safetyAlert), `ComplaintResponse`.
6. **Quy trình nghiệp vụ:** Cư dân nhắn tin → `AiComplaintAssistantService` kiểm tra an toàn khẩn cấp & gọi Gemini → trả nháp hợp nhất không ghi đè trường người dùng đã sửa tay → cư dân kiểm tra & bấm gửi `confirm` (kiểm tra `clientRequestId` tránh tạo trùng).
7. **Quy tắc nghiệp vụ:** `BR-069`.
8. **Quan hệ module khác:** Ủy quyền tạo bản ghi vào `ComplaintService.createAiAssistedComplaint`; dùng `BuildingService` lấy danh sách căn hộ cư dân.
9. **API liên quan:** `AiComplaintController` (`/api/ai/complaints/status`, `/chat`, `/confirm`).
10. **Entity & Bảng DB:** Ghi vào `complaints` (các trường `ai_generated`, `ai_summary`, `ai_suggested_category_code`, `ai_client_request_id`) và các bảng con của `complaints`.
11. **Quyền truy cập:** Chỉ `RESIDENT`.
12. **Trạng thái hoàn thiện:** **[Đã triển khai & kiểm chứng]** ở test mock/E2E (`ai-complaint.spec.mjs`). Giao tiếp Gemini API thật là **[Đã triển khai – chưa kiểm chứng live]**.

---

## Module 16: Trợ lý AI Tổng quát & Phân tích Phản ánh (`HomeHub AI Assistant`)
1. **Mục đích:** Trợ lý Hỏi-Đáp thông minh dùng dữ liệu sống (live DB) phân quyền chặt theo vai trò người hỏi, và công cụ AI phân tích hồ sơ phản ánh cho Ban quản lý & Kỹ thuật viên.
2. **Actor:** `AUTH` (Hỏi-Đáp), `ADMIN`/`MANAGER`/`TECHNICIAN` (Phân tích phản ánh), `GeminiLlmClient`.
3. **Chức năng:** Kiểm tra trạng thái AI, hỏi đáp ngữ cảnh (`ask`), phân tích chi tiết phản ánh kèm gợi ý trả lời cư dân (`complaints/{id}/analyze`).
4. **Dữ liệu đầu vào:** `AssistantAskRequest` (`question`, `history`), `complaintId`.
5. **Dữ liệu đầu ra:** `AssistantStatusResponse`, `AssistantAskResponse`, `ComplaintAnalysisResponse` (summary, suggestedPriority, suggestedCategoryCode, resolutionSteps, residentReplyDraft).
6. **Quy trình nghiệp vụ:** Kiểm tra `AiChatRateLimiter` → tổng hợp `knowledgeContext` phù hợp đúng vai trò người gọi → gọi Gemini → trả lời kèm câu trả lời fallback nếu chưa có key/mạng.
7. **Quy tắc nghiệp vụ:** `BR-070`.
8. **Quan hệ module khác:** Đọc dữ liệu từ `BuildingService`, `FinanceService`, `UtilityMeterService`, `ComplaintService`, `NotificationService`, `ContractService`, `VehicleService`.
9. **API liên quan:** `HomeHubAiController` (`/api/ai/assistant/status`, `/ask`, `/complaints/{id}/analyze`).
10. **Entity & Bảng DB:** Không có bảng riêng; đọc tổng hợp từ các bảng nghiệp vụ.
11. **Quyền truy cập:** `/status`, `/ask`: mọi vai trò; `/complaints/{id}/analyze`: `ADMIN`, `MANAGER`, `TECHNICIAN` (KTV phải được gán cho phản ánh).
12. **Trạng thái hoàn thiện:** **[Đã triển khai & kiểm chứng]** với mock/fallback (`homehub-ai-assistant.spec.mjs`). Gọi Gemini live thuộc **[Đã triển khai – chưa kiểm chứng live]**.

---

## Module 17: Quản lý Tài sản & Bảo trì Phòng ngừa (`Preventive Maintenance & Assets`)
1. **Mục đích:** Quản lý thiết bị kỹ thuật chung cư, mã QR thiết bị, lịch bảo trì định kỳ theo tần suất ngày và lưu nhật ký kiểm tra/chi phí bảo trì.
2. **Actor:** `ADMIN`, `MANAGER`, `TECHNICIAN`.
3. **Chức năng:** CRUD tài sản (`BuildingAsset`), CRUD lịch bảo trì (`MaintenanceSchedule`), xem & ghi nhật ký (`MaintenanceLog`), hiển thị mã QR trên UI.
4. **Dữ liệu đầu vào:** `AssetRequest`, `ScheduleRequest`, `LogRequest`.
5. **Dữ liệu đầu ra:** `AssetResponse`, `ScheduleResponse`, `LogResponse`.
6. **Quy trình nghiệp vụ:** Khai báo tài sản → lập lịch chu kỳ `frequencyDays` & gán kỹ thuật viên → cron 07:30 nhắc lịch đến hạn trong 3 ngày → KTV/BQL ghi nhật ký hoàn thành, tự động đẩy `nextDueDate = performedDate + frequencyDays`.
7. **Quy tắc nghiệp vụ:** `BR-071`.
8. **Quan hệ module khác:** Gắn `Building`, `User` (technician), `NotificationService`, đồng bộ Google Sheets `BUILDING_ASSETS` và `MAINTENANCE`.
9. **API liên quan:** `MaintenanceController` (`/api/maintenance/assets*`, `/schedules*`, `/logs*`).
10. **Entity & Bảng DB:** `building_assets`, `maintenance_schedules`, `maintenance_logs`.
11. **Quyền truy cập:** Đọc & Ghi nhật ký: `ADMIN`, `MANAGER`, `TECHNICIAN`; Tạo/Sửa tài sản & lịch: `ADMIN`, `MANAGER`.
12. **Trạng thái hoàn thiện:** **[Đã triển khai & kiểm chứng]** (`operations.spec.mjs`).

---

## Module 18: Bảng tin Thông báo & Thông báo Cá nhân (`Announcements & Notifications`)
1. **Mục đích:** Phát hành bản tin tòa nhà từ BQL và quản lý hộp thông báo cá nhân (Realtime sự kiện thanh toán, hóa đơn, phản ánh, hợp đồng, cư trú, bảo trì).
2. **Actor:** `ADMIN`, `MANAGER` (đăng bản tin), `AUTH` (đọc thông báo & đánh dấu đã đọc).
3. **Chức năng:** Tạo & lọc bản tin theo đối tượng (`ALL_RESIDENTS`, `ROLE`, `APARTMENT`), xem danh sách thông báo cá nhân, đếm số chưa đọc (`/unread-count`), đánh dấu đã đọc 1 cái hoặc tất cả.
4. **Dữ liệu đầu vào:** `CreateAnnouncementRequest`, `notificationId`.
5. **Dữ liệu đầu ra:** `AnnouncementResponse`, `NotificationResponse`, `{ unreadCount }`.
6. **Quy trình nghiệp vụ:** Khi đăng bản tin hoặc khi các service phát sự kiện nghiệp vụ → tạo bản ghi `notifications` cho từng `User` liên quan → Frontend poll 30s & hiển thị badge chuông / Android Local Notification.
7. **Quy tắc nghiệp vụ:** `BR-078`.
8. **Quan hệ module khác:** Được gọi bởi hầu hết các Service (Auth/Contract/Finance/Complaint/Utility/Maintenance/Residency); đồng bộ `ANNOUNCEMENTS` lên Google Sheets.
9. **API liên quan:** `CommunicationController` (`/api/announcements*`, `/api/notifications*`).
10. **Entity & Bảng DB:** `announcements`, `notifications`.
11. **Quyền truy cập:** Tạo thông báo tòa nhà: `ADMIN`, `MANAGER`; Đọc/Đánh dấu đã đọc: `authenticated()` (kiểm tra đúng user & đối tượng nhận).
12. **Trạng thái hoàn thiện:** **[Đã triển khai & kiểm chứng]**. *(Lưu ý nhỏ: `GET /api/announcements/{id}` chưa gọi trên UI).*

---

## Module 19: Kho Tài liệu & Nội quy Tòa nhà (`Building Documents`)
1. **Mục đích:** Lưu trữ và phân phối tài liệu nội quy, hướng dẫn PCCC, biểu mẫu cư trú, quy định thi công theo trạng thái xuất bản.
2. **Actor:** `ADMIN`, `MANAGER` (Quản lý), `ACCOUNTANT`, `TECHNICIAN`, `RESIDENT` (Xem & Tải bản công khai).
3. **Chức năng:** Upload tài liệu kèm metadata/trạng thái `published`, lọc theo `category`, tải về trực tiếp (`Resource`), xóa tài liệu.
4. **Dữ liệu đầu vào:** Multipart `file` + `title`, `category`, `description`, `contentSummary`, `published`.
5. **Dữ liệu đầu ra:** `BuildingDocumentService.DocumentDto`, file `Resource`.
6. **Quy trình nghiệp vụ:** BQL upload file vào `private-uploads/residency` → user thường chỉ thấy bản `published=true` → tải file (Web tải/mở tab, Android mở qua `HomeHubDocument.openDocument` hoặc Share).
7. **Quy tắc nghiệp vụ:** `BR-079`, `BR-085`.
8. **Quan hệ module khác:** Dùng `FileStorageService` (vùng private).
9. **API liên quan:** `BuildingDocumentController` (`/api/documents`, `/api/documents/{id}/download`, `DELETE /api/documents/{id}`).
10. **Entity & Bảng DB:** `building_documents`.
11. **Quyền truy cập:** Quản lý: `ADMIN`, `MANAGER`; Xem & Tải bản đã xuất bản: `authenticated()`.
12. **Trạng thái hoàn thiện:** **[Đã triển khai & kiểm chứng]**.

---

## Module 20: Chat Thời gian thực (`Realtime Chat`)
1. **Mục đích:** Kênh trao đổi tức thời đa chiều trong chung cư gồm phòng tự động theo cơ cấu tổ chức, chat 1-1, nhóm tự tạo, kèm đính kèm file, ghim, trích dẫn, sửa/thu hồi/xóa, đọc tin nhắn và kiểm duyệt.
2. **Actor:** Mọi tài khoản đã đăng nhập (`AUTH`).
3. **Chức năng:** Quản lý danh sách phòng, tạo phòng Direct 1-1 / Custom Group, đổi tên/avatar nhóm, thêm/xóa/phân quyền (`OWNER`/`ADMIN`/`MEMBER`), cấm (`ban`)/bỏ cấm/hạn chế (`restrict`), chặn 1-1 (`block`), gửi/sửa/xóa/thu hồi/ghim tin nhắn, gửi đa file đính kèm, đánh dấu đã đọc/chưa đọc, tìm danh bạ, kết nối STOMP WebSocket.
4. **Dữ liệu đầu vào:** `CreateDirectRoomRequest`, `CreateCustomGroupRequest`, `UpdateRoomRequest`, `SendChatMessageRequest`, `EditChatMessageRequest`, `MultipartFile[]`, STOMP frames.
5. **Dữ liệu đầu ra:** `ChatRoomDto`, `ChatMessagePageDto`, `ChatMessageDto`, `ChatMemberDto`, `ChatPinnedMessageDto`, `ChatUserBlockDto`, `Resource` đính kèm, STOMP events.
6. **Quy trình nghiệp vụ:** Đồng bộ membership tự động qua `ChatMembershipSyncService` → client kết nối `/ws-chat` (JWT xác thực ở `CONNECT` và check quyền phòng ở `SUBSCRIBE`) → gửi tin qua STOMP `/app/chat/rooms/{id}/send` (hoặc REST fallback) qua `ChatRateLimiter` → broadcast tới `/topic/chat.room.{roomId}`.
7. **Quy tắc nghiệp vụ:** `BR-080`–`BR-083`.
8. **Quan hệ module khác:** Lắng nghe thay đổi từ `UserService`, `BuildingService`, `ResidencyVerificationService`, `ContractService`; dùng `FileStorageService` (`private-uploads/chat`).
9. **API liên quan:** `ChatController` (`/api/chat/*`) & `ChatWebSocketController` (`/ws-chat`, `/app/chat/*`).
10. **Entity & Bảng DB:** `chat_rooms`, `chat_members`, `chat_messages`, `chat_message_attachments`, `chat_message_reads`, `chat_pinned_messages`, `chat_user_blocks`.
11. **Quyền truy cập:** `authenticated()` + kiểm soát chặt thành viên phòng, `isBanned`, `isRestricted`, `memberRole`, `ChatUserBlock` ở cả REST và WebSocket Interceptor.
12. **Trạng thái hoàn thiện:** **[Đã triển khai & kiểm chứng]** (`ChatServiceIntegrationTest`).

---

## Module 21: Đồng bộ Google Sheets Hai chiều & Kiểm tra Tích hợp (`Google Sheets Sync & Integration Health`)
1. **Mục đích:** Đồng bộ dữ liệu hai chiều giữa DB HomeHub và Google Sheets cho **20 module nghiệp vụ** với hàng đợi bất đồng bộ, phát hiện/giải quyết xung đột và giám sát sức khỏe tích hợp.
2. **Actor:** `ADMIN` (cấu hình, test, ensure tabs, retry, resolve conflicts, xem health toàn hệ thống), `MANAGER` (13 module), `ACCOUNTANT` (7 module), `TECHNICIAN` (5 module).
3. **Chức năng:** Cấu hình Spreadsheet & chế độ sync, kiểm tra kết nối, inspect tabs, tạo thiếu tabs, đẩy sync theo module/hàng đợi, thử lại lỗi, import preview/apply, xem & xử lý conflict, xem sync logs; và endpoint kiểm tra sức khỏe tích hợp `/api/integrations/*`.
4. **Dữ liệu đầu vào:** `UpdateConfigRequest`, `TriggerSyncRequest`, `ImportPreviewRequest`, `ResolveConflictRequest`.
5. **Dữ liệu đầu ra:** `StatusOverviewDto`, `SpreadsheetInspectDto`, `ExportResultDto`, `ImportResultDto`, `ConflictDto`, `SyncLogDto`, health status map.
6. **Quy trình nghiệp vụ:** Các Service nghiệp vụ phát `SyncChangeEvent` → Listener đưa vào `google_sheets_sync_queue` → Worker/Thủ công đẩy sang Sheets (`GoogleSheetsExportService`), ẩn cột nhạy cảm → Người dùng có thể kéo ngược (`GoogleSheetsImportService`), nếu khác biệt song phương sinh `GoogleSheetsConflict` chờ `ADMIN` xử lý.
7. **Quy tắc nghiệp vụ:** `BR-084`.
8. **Quan hệ module khác:** Liên kết 20 module dữ liệu qua `GoogleSheetsMappingService` và `ApplicationEventPublisher`.
9. **API liên quan:** `GoogleSheetsSyncController` (`/api/integrations/google-sheets/*`), `IntegrationHealthController` (`/api/integrations/status`, `/test-all`).
10. **Entity & Bảng DB:** `google_sheets_config`, `google_sheets_entity_mappings`, `google_sheets_sync_queue`, `google_sheets_sync_logs`, `google_sheets_conflicts`.
11. **Quyền truy cập:** `RESIDENT` cấm hoàn toàn; Staff phân quyền theo danh sách module của vai trò; Config/Resolve/IntegrationHealth chỉ `ADMIN`.
12. **Trạng thái hoàn thiện:** Logic lõi & HTTP mock test **[Đã triển khai & kiểm chứng]** (`GoogleSheetsSyncServiceTest`, `contracts-invoices-sheets.spec.mjs`). Kết nối Google Sheets API thật qua Internet thuộc **[Đã triển khai – chưa kiểm chứng live]** (`GoogleSheetsLiveVerificationTest` bị skip khi không có credentials live). `IntegrationHealthController` chưa có trang UI Frontend gọi trực tiếp (**[Nối dây một phần]**).

---

## Module 22: Lưu trữ Tệp tin & Tầng Đa nền tảng Web/Android (`File Storage & Multi-Platform Shell`)
1. **Mục đích:** Quản lý lưu trữ ảnh công khai (`uploads/` hoặc Cloudinary) và tệp riêng tư (`private-uploads/`), đồng thời cung cấp lớp giao tiếp thống nhất trên Web/PWA và Android Capacitor (mở file `FileProvider`, Camera/Gallery, Keystore token, nút Back, bàn phím, kết nối mạng, thông báo, Deep Link).
2. **Actor:** Tất cả người dùng Web & Android; Hệ thống lưu trữ nội bộ / Cloudinary.
3. **Chức năng:** Upload ảnh chung (`/api/files/upload`), phân loại public vs private storage; trên Android: `HomeHubDocumentPlugin` (`openDocument`, `isPushConfigured`), `secureAuthStorage`, `mediaAdapter`, `fileAdapter`, `notificationAdapter`, `lifecycleAdapter`, `NativeBottomNav`, `NetworkStatusBanner`.
4. **Dữ liệu đầu vào:** `MultipartFile`, URI ảnh/file, sự kiện hệ điều hành Android (`backButton`, `keyboardWillShow`, `networkStatusChange`, `appUrlOpen`).
5. **Dữ liệu đầu ra:** `StoredFile` (URL, fileName, fileSize, storageProvider), file mở bằng app ngoài trên Android hoặc `Blob`/Tab mới trên Web.
6. **Quy trình nghiệp vụ:** Upload ảnh → kiểm tra kích thước (`MAX_UPLOAD_SIZE_MB`) & MIME/extension → lưu Cloudinary (nếu bật) hoặc đĩa cục bộ → với file nhạy cảm lưu `private-uploads` và chỉ trả `Resource` qua controller đã xác thực quyền. Trên Android, file PDF/ảnh tải qua Axios Bearer token được ghi ra `Cache`/`Documents/HomeHub` và mở qua `Intent.ACTION_VIEW` (`FileProvider`).
7. **Quy tắc nghiệp vụ:** `BR-085`.
8. **Quan hệ module khác:** Hỗ trợ mọi module có file/ảnh (Complaint, Utility AI, Residency, Contract, Document, Chat, Invoice Export) và toàn bộ Frontend (`AuthContext`, `PortalLayout`).
9. **API liên quan:** `FileUploadController` (`/api/files/upload`) + Capacitor JS/Java Bridge (`HomeHubDocument`).
10. **Entity & Bảng DB:** Metadata đường dẫn/URL được lưu trong các bảng tương ứng (`complaints`, `residency_documents`, `apartment_contracts`, `building_documents`, `chat_message_attachments`, `payments`, `utility_meter_readings`, `chat_rooms`).
11. **Quyền truy cập:** Upload chung yêu cầu `isAuthenticated()`.
12. **Trạng thái hoàn thiện:** **[Đã triển khai & kiểm chứng]** với lưu trữ local, unit test `platform-adapter.test.mjs`, và build Debug APK thành công (`app-debug.apk`). Cloudinary live, Firebase FCM Push (thiếu `google-services.json`), và Release AAB Signing (thiếu keystore) thuộc **[Đã triển khai – chưa kiểm chứng live / thiếu cấu hình ngoài]**.
