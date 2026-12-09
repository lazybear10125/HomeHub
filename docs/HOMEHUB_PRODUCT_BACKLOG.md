# HOMEHUB PRODUCT BACKLOG & ĐỊNH HƯỚNG HOÀN THIỆN SẢN PHẨM (GIAI ĐOẠN 4)

- **Dự án:** HomeHub (BuildingCare Platform)
- **Mô hình & Quy mô mục tiêu:** Hệ thống quản lý vận hành một tòa chung cư — 12 tầng, 60 căn hộ (5 căn/tầng), phục vụ 5 vai trò (`ADMIN`, `MANAGER`, `ACCOUNTANT`, `TECHNICIAN`, `RESIDENT`).
- **Tài liệu đối chiếu kỹ thuật:** [HOMEHUB_SYSTEM_AUDIT.md](file:///home/bear/Projects/HomeHub/docs/HOMEHUB_SYSTEM_AUDIT.md)
- **Ngày lập:** 2026-12-09

---

## 1. Tổng quan trạng thái dự án

Qua kiểm tra trực tiếp toàn bộ mã nguồn Frontend (`frontend/src/`), Backend (`backend/src/main/java/`), và cơ sở dữ liệu (`database/`):

- **Nền tảng cốt lõi đã đạt mức khả dụng tốt cho mô hình 60 căn hộ:** Hệ thống đã có đủ bộ khung phân quyền 5 vai trò, JWT + Refresh Token rotation, quản lý tòa nhà/tầng/căn hộ với mã tự động, phân tách rõ sở hữu (`apartment_owners`) và cư trú (`apartment_residents`), quy trình xác minh cư trú online/offline, quản lý phương tiện gắn với phí gửi xe, lập hóa đơn & đối soát thanh toán, state machine xử lý phản ánh, và trợ lý **HomeHub AI** hỗ trợ tiếp nhận phản ánh qua Gemini API.
- **Khoảng cách để vận hành Production thực tế (Gap to Production):**
  1. **Một số lỗi P0 ở tầng hạ tầng triển khai & bảo mật dữ liệu:** `render.yaml` đang bật tài khoản demo mật khẩu `"1"` và lưu file upload trên disk ephemeral; `GET /api/announcements` chưa lọc đối tượng nhận; thiếu ràng buộc concurrency ở `confirmPayment` & `assignTechnician`; NPE khi cập nhật cư dân tự đăng ký; schema PostgreSQL Production chưa có file migration gốc đầy đủ (đang phụ thuộc `ddl-auto=update` nên thiếu index).
  2. **Các điểm đứt đoạn giữa các module:** Tạo user `RESIDENT` từ Admin chưa sinh hồ sơ `Resident`; gán cư dân từ `ResidentsPage` chưa đồng bộ `ApartmentOwner`; kết thúc cư trú chưa xử lý xe `ACTIVE`; nhân viên (`MANAGER`, `TECHNICIAN`, `ACCOUNTANT`) chưa có giao diện xem thông báo; thiếu module ghi chỉ số Điện/Nước (`USAGE`) để lập hóa đơn hàng loạt đầy đủ.
  3. **Thiếu nghiệp vụ vận hành chủ động:** Chưa có lịch bảo trì thiết bị tòa nhà (thang máy, PCCC, máy bơm), chưa có cảnh báo quá hạn SLA tự động và phiếu thu/hóa đơn PDF.
  4. **Chưa xác minh Gemini API thật:** Module AI Complaint Assistant mới đạt **4/4 E2E PASS trên Chromium với Gemini HTTP stub** (`127.0.0.1:19090`), `./mvnw clean test` (34/34), `npm test` (5/5), `npm run build`, nhưng **chưa gọi thực tế Google Gemini API** do chưa có `AI_API_KEY` thật.

---

## 2. Danh sách 14 Module & Hiện trạng thực tế

*(Quy ước: chỉ đánh dấu **Hoàn thiện** khi đã kiểm chứng đủ Frontend + Backend + Database và không có lỗi nghiêm trọng đứt luồng.)*

| STT | Module | Hiện trạng thực tế (FE + BE + DB) | Đánh giá tổng quát |
|---|---|---|---|
| 1 | Authentication & Authorization | Login, Register, Forgot/Reset Password, Refresh rotation, Logout, Change Password, `ProtectedRoute` + `@EnableMethodSecurity` | **Hoàn thiện có lỗi cần vá** (lệch password policy khi đổi MK, trả `refreshToken` trong JSON body, UX `ResetPasswordPage`, side-channel forgot password) |
| 2 | Dashboard | 4 Dashboard theo vai trò (`Admin`, `Accountant`, `Technician`, `Resident`) + biểu đồ Recharts | **Hoàn thiện có lỗi cần vá** (lệch chỉ số `TechnicianPerformance`, thiếu KPI hồ sơ cư trú & quá hạn SLA, biểu đồ không lọc năm) |
| 3 | Quản lý tài khoản & nhân viên | Danh sách phân trang, tạo user, khóa/mở, gán nhiều role, danh sách KTV, hồ sơ cá nhân | **Hoàn thiện có lỗi cần vá** (Admin tạo `RESIDENT` thiếu bản ghi `Resident`, chưa có UI Sửa user, chưa có reset MK bởi Admin) |
| 4 | Quản lý tòa nhà, tầng & căn hộ | CRUD tòa/tầng/căn hộ, tự sinh `apartmentCode`, khóa đổi mã khi có dữ liệu, tra cứu theo mã/vị trí | **Hoàn thiện có lỗi cần vá** (soft-delete khóa vĩnh viễn mã căn, N+1 queries, thiếu `@PreAuthorize` ở API đọc danh mục, thiếu sửa/xóa Building & Floor trên UI) |
| 5 | Quản lý cư dân & liên kết căn hộ | Tách `apartment_owners` + `apartment_residents`, xác minh online/offline, lời mời gia đình, `NEED_MORE_INFO`, gia hạn thuê | **Hoàn thiện có lỗi cần vá** (NPE `updateResident`, `assignResident` lệch bảng `apartment_owners`, offline intake thiếu luồng kích hoạt TK, thiếu UI `endOwnership`/`renewTenancy`/`ownershipCertificateNo`) |
| 6 | Quản lý phương tiện | CRUD xe theo căn hộ, check trùng biển số, Resident xem/đăng ký xe, liên kết tính phí gửi xe | **Mới một phần / Có lỗi** (xe không tự ngưng khi hết cư trú, thiếu ràng buộc DB, `VehicleType.OTHER` chưa tính phí, UI cư dân thiếu lọc/phân trang/link từ Dashboard) |
| 7 | Quản lý phí dịch vụ | CRUD biểu phí (`FIXED`, `PER_SQM`, `PER_VEHICLE`, `USAGE`), danh mục 6 loại phí | **Mới một phần / Có lỗi** (`FeesPage` lộ nút Thêm/Sửa gây 403 với `MANAGER`, chưa có bảng chỉ số Điện/Nước cho `USAGE`, không có xóa/ngừng phí) |
| 8 | Quản lý hóa đơn & thanh toán | Lập hóa đơn lẻ/hàng loạt, snapshot giá, QR chuyển khoản, đối soát thanh toán, thanh toán 1 phần, đánh dấu quá hạn | **Mới một phần / Có lỗi** (thiếu lock `confirmPayment`, lỗi nợ lẻ `<1000đ`, thanh toán 1 phần mất trạng thái `OVERDUE`, chưa tự động quá hạn, thiếu phiếu thu PDF & hủy/sửa hóa đơn) |
| 9 | Quản lý phản ánh | Tạo phản ánh + ảnh, state machine 8 trạng thái, bình luận, lịch sử bất biến, đánh giá 1–5 sao | **Hoàn thiện có lỗi cần vá** (thiếu lock khi phân công KTV, thiếu SLA tự động & cảnh báo quá hạn, nguy cơ tràn `notifications.content`, chưa chặn comment sau khi `CLOSED`) |
| 10 | Phân công & xử lý công việc kỹ thuật | Phân công/chuyển giao KTV, KTV xem danh sách việc, tiếp nhận, cập nhật `IN_PROGRESS`/`WAITING_RESIDENT`/`RESOLVED`, ảnh trước/sau | **Mới một phần** (chưa dùng `RETURNED`, chưa tách hiển thị ảnh Trước/Sau trên UI, thiếu lọc việc KTV, **chưa có module Bảo trì định kỳ thiết bị**) |
| 11 | Thông báo | Tạo thông báo chung (`ALL_RESIDENTS`, `APARTMENT`, `ROLE`), thông báo cá nhân + đánh dấu đã đọc | **Có lỗ hổng & thiếu UI** (`GET /api/announcements` lộ thông báo nhắm căn/role khác, `MANAGER`/`ADMIN`/`TECHNICIAN`/`ACCOUNTANT` không có trang/chuông thông báo, badge không tự cập nhật) |
| 12 | Lịch sử hoạt động & Audit Log | Ghi `activity_logs` và `system_settings` + màn hình `/admin/settings` | **Mới một phần** (`ip_address` luôn null, UI chưa gắn bộ lọc log dù API có, 3/5 `system_settings` chưa được dùng, thiếu validation giá trị setting) |
| 13 | AI Complaint Assistant | Chat tiếng Việt qua Gemini backend, sanitize XSS/URL, cảnh báo khẩn cấp, Draft Card chỉnh sửa/đính kèm ảnh, `clientRequestId` chống trùng | **Hoàn thiện ở mức Stub / Chưa test Gemini thật** (lượt chat sau ghi đè chỉnh sửa tay ở Draft Card, model mặc định `render.yaml` cần kiểm chứng, rate-limiter in-memory) |
| 14 | Báo cáo & thống kê | `/api/reports/financial` + xuất CSV hóa đơn UTF-8 BOM | **Mới một phần** (`financial` trùng `/dashboard/accountant`, UI thiếu bộ lọc xuất CSV, thiếu chống CSV injection, chưa có công nợ chi tiết, Excel/PDF) |

---

## 3. Product Backlog đầy đủ

| STT | Module | Chức năng | Hiện trạng | Thiếu sót | Đề xuất | Ưu tiên | Độ phức tạp | Tiêu chí hoàn thành |
|---|---|---|---|---|---|---|---|---|
| 1 | Hạ tầng & Bảo mật | Tắt tài khoản demo mật khẩu `"1"` & bắt buộc cấu hình Production an toàn | `render.yaml` & `application-render.yml` đang bật `APP_SEED_ENABLED=true`, `APP_DEMO_ACCOUNTS_ENABLED=true` với pass `"1"` | Rủi ro lộ toàn bộ quyền `ADMIN` trên môi trường Render thật | Tắt mặc định demo/seed ở `application-render.yml` & `render.yaml`; dùng `APP_BOOTSTRAP_ADMIN_*` qua Render Secret; siết `CORS_ALLOWED_ORIGINS` theo domain chính thức | **P0** | Thấp | Deploy Render với `prod`/`render` profile không tự tạo user pass `"1"`; test xác nhận tài khoản demo không tồn tại khi tắt flag |
| 2 | Hạ tầng & Upload | Lưu trữ file bền vững (Cloudinary/S3) cho cả ảnh công khai & tài liệu cư trú bảo mật | `render.yaml` dùng disk ephemeral; `residency_documents` chỉ lưu local; ảnh `/uploads/...` lỗi khi FE (Vercel) khác domain BE (Render) | Mất sạch ảnh & giấy tờ cư trú khi restart Render; ảnh `/uploads/...` bị Vercel rewrite trả HTML | Cấu hình Cloudinary/S3 trong `render.yaml`; trả URL tuyệt đối hoặc proxy nhất quán; lưu `residency_documents` qua signed URL / private bucket; kiểm tra magic bytes file | **P0** | Trung bình | Upload ảnh phản ánh, chứng từ thanh toán & tài liệu cư trú vẫn hiển thị/tải được sau khi restart container Render; file giả mạo extension bị từ chối HTTP 400 |
| 3 | Thông báo | Lọc quyền đọc Thông báo chung (`GET /api/announcements`) | `AnnouncementRepository` trả mọi thông báo cho tất cả user đã đăng nhập | Lộ thông báo nhắm riêng cho căn hộ khác (`APARTMENT`) hoặc vai trò khác (`ROLE`) | Lọc theo `ALL_RESIDENTS` + `targetApartmentId IN myApartmentIds` + `targetRole IN myRoles` (Admin/Manager thấy tất cả) | **P0** | Thấp | Cư dân A0101 không đọc được thông báo gửi riêng căn A0201 hoặc gửi cho `TECHNICIAN`; có integration test xác minh |
| 4 | Cư dân & Căn hộ | Sửa lỗi NPE `updateResident` khi cập nhật hồ sơ cư dân tự đăng ký | `BuildingService.updateResident` gọi `resident.getIdCardNumber().equalsIgnoreCase(...)` | Cư dân tự đăng ký có `idCardNumber=null` → cập nhật bị HTTP `500` NPE | Dùng `Objects.equals`/null-safe check trước khi so sánh `idCardNumber`; đồng bộ normalize SĐT & validate trùng SĐT | **P0** | Thấp | `PUT /api/residents/{id}` cho cư dân mới tự đăng ký thành công (`200 OK`), kiểm tra trùng CCCD hoạt động đúng, có test |
| 5 | Tài khoản & Cư dân | Đồng bộ tạo `Resident` từ `UserService` & sửa `assignResidentToApartment` | Admin tạo user `RESIDENT` không tạo `Resident`; gán `OWNER` ở `ResidentsPage` không tạo `ApartmentOwner` | User `RESIDENT` do Admin tạo bị 403 ở toàn bộ trang cư dân; gán trực tiếp bị lệch với `ResidencyVerificationService` | `UserService.createUser`/`assignRoles` tự tạo/liên kết `Resident`; `BuildingService.assignResidentToApartment` tạo `ApartmentOwner` nếu là `OWNER` và ghi `residency_relationship_logs` | **P0** | Trung bình | User `RESIDENT` do Admin tạo truy cập được `/resident/dashboard`, `/resident/apartment`, `/resident/complaints/ai-assistant`; gán `OWNER` hiển thị đúng chủ sở hữu trên `ApartmentsPage` |
| 6 | Tài chính | Khóa đồng thời `confirmPayment`, chặn tổng `PENDING` & sửa thanh toán nợ lẻ `< 1.000đ` & giữ trạng thái `OVERDUE` | `confirmPayment` chưa lock; `createPayment` không cộng `PENDING` hiện có; `@DecimalMin("1000.0")`; partial pay reset `OVERDUE` → `PARTIALLY_PAID` | Có nguy cơ race condition xác nhận trùng; nợ `<1000đ` không tất toán được; hóa đơn quá hạn mất cờ `OVERDUE` sau trả 1 phần | Thêm `@Lock(PESSIMISTIC_WRITE)` trên `Invoice`/`Payment`; kiểm tra `sum(PENDING) + amount <= remainingAmount`; cho phép `amount == remainingAmount` dù `<1000`; giữ `OVERDUE` nếu `dueDate < today` | **P0** | Trung bình | Test concurrency `confirmPayment` không trừ âm/trùng nợ; tất toán được hóa đơn còn 500đ; trả 1 phần hóa đơn quá hạn vẫn giữ trạng thái `OVERDUE` |
| 7 | Database & Migration | Chuẩn hóa script PostgreSQL đầy đủ + Index + Partial Unique Constraints | Chỉ có `apartment_management.sql` (MySQL) và 1 migration AI cho PostgreSQL; Entity thiếu `@Index` | Fresh DB trên Render bằng `ddl-auto=update` bị thiếu toàn bộ index, dễ trùng `is_current=true` ở `complaint_assignments` và khóa mã căn hộ đã soft-delete | Tạo bộ PostgreSQL DDL/migration chuẩn (hoặc tích hợp Flyway) kèm đủ index, partial unique index cho `apartments(deleted_at IS NULL)`, `complaint_assignments(is_current = true)`, `vehicles(status = 'ACTIVE')` | **P0** | Trung bình | Khởi tạo sạch PostgreSQL hoặc migrate từ DB hiện tại không lỗi, đủ toàn bộ index và partial unique constraints; chuyển `JPA_DDL_AUTO=validate` |
| 8 | Tòa nhà & Căn hộ | Gắn `@PreAuthorize` cho các endpoint đọc danh mục & sửa soft-delete tái sử dụng mã | `GET /api/buildings`, `/directory`, `/lookup*`, `/payment-accounts` thiếu `@PreAuthorize`; `createApartment` không lọc `deletedAt` | `TECHNICIAN` đọc được danh mục căn hộ/tài khoản ngân hàng; xóa mềm căn hộ vẫn không tạo lại được mã đó | Gắn `@PreAuthorize` phù hợp từng endpoint; sửa `existsBy...AndDeletedAtIsNull` kèm partial unique index DB; xóa field thừa `apartmentCode` ở `ApartmentRequest` | **P0** | Thấp | `TECHNICIAN` bị `403` khi gọi API quản trị tòa nhà; tạo lại căn hộ cùng mã sau khi soft-delete thành công |
| 9 | Phản ánh | Chống phân công đồng thời & tràn độ dài thông báo + sửa `dueDate` khi reassign | `assignTechnician` không lock; `rejectComplaint`/`reopenComplaint` ghép chuỗi có thể vượt `VARCHAR(500)` của `notifications.content` | Phân công đồng thời gây `500` `IncorrectResultSizeDataAccessException`; từ chối phản ánh lý do dài gây lỗi DB | Thêm partial unique index `complaint_assignments(complaint_id) WHERE is_current=true` + lock; cắt an toàn `notifications.content <= 500`; đồng bộ `dueDate` khi reassign | **P0** | Thấp | Phân công đồng thời chỉ giữ 1 assignment `is_current=true`; từ chối/mở lại với lý do 500 ký tự không lỗi |
| 10 | Tài chính | Module ghi nhận chỉ số Điện / Nước (`USAGE`) cho lập hóa đơn hàng loạt | `CalculationMethod.USAGE` trả về `0` khi tạo hàng loạt vì không có bảng chỉ số công tơ | Kế toán không thể tính tiền điện/nước hàng loạt cho 60 căn hộ, phải nhập tay từng căn | Thêm entity `UtilityMeterReading` (căn hộ, loại phí, kỳ tháng/năm, chỉ số cũ/mới, sản lượng, người nhập) + UI nhập bảng theo tầng/tòa + tích hợp `generateBatchInvoices` | **P1** | Cao | Nhập chỉ số điện/nước tháng cho 60 căn → bấm tạo hóa đơn hàng loạt ra đủ tiền `USAGE` + `PER_SQM` + `PER_VEHICLE` + `FIXED`, chống âm chỉ số |
| 11 | Tài chính & Phản ánh | Tác vụ `@Scheduled` tự động quét Hóa đơn quá hạn & Phản ánh quá hạn SLA | `markOverdueInvoices()` chỉ chạy thủ công bằng `findAll()`; phản ánh chưa tính SLA mặc định theo `priority` và chưa quét quá hạn | Hóa đơn không tự sang `OVERDUE` qua ngày hạn; Manager/KTV không nhận cảnh báo phản ánh sắp/đã quá hạn | Thêm `@Scheduled` hàng ngày cho `markOverdueInvoices` (query DB trực tiếp + gửi notification nhắc nợ) và quét phản ánh quá hạn SLA (cấu hình SLA theo `priority` trong `system_settings`) | **P1** | Trung bình | Đến ngày quá hạn, hóa đơn tự chuyển `OVERDUE` & báo cư dân; phản ánh quá hạn SLA gửi cảnh báo Manager/KTV và hiện badge quá hạn trên UI |
| 12 | Thông báo | Giao diện Thông báo cho `MANAGER`, `ADMIN`, `TECHNICIAN`, `ACCOUNTANT` & đồng bộ badge | Chỉ `RESIDENT` có `/resident/notifications` và icon chuông; `PortalLayout` chỉ tải `unreadCount` 1 lần | Manager/KTV được Backend tạo thông báo khi có phản ánh mới/xử lý xong nhưng không có màn hình để xem | Mở route `/{role}/notifications` dùng chung component `NotificationsPage`, hiển thị chuông ở header cho mọi vai trò, đồng bộ `unreadCount` khi đánh dấu đã đọc, và gửi thông báo cho `ACCOUNTANT` khi có thanh toán `PENDING` mới | **P1** | Thấp | Manager nhận và click xem được thông báo phản ánh mới; KTV nhận thông báo việc mới; Accountant nhận thông báo chuyển khoản chờ duyệt; badge giảm ngay khi đọc |
| 13 | Quản lý phương tiện | Xử lý xe `ACTIVE` khi hết cư trú/chuyển căn & tính phí `VehicleType.OTHER` | `endResidency`, `moveApartment`, `expireOverdueTenancies` giữ nguyên xe `ACTIVE`; `OTHER` trả `0` phí | Cư dân dọn đi hoặc hết hạn thuê vẫn bị tính phí gửi xe tháng sau; xe đạp điện (`OTHER`) không tính phí tự động | Tự động deactivate (hoặc chuyển trạng thái chờ xử lý & thông báo) xe gắn với cư dân rời căn; hỗ trợ `FeeCategory` cho `OTHER` hoặc cấu hình đơn giá theo `VehicleType`; chuẩn hóa biển số bỏ `-`/`.` + partial unique DB | **P1** | Trung bình | Kết thúc cư trú/hết hạn thuê thì xe của cư dân đó không còn bị cộng vào hóa đơn tháng mới; trùng biển số dạng `29H1-12345` và `29H112345` bị chặn |
| 14 | Cư dân & Căn hộ | Hoàn thiện vòng đời cư trú UI/BE (kích hoạt TK Offline, `endOwnership`, `renewTenancy`, `ownershipCertificateNo`, chuẩn hóa SĐT) | Offline tạo user password `UUID` không có email kích hoạt; thiếu UI `endOwnership`, `renewTenancy`, `ownershipCertificateNo`; lệch đối chiếu SĐT lời mời | Cư dân đăng ký trực tiếp tại văn phòng không đăng nhập được; không kết thúc sở hữu/gia hạn thuê từ UI | Cấp token kích hoạt/đặt mật khẩu lần đầu cho tài khoản `OFFLINE`; bổ sung UI `endOwnership`, `renewTenancy`, trường `ownershipCertificateNo` bên cư dân; chuẩn hóa SĐT ở mọi service & check sớm xung đột ở `resubmitRequest`/`OWNERSHIP+alsoResiding` | **P1** | Trung bình | Cư dân tạo qua luồng `OFFLINE` kích hoạt được tài khoản; Manager gia hạn thuê/kết thúc sở hữu ngay trên UI; cư dân nhận lời mời bằng SĐT có dấu chấm/gạch ngang bình thường |
| 15 | Tài chính & UI | Sửa lỗi phân quyền `FeesPage` (`MANAGER`), tùy chọn thanh toán & UX `InvoicesPage` | `FeesPage` hiện nút Thêm/Sửa với `MANAGER` (gây 403); `InvoicesPage` hardcode `autoConfirm` cho mọi method, thiếu lọc kỳ/căn hộ và trang giao dịch của cư dân | `MANAGER` bị lỗi khi thao tác; Kế toán không tạo được thanh toán `BANK_TRANSFER` ở trạng thái `PENDING`; cư dân không lọc/tìm hóa đơn | Ẩn nút sửa phí khi user chỉ có quyền xem (`MANAGER`); thêm checkbox `autoConfirm` + lọc theo tháng/năm/căn hộ trên `InvoicesPage`; thêm `/api/payments/my` và lọc tìm kiếm trên `/resident/invoices`; tính phí quản lý cho cả căn trống có chủ sở hữu | **P1** | Trung bình | `MANAGER` chỉ xem danh mục phí không gặp 403; Kế toán tùy chọn xác nhận ngay hoặc chờ đối soát; cư dân lọc được hóa đơn theo kỳ/trạng thái |
| 16 | Auth & Quản trị User | Đồng bộ policy mật khẩu mạnh, bỏ `refreshToken` khỏi JSON body, thêm Sửa User & Reset MK Admin | `ChangePassword` chỉ đòi 6 ký tự; `AuthResponse` lộ `refreshToken`; `UsersPage` thiếu nút Sửa & Reset MK; `ResetPasswordPage` ẩn form khi lỗi 400 | Không nhất quán bảo mật mật khẩu; Admin không sửa được họ tên/SĐT user hay cấp lại MK nhân viên | Áp dụng `STRONG_PASSWORD_REGEX` + confirm cho `ChangePassword`; bỏ trả `refreshToken` trong JSON (chỉ cookie HttpOnly); bổ sung Sửa User & Admin Reset Password; sửa `ResetPasswordPage` phân biệt lỗi token vs validation; sửa `JwtService` check `isEnabled()` & `GlobalExceptionHandler` | **P1** | Trung bình | Đổi mật khẩu ép 8+ ký tự đủ hoa/thường/số; cookie refresh hoạt động không cần token trong body JSON; Admin sửa thông tin & đặt lại mật khẩu user thành công |
| 17 | AI Complaint Assistant | Kiểm chứng Google Gemini API thật & chống ghi đè chỉnh sửa thủ công ở Draft Card | Mới test với Gemini HTTP stub; `render.yaml` dùng model `gemini-3.8-flash`; `mergeAiDraftResponse` ghi đè edit tay của cư dân | Có thể lỗi 404 model khi bật API key thật; cư dân sửa tiêu đề/mô tả rồi hỏi AI thêm sẽ bị mất sửa tay | Chạy kiểm thử end-to-end với `AI_API_KEY` thật & cập nhật tên model Gemini hợp lệ; đánh dấu các field `dirtyFields` trên FE để `mergeAiDraftResponse` giữ lại phần cư dân đã tự sửa; giới hạn URL ảnh hợp lệ ở `confirm` | **P1** | Thấp | Xác nhận chat → draft → confirm thành công với Google Gemini API thật; sửa tiêu đề thủ công rồi chat tiếp không bị AI ghi đè |
| 18 | Bảo trì thiết bị | Module Quản lý thiết bị tòa nhà & Lịch bảo trì định kỳ | **Chưa có** trong Backend, Frontend và Database | Tòa nhà 12 tầng vận hành thang máy, PCCC, máy bơm, máy phát điện không có lịch kiểm tra/bảo trì phòng ngừa | Tạo entity `BuildingAsset` & `MaintenanceSchedule` / `MaintenanceTask` (chu kỳ, kỹ thuật viên phụ trách, nhật ký bảo trì, ảnh nghiệm thu, nhắc lịch tự động) | **P2** | Cao | Admin/Manager tạo danh mục thiết bị & lịch bảo trì định kỳ; tự sinh task cho `TECHNICIAN`; lưu đủ lịch sử & chi phí/ghi chú bảo trì |
| 19 | Tài chính & Báo cáo | Phiếu thu / Hóa đơn PDF, xuất Excel (`.xlsx`), báo cáo công nợ theo căn & chống CSV Injection | Chỉ có `/api/reports/invoices/export` CSV đơn giản chưa escape công thức; `/api/reports/financial` trùng `/dashboard/accountant` | Không in/gửi được phiếu thu PDF cho cư dân; mở CSV có nguy cơ Formula Injection; thiếu bảng công nợ theo căn hộ | Bổ sung endpoint/template xuất PDF hóa đơn & phiếu thu; escape ký tự `=,+,-,@` ở CSV; nâng cấp `/api/reports/financial` có lọc theo tháng/năm, cơ cấu thu theo loại phí & công nợ theo căn hộ; thêm xuất `.xlsx` | **P2** | Trung bình | Tải được PDF hóa đơn & phiếu thu chuẩn tiếng Việt; xuất Excel/CSV có lọc theo kỳ tháng/năm an toàn |
| 20 | Phản ánh & Kỹ thuật | Nâng cấp UX phản ánh (trạng thái `RETURNED`, tách ảnh Trước/Sau, chặn comment sau `CLOSED`, lọc việc KTV) | Enum `AssignmentStatus.RETURNED` chưa dùng; ảnh gộp chung lưới; comment được cả khi `CLOSED`; KTV chỉ lọc `onlyCurrent` | KTV giao nhầm không trả lại việc được; khó đối chiếu ảnh Trước/Sau sửa chữa; giao diện KTV thiếu lọc theo trạng thái/ưu tiên | Thêm API KTV từ chối/trả việc (`RETURNED`) kèm lý do; tách khu vực ảnh `REPORT` / `BEFORE_FIX` / `AFTER_FIX`; khóa bình luận & ảnh khi `CLOSED`/`REJECTED`; gửi thông báo khi có bình luận mới; thêm tìm kiếm/lọc cho `TechnicianTasksPage` | **P2** | Trung bình | KTV trả việc về trạng thái `CONFIRMED` cho Manager giao lại; ảnh Trước/Sau hiển thị rõ theo từng giai đoạn; comment gửi thông báo cho các bên liên quan |
| 21 | Audit Log & Cấu hình | Thu thập `ip_address`, bật bộ lọc Audit Log trên UI, áp dụng các `SystemSetting` đang bị bỏ trống | `ip_address` luôn null; `SettingsLogsPage` không gọi filter `keyword`/`entityType`; `BUILDING_NAME`, `BUILDING_ADDRESS`, `MAX_UPLOAD_SIZE_MB` chưa được dùng | Audit log thiếu IP nguồn & không tìm kiếm được trên UI; đổi tên tòa nhà hoặc giới hạn upload trong Settings không có tác dụng | Capture client IP hợp lệ vào `activity_logs`; thêm ô tìm kiếm, lọc `entityType` & khoảng ngày trên UI; đọc `BUILDING_NAME`/`BUILDING_ADDRESS` hiển thị ở header/phiếu in; validate kiểu dữ liệu khi lưu setting | **P2** | Thấp | Mọi log ghi nhận IP; Admin lọc được log theo từ khóa/đối tượng/ngày; đổi tên tòa nhà trong Cài đặt cập nhật hiển thị thực tế |
| 22 | Hiệu năng & Kỹ thuật | Xử lý N+1 queries, tối ưu `Building`/`Complaint`/`Finance` & phân trang UI cư dân | Nhiều `toDto` chạy query con trong vòng lặp (`getMyInvoices`, `searchApartments`, `searchComplaints`, `searchUsers`); dropdown căn hộ hardcode `size: 200` | Chậm phản hồi khi dữ liệu tăng nhiều tháng/năm; lỗi thiếu lựa chọn nếu quy mô mở rộng >200 căn | Dùng `JOIN FETCH` / `@EntityGraph` / batch query (`IN (...)`) để loại bỏ N+1; thêm tìm kiếm/phân trang cho `/resident/invoices` và `/resident/vehicles`; chuẩn hóa `GlobalExceptionHandler` | **P2** | Trung bình | Số SQL queries trên các trang danh sách giữ ở mức `O(1)` không phụ thuộc `pageSize` |
| 23 | Nâng cao (AI & Di động) | AI hỏi đáp nội quy tòa nhà, QR Code căn hộ & PWA cho điện thoại | **Chưa có** | Cư dân chưa tra cứu nhanh nội quy/biểu phí qua chatbot và chưa cài app web trên điện thoại | (1) Mở rộng AI với bộ tài liệu nội quy/FAQ chung cư (read-only); (2) Tạo QR tra cứu/thanh toán nhanh hoặc bàn giao phòng máy/thiết bị; (3) Cấu hình PWA manifest + service worker nhẹ | **P3** | Trung bình–Cao | Cư dân hỏi AI về giờ giấc thi công/quy định gửi xe nhận câu trả lời đúng tài liệu BQL; cài được HomeHub lên màn hình chính điện thoại |
| 24 | Nâng cao (Chưa ưu tiên) | OCR hóa đơn / chỉ số công tơ & Dự báo bảo trì (Predictive Maintenance) | **Chưa có** | Chi phí xây dựng/vận hành cao so với quy mô 60 căn hộ (chỉ cần khi mở rộng nhiều tòa hoặc hàng nghìn căn) | Hoãn triển khai ở quy mô 1 tòa 60 căn; chỉ xem xét sau khi có đủ dữ liệu lịch sử bảo trì >12 tháng hoặc mở rộng đa tòa lớn | **P3** | Cao | Đưa vào backlog dài hạn sau Giai đoạn 4.5, không cản trở phát hành sản phẩm |

---

## 4. Danh sách lỗi và thiếu sót (Tổng hợp phân loại)

Chi tiết file path và dòng code của từng lỗi được ghi nhận đầy đủ trong [HOMEHUB_SYSTEM_AUDIT.md](file:///home/bear/Projects/HomeHub/docs/HOMEHUB_SYSTEM_AUDIT.md). Tóm tắt theo nhóm:

1. **Lỗi bảo mật & Production Config (P0):**
   - Demo accounts mật khẩu `"1"` bật mặc định ở `render.yaml` & `application-render.yml`.
   - `GET /api/announcements` không lọc đối tượng nhận (`APARTMENT` / `ROLE`).
   - 5 endpoint đọc (`buildings`, `directory`, `lookup*`, `payment-accounts`) thiếu `@PreAuthorize`.
   - `AuthResponse` lộ `refreshToken` trong JSON body; `JwtService` chưa check `isEnabled()`.
   - Disk upload ephemeral trên Render + Relative URL `/uploads/...` lỗi trên Vercel + `residency_documents` chưa hỗ trợ object storage.
2. **Lỗi logic & crash hệ thống (P0/P1):**
   - `BuildingService.updateResident` gây `NullPointerException` (`500`) khi sửa cư dân tự đăng ký (`idCardNumber == null`).
   - `confirmPayment` thiếu DB lock & `createPayment` không trừ các `PENDING` payments khác; nợ `< 1.000đ` không trả được; thanh toán 1 phần hóa đơn `OVERDUE` làm mất trạng thái `OVERDUE`.
   - `assignTechnician` thiếu lock/partial unique constraint; `rejectComplaint`/`reopenComplaint` có thể tràn `notifications.content` (500 ký tự).
   - `FeesPage` cho phép `MANAGER` bấm Thêm/Sửa gây `403`.
   - `UserService` không tạo `Resident` khi tạo user `RESIDENT`; `assignResident` không tạo `ApartmentOwner`; `createOfflineRequest` khóa tài khoản mới vì mật khẩu `UUID` không có email kích hoạt.
   - `mergeAiDraftResponse` ghi đè chỉnh sửa thủ công của cư dân ở lượt chat AI sau.
3. **Thiếu sót nghiệp vụ quan trọng (P1/P2):**
   - Không có module chỉ số Điện/Nước (`USAGE`), không có `@Scheduled` hóa đơn quá hạn & SLA phản ánh, không có màn hình Thông báo cho nhân viên/BQL, xe không tự ngưng khi kết thúc cư trú, không có lịch bảo trì thiết bị định kỳ, thiếu phiếu thu/hóa đơn PDF & xuất Excel, thiếu UI sửa User / kết thúc sở hữu / gia hạn thuê.

---

## 5. Đánh giá các chức năng cần bổ sung (Phân tích theo quy mô 1 tòa 12 tầng / 60 căn)

### A. Quản lý cư dân
- **Hiện có:** Đã làm rất tốt phần lõi (tách chủ sở hữu vs người thuê, % đồng sở hữu, nhiều thành viên, lịch sử cư trú bất biến, quy trình duyệt + `NEED_MORE_INFO`, tiếp nhận `OFFLINE`, lời mời gia đình, tự hết hạn thuê).
- **Cần bổ sung:** Chỉ cần vá các điểm đứt đoạn (`updateResident` NPE, đồng bộ `UserService` & `assignResident`, cấp luồng kích hoạt tài khoản `OFFLINE`, hiển thị `ownershipCertificateNo` bên cư dân, UI `endOwnership`/`renewTenancy`, chuẩn hóa SĐT và bắt buộc đính kèm ít nhất 1 giấy tờ cho `OWNERSHIP`/`TENANCY` khi bật chế độ kiểm soát chặt).
- **Đánh giá:** **Giá trị rất cao / Chi phí thấp** — ưu tiên hoàn thiện ngay ở Giai đoạn 4.1.

### B. Tài chính
- **Hiện có:** Biểu phí linh hoạt, lập hóa đơn lẻ/hàng loạt theo diện tích & số xe, QR chuyển khoản, thanh toán 1 phần, đối soát.
- **Cần bổ sung:**
  - **Nhập chỉ số Điện / Nước (`USAGE`):** Với 60 căn hộ, mỗi tháng kế toán/kỹ thuật chỉ mất ~5–10 phút nhập bảng chỉ số nếu có form nhập nhanh theo tầng, thay vì phải tạo tay từng hóa đơn lẻ. **Giá trị: Rất cao / Chi phí: Trung bình** → **Nên làm (Giai đoạn 4.2)**.
  - **Tự động quá hạn + thông báo nhắc nợ, sửa lỗi nợ `< 1.000đ`, khóa concurrency & tính phí căn trống có chủ sở hữu:** **Giá trị: Rất cao / Chi phí: Thấp** → **Nên làm (Giai đoạn 4.1)**.
  - **Xuất PDF hóa đơn & phiếu thu:** Rất cần cho kế toán/cư dân lưu chứng từ. **Giá trị: Cao / Chi phí: Trung bình** → **Nên làm (Giai đoạn 4.3)**.

### C. Bảo trì thiết bị tòa nhà
- **Hiện có:** Mới có xử lý sự cố từ phản ánh cư dân, chưa có bảo trì phòng ngừa.
- **Cần bổ sung:** Quản lý danh mục thiết bị chung (2–3 thang máy, hệ thống PCCC, máy bơm nước, máy phát điện, barrier bãi xe) + lịch bảo trì định kỳ (tháng/quý/năm) + phân công KTV + lưu lịch sử & chi phí bảo trì.
- **Đánh giá:** Với 1 tòa chung cư 12 tầng, số lượng thiết bị trọng yếu không nhiều (~20–50 thiết bị), thiết kế bảng `building_assets` + `maintenance_schedules` + `maintenance_logs` rất gọn nhưng giải quyết đúng nhu cầu vận hành thực tế của Ban quản lý. **Giá trị: Cao / Chi phí: Trung bình** → **Nên làm (Giai đoạn 4.2)**.

### D. Phản ánh
- **Hiện có:** Luồng 8 trạng thái đầy đủ, ảnh theo giai đoạn, đánh giá, lịch sử, AI Chatbot.
- **Cần bổ sung:** Tự động tính `dueDate` theo SLA mức độ ưu tiên (`URGENT`, `HIGH`, `MEDIUM`, `LOW`), `@Scheduled` cảnh báo phản ánh quá hạn cho Manager/KTV, kích hoạt trạng thái `RETURNED` cho KTV trả việc giao nhầm, nhóm ảnh Trước/Sau rõ ràng, khóa bình luận sau khi đóng.
- **Đánh giá:** **Giá trị: Cao / Chi phí: Thấp** → **Nên làm (Giai đoạn 4.1–4.2)**.

### E. Quản trị & Báo cáo
- **Hiện có:** `activity_logs` cơ bản, `system_settings`, xuất CSV hóa đơn đơn giản.
- **Cần bổ sung:** Báo cáo công nợ theo căn hộ/kỳ, báo cáo thu theo loại phí, xuất Excel (`.xlsx`) & PDF, lọc Audit Log trên UI + ghi nhận IP, áp dụng cài đặt tên tòa nhà & giới hạn upload động. Còn **Quản lý tài liệu tòa nhà** (lưu nội quy, quy chế, biên bản PCCC, biểu mẫu cho cư dân tải) rất hữu ích nếu làm gọn 1 bảng `building_documents` dùng chung storage bền vững.
- **Đánh giá:** **Giá trị: Trung bình–Cao / Chi phí: Thấp–Trung bình** → **Nên làm ở Giai đoạn 4.3**.

### F. Các tính năng nâng cao (Cần chọn lọc theo quy mô 60 căn)

| Tính năng nâng cao | Giá trị nghiệp vụ (60 căn) | Chi phí / Phức tạp | Khuyến nghị |
|---|---|---|---|
| **AI hỏi đáp nội quy tòa nhà** | **Cao** (giảm tải câu hỏi lặp cho BQL về giờ thi công, phí, gửi xe, PCCC) | **Trung bình** (tận dụng hạ tầng Gemini hiện có + chunk tài liệu nội quy) | **Nên làm (Giai đoạn 4.4)** sau khi đã xác minh Gemini API thật |
| **QR Code căn hộ / thanh toán / thiết bị** | **Trung bình–Cao** (QR thanh toán VietQR động theo từng hóa đơn đã gần có; QR gắn thiết bị giúp KTV quét mở lịch bảo trì nhanh) | **Thấp** (QR thanh toán & QR tra cứu thiết bị chỉ là render mã định danh/URL sẵn có) | **Nên làm gọn (Giai đoạn 4.3–4.4)**: ưu tiên QR thanh toán động + QR thiết bị bảo trì |
| **PWA cho điện thoại** | **Trung bình** (cư dân & KTV thao tác tiện trên mobile mà không tốn chi phí native app) | **Thấp** (manifest + icon + service worker cơ bản với Vite) | **Nên làm (Giai đoạn 4.4)** — chi phí thấp, giá trị trải nghiệm cao |
| **OCR hóa đơn / chỉ số công tơ** | **Thấp ở quy mô 60 căn** (nhập tay bảng 60 căn mất <10 phút; OCR ảnh đồng hồ dễ sai số ở góc tối/mờ và vẫn phải kiểm tra lại) | **Cao** (phụ thuộc vision LLM/OCR, tốn token & công đối soát sai số) | **Chưa cần thiết (Hoãn - P3)** — chỉ làm nếu mở rộng lên >300–500 căn |
| **Dự báo bảo trì bằng AI (Predictive Maintenance)** | **Rất thấp ở quy mô 1 tòa 60 căn** (không đủ dữ liệu IoT/cảm biến thời gian thực và lịch sử hỏng hóc đủ lớn) | **Rất cao** (cần cảm biến IoT + pipeline dữ liệu dài hạn) | **Không phù hợp hiện tại (Hoãn - P3)** — thay bằng bảo trì định kỳ theo chu kỳ + thống kê tần suất hỏng theo thiết bị |

---

## 6. Tóm tắt đánh giá kỹ thuật & bảo mật

- **Điểm mạnh giữ lại nguyên vẹn:** Kiến trúc phân lớp Controller–Service–Repository rõ ràng; JWT Access Token trong RAM + Refresh Token cookie `HttpOnly` xoay vòng; `BuildingService.requireResidentApartmentAccess` chặn IDOR tốt; `AiComplaintAssistantService` cô lập API key ở Backend và chống gửi trùng bằng `clientRequestId`.
- **Điểm yếu phải ưu tiên xử lý:**
  1. Tách cấu hình Demo/Seed khỏi cấu hình Production trên Render (`render.yaml` / `application-render.yml`).
  2. Thay disk ephemeral trên Render bằng Cloudinary/Object Storage cho cả ảnh public lẫn `residency_documents` private.
  3. Đóng toàn bộ lỗ hổng phân quyền đọc (`GET /api/announcements`, danh mục `buildings`/`apartments`/`payment-accounts`) và ẩn nút sai quyền (`FeesPage`).
  4. Đồng bộ schema PostgreSQL + index + partial unique constraints + locking giao dịch tài chính/phân công để loại bỏ lỗi concurrency và N+1 queries.

---

## 7. Các luồng nghiệp vụ liên module cần hoàn thiện

1. **Luồng Cư dân & Nhân khẩu học:** `Tạo user RESIDENT (tự đăng ký / Admin tạo / Offline intake)` → `Kích hoạt tài khoản & đăng nhập` → `Khai báo căn hộ + Giấy tờ bắt buộc` → `BQL duyệt (tạo ApartmentOwner / ApartmentResident + Log)` → `Quản lý thành viên / Gia hạn / Kết thúc`.
2. **Luồng Tài chính khép kín:** `Nhập chỉ số Điện/Nước (USAGE)` → `Tạo hóa đơn hàng loạt (gồm căn có chủ sở hữu + xe ACTIVE hợp lệ)` → `Thông báo cư dân` → `Thanh toán (QR động / 1 phần / không lỗi <1000đ)` → `Thông báo Kế toán` → `Kế toán đối soát có lock` → `Phiếu thu PDF` & `Scheduler tự động quá hạn`.
3. **Luồng Phản ánh – Bảo trì – Kỹ thuật:** `AI Chatbot (không đè sửa tay) hoặc Form truyền thống` → `Xác nhận & tính SLA tự động` → `Phân công KTV (có lock + cho phép KTV trả việc)` → `Xử lý + Ảnh Trước/Sau + Lịch bảo trì thiết bị` → `Cư dân đánh giá` → `Báo cáo hiệu suất chuẩn xác`.
4. **Luồng Phương tiện – Cư trú – Tính phí:** `Đăng ký xe (chuẩn hóa biển số chặt)` ↔ `Cập nhật trạng thái cư trú (tự ngưng xe khi hết thuê/chuyển đi)` → `Tính phí gửi xe hàng tháng (gồm MOTORBIKE, CAR, OTHER)`.

---

## 8. Roadmap triển khai theo thứ tự ưu tiên (Giai đoạn 4.1 → 4.5)

### Giai đoạn 4.1: Sửa lỗi và hoàn thiện nghiệp vụ cốt lõi (P0 + Vá luồng đứt)
- **Mục tiêu:** Loại bỏ toàn bộ lỗi P0 về bảo mật, Production storage, concurrency, NPE và các điểm đứt đoạn giữa các module hiện có.
- **Danh sách chức năng:**
  1. Tắt demo/seed mật khẩu `"1"` mặc định trên Render (`render.yaml`, `application-render.yml`) & rà soát CORS Production.
  2. Chuyển lưu trữ ảnh & `residency_documents` sang Object Storage bền vững (Cloudinary/S3) + kiểm tra magic bytes + URL ảnh tương thích Vercel ↔ Render.
  3. Chuẩn hóa PostgreSQL schema migration đầy đủ + index + partial unique constraints (`apartments`, `complaint_assignments`, `vehicles`).
  4. Vá bảo mật phân quyền: lọc `GET /api/announcements`, thêm `@PreAuthorize` cho các API đọc danh mục/tài khoản, bỏ `refreshToken` khỏi JSON body, đồng bộ policy mật khẩu mạnh ở `ChangePassword`, ẩn nút Thêm/Sửa ở `FeesPage` với `MANAGER`.
  5. Vá các luồng cốt lõi: NPE `BuildingService.updateResident`, đồng bộ `UserService` ↔ `Resident`, sửa `assignResidentToApartment` tạo `ApartmentOwner` + log, luồng kích hoạt tài khoản `OFFLINE`, lock `confirmPayment` + chặn trùng `PENDING` + nợ `< 1.000đ` + giữ `OVERDUE` khi trả 1 phần, lock `assignTechnician` + cắt an toàn thông báo 500 ký tự, sửa AI `mergeAiDraftResponse` giữ chỉnh sửa thủ công + xác minh Google Gemini API thật.
- **Các bước triển khai:** (1) Chuẩn hóa DB migration PostgreSQL & chạy kiểm thử tương thích → (2) Vá Backend security, locking, NPE & đồng bộ service → (3) Cấu hình storage bền vững & cấu hình Render/Vercel → (4) Vá Frontend `FeesPage`, `ResetPasswordPage`, `mergeAiDraftResponse`, `api.js` → (5) Kiểm thử tích hợp + test với Gemini API thật.
- **Phụ thuộc:** Phải xong mục Storage bền vững (2) và PostgreSQL migration (3) trước khi triển khai các bảng mới ở Giai đoạn 4.2.

### Giai đoạn 4.2: Bổ sung nghiệp vụ quản lý chung cư (P1)
- **Mục tiêu:** Lấp đầy các nghiệp vụ vận hành chung cư hàng tháng còn thiếu cho quy mô 60 căn hộ.
- **Danh sách chức năng:**
  1. Module ghi nhận chỉ số Điện / Nước (`USAGE`) theo kỳ & tích hợp lập hóa đơn hàng loạt.
  2. `@Scheduled` tự động chuyển hóa đơn quá hạn + thông báo nhắc nợ, và quét phản ánh quá hạn SLA theo mức độ ưu tiên.
  3. Giao diện & API Thông báo đầy đủ cho `MANAGER`, `ADMIN`, `TECHNICIAN`, `ACCOUNTANT` + đồng bộ badge header + thông báo cho Kế toán khi có thanh toán mới.
  4. Tự động ngưng hiệu lực xe khi cư dân kết thúc cư trú/hết hạn thuê + tính phí `VehicleType.OTHER` + chuẩn hóa biển số chặt.
  5. Hoàn thiện UI quản trị cư dân/tòa nhà/tài khoản: Sửa/Reset MK User, Sửa/Xóa Tòa nhà/Tầng, UI `endOwnership`/`renewTenancy`/`ownershipCertificateNo`, cho phép KTV trả việc (`RETURNED`), tách ảnh Trước/Sau sửa chữa, lọc việc KTV.
  6. Module Quản lý thiết bị tòa nhà & Lịch bảo trì định kỳ (`BuildingAsset`, `MaintenanceSchedule`, `MaintenanceLog`).
- **Các bước triển khai:** (1) Migration thêm bảng `utility_meter_readings`, `building_assets`, `maintenance_schedules`, `maintenance_logs` → (2) Triển khai Backend service & scheduler → (3) Triển khai Frontend nhập chỉ số nhanh 60 căn, lịch bảo trì & thông báo đa vai trò → (4) Kiểm thử luồng liên module tài chính & bảo trì.
- **Phụ thuộc:** Phụ thuộc Giai đoạn 4.1 hoàn tất ổn định DB & luồng phân quyền/thông báo.

### Giai đoạn 4.3: Báo cáo, thống kê và quản trị (P2)
- **Mục tiêu:** Cung cấp công cụ đối soát, in ấn chứng từ, kiểm toán và tối ưu hiệu năng truy vấn.
- **Danh sách chức năng:**
  1. Xuất PDF hóa đơn hàng tháng & phiếu thu thanh toán (kèm VietQR động).
  2. Nâng cấp Báo cáo tài chính: báo cáo công nợ theo từng căn hộ, thu theo loại phí, lọc theo kỳ, xuất Excel (`.xlsx`) & CSV chống Formula Injection.
  3. Hoàn thiện Quản trị & Audit Log: thu thập `ip_address`, bộ lọc từ khóa/đối tượng/ngày trên `SettingsLogsPage`, áp dụng động `BUILDING_NAME`, `BUILDING_ADDRESS`, `MAX_UPLOAD_SIZE_MB`, và tính năng lưu trữ Tài liệu/Nội quy tòa nhà (`building_documents`).
  4. Sửa sai lệch thống kê `TechnicianPerformance` trên Dashboard & tối ưu N+1 queries ở toàn bộ danh sách lớn + thêm tìm kiếm/phân trang cho `/resident/invoices` và `/resident/vehicles`.
- **Các bước triển khai:** (1) Bổ sung thư viện tạo PDF/Excel nhẹ phía Backend → (2) Tối ưu `@EntityGraph`/`JOIN FETCH` & sửa DTO thống kê → (3) Hoàn thiện UI Báo cáo, Audit Log, Settings & Tài liệu tòa nhà → (4) Kiểm tra tải & xuất file thực tế.
- **Phụ thuộc:** Cần dữ liệu hóa đơn `USAGE` và lịch sử bảo trì từ Giai đoạn 4.2 để báo cáo đầy đủ.

### Giai đoạn 4.4: Nâng cấp AI và tính năng thông minh (P2/P3 chọn lọc)
- **Mục tiêu:** Gia tăng giá trị tiện ích cho cư dân & kỹ thuật viên trên nền hạ tầng đã ổn định, chi phí hợp lý.
- **Danh sách chức năng:**
  1. Mở rộng HomeHub AI thêm khả năng tra cứu & hỏi đáp nội quy tòa nhà / biểu phí / hướng dẫn dịch vụ từ tài liệu chính thức của Ban quản lý (read-only).
  2. Sinh QR Code cho từng thiết bị bảo trì (KTV quét QR mở nhanh lịch sử & cập nhật bảo trì) và QR thanh toán VietQR động chuẩn theo từng hóa đơn.
  3. Hỗ trợ PWA cơ bản (`manifest.webmanifest`, icon, cài đặt trên điện thoại cho Cư dân & KTV).
  4. Chống spam AI bền vững hơn (dọn key định kỳ hoặc lưu rate-limit nhẹ trong DB nếu chạy nhiều instance).
- **Các bước triển khai:** (1) Tích hợp nguồn tài liệu nội quy vào AI context an toàn → (2) Thêm QR generator cho thiết bị/hóa đơn → (3) Cấu hình Vite PWA manifest → (4) Kiểm thử với Gemini API thật.
- **Phụ thuộc:** Phụ thuộc API tài liệu tòa nhà (4.3), module thiết bị (4.2) và xác minh Gemini API thật (4.1).

### Giai đoạn 4.5: Kiểm thử, bảo mật và hoàn thiện sản phẩm
- **Mục tiêu:** Đảm bảo chất lượng toàn hệ thống trước khi bàn giao vận hành chính thức.
- **Danh sách chức năng:**
  1. Mở rộng bộ test tích hợp Backend & E2E Playwright cho toàn bộ luồng mới (chỉ số điện nước, hóa đơn hàng loạt, bảo trì định kỳ, thông báo đa vai trò, xuất PDF/Excel).
  2. Kiểm thử bảo mật: IDOR mọi endpoint, concurrency test (`confirmPayment`, `assignTechnician`, `residency_requests`), kiểm thử tải cho quy mô 60+ căn hộ, quét secret bundle & cấu hình Production.
  3. Diễn tập sao lưu & khôi phục dữ liệu PostgreSQL Production, chuẩn hóa tài liệu hướng dẫn vận hành cho 5 vai trò.
- **Các bước triển khai:** (1) Bổ sung test cases & E2E specs → (2) Chạy full regression `./mvnw clean test`, `npm test`, `npm run build`, Playwright E2E → (3) Pentest checklist & backup/restore drill trên staging → (4) Nghiệm thu tổng thể.
- **Phụ thuộc:** Thực hiện sau khi hoàn tất 4.1–4.4.

---

## 9. Tiêu chí nghiệm thu cho từng giai đoạn

| Giai đoạn | Tiêu chí nghiệm thu bắt buộc |
|---|---|
| **4.1 — Sửa lỗi & Cốt lõi** | • Không còn tài khoản demo mật khẩu `"1"` khi chạy cấu hình Production.<br>• Upload ảnh & tài liệu cư trú tồn tại bền vững qua restart container và hiển thị đúng từ Vercel.<br>• Toàn bộ 9 hạng mục lỗi P0 đều có unit/integration test chứng minh đã vá; 0 lỗi `500` ở `updateResident`, `confirmPayment` đồng thời, `assignTechnician` đồng thời.<br>• Đã chạy test thực tế thành công luồng chat → draft → confirm với Google Gemini API thật. |
| **4.2 — Nghiệp vụ chung cư** | • Nhập được chỉ số điện/nước cho 60 căn và tạo hóa đơn hàng loạt tự động đủ 4 phương thức tính phí.<br>• Scheduler tự động chuyển `OVERDUE` hóa đơn quá hạn và cảnh báo phản ánh quá hạn SLA.<br>• Toàn bộ 5 vai trò xem và đọc được thông báo của mình trên giao diện.<br>• Kết thúc cư trú/hết hạn thuê cập nhật đúng trạng thái phương tiện liên quan; quản lý được thiết bị & lịch bảo trì định kỳ. |
| **4.3 — Báo cáo & Quản trị** | • Tải được PDF hóa đơn & phiếu thu hiển thị đúng tiếng Việt và số liệu.<br>• Xuất được Excel/CSV lọc theo kỳ tháng/năm an toàn (chống CSV Injection).<br>• Audit Log ghi nhận IP nguồn, lọc được theo từ khóa/đối tượng/ngày; cài đặt hệ thống có hiệu lực thực tế.<br>• Không còn N+1 queries nghiêm trọng trên các trang danh sách. |
| **4.4 — Nâng cấp AI & Thông minh** | • Cư dân hỏi đáp nội quy tòa nhà qua AI nhận câu trả lời bám sát tài liệu BQL, không bịa thông tin và không lộ dữ liệu riêng tư.<br>• Quét QR thiết bị mở đúng trang chi tiết/bảo trì; cài đặt được PWA trên trình duyệt di động. |
| **4.5 — Kiểm thử & Hoàn thiện** | • `./mvnw clean test`, `npm test`, `npm run build` và toàn bộ bộ Playwright E2E đạt 100% PASS.<br>• Vượt qua checklist bảo mật (RBAC, IDOR, CSRF/Cookie/CORS, Upload validation, Rate limit).<br>• Diễn tập backup & restore PostgreSQL thành công và bàn giao đủ tài liệu vận hành. |
