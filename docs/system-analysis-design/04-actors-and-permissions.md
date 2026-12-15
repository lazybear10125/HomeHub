# 04. PHÂN TÍCH TÁC NHÂN VÀ PHÂN QUYỀN (ACTORS & PERMISSIONS)

Tài liệu này đối chiếu chính xác quyền truy cập ở **3 tầng kiểm soát thực tế**:
1. **Tầng Security Filter (`SecurityConfig.java`)**: `permitAll()` vs `.authenticated()`.
2. **Tầng Method Security (`@PreAuthorize`)**: chú thích tại từng Controller.
3. **Tầng Service Logic (IDOR / Data Ownership / Moderation)**: kiểm tra bản ghi có thuộc người dùng/căn hộ/nhiệm vụ hiện tại hay không.

---

## 1. Danh sách Tác nhân Hệ thống (`RoleCode` & Tác nhân ngoài)

### 1.1. Tác nhân người dùng (User Roles trong bảng `roles`)
- **`ADMIN`** (*Quản trị viên hệ thống*): Quản lý người dùng, gán vai trò, cấu hình hệ thống, xem nhật ký, kiểm tra sức khỏe tích hợp, cấu hình & xử lý xung đột Google Sheets, đồng thời có quyền thao tác ở tất cả các phân hệ quản trị/nghiệp vụ (trừ các endpoint gắn cứng `hasRole('RESIDENT')` hoặc `hasRole('TECHNICIAN')` như tạo phản ánh cư dân, cập nhật tiến độ KTV).
- **`MANAGER`** (*Ban quản lý tòa nhà*): Vận hành tòa nhà/tầng/căn hộ/cư dân, duyệt yêu cầu cư trú & hợp đồng, quản lý phương tiện, tiếp nhận/phân công/nghiệm thu phản ánh, quản lý tài sản & lịch bảo trì, lập kỳ ghi chỉ số điện nước, phát hành thông báo & tài liệu, xem báo cáo tài chính/hóa đơn/thanh toán.
- **`ACCOUNTANT`** (*Kế toán*): Quản lý danh mục loại phí (`FeeType`), biểu giá điện nước (`UtilityTariff`), xác nhận chỉ số tiêu thụ, lập/sửa/hủy hóa đơn, phát hành hóa đơn hàng loạt, duyệt/từ chối giao dịch thanh toán, quản lý tài khoản ngân hàng, xuất báo cáo CSV/XLSX/PDF/PNG, xem công nợ & đồng bộ Google Sheets khối tài chính.
- **`TECHNICIAN`** (*Nhân viên kỹ thuật*): Xem dashboard công việc, tiếp nhận/trả lại nhiệm vụ phản ánh, cập nhật trạng thái xử lý & ảnh hoàn tất, thực hiện bảo trì & ghi nhật ký thiết bị, quét AI OCR & nộp chỉ số điện/nước cho kỳ được giao, dùng AI phân tích phản ánh được giao, đồng bộ 5 module kỹ thuật trên Google Sheets.
- **`RESIDENT`** (*Cư dân*): Tự đăng ký tài khoản, xem căn hộ của mình & tra cứu căn hộ để gửi/bổ sung/hủy yêu cầu cư trú, mời thành viên/chấp nhận lời mời, xem hợp đồng, quản lý phương tiện căn hộ, xem chỉ số điện nước, xem hóa đơn & gửi chứng từ chuyển khoản, tạo phản ánh (thủ công/AI) & đánh giá 1–5 sao, đọc thông báo/tài liệu, chat & hỏi AI cá nhân.

### 1.2. Tác nhân hệ thống ngoài (External Actors)
- **Google Gemini API**: Dịch vụ LLM hội thoại phản ánh, Hỏi-Đáp tổng quát, Phân tích phản ánh và Gemini Vision OCR công tơ.
- **Google Sheets API v4**: Bảng tính đồng bộ hai chiều.
- **Cloudinary Storage API** *(tùy chọn production)*: Kho lưu ảnh công khai.
- **SMTP Mail Server**: Gửi email đặt lại mật khẩu (`PasswordResetToken`).
- **Scheduler (`ScheduledOperationsService`)**: Tác nhân thời gian thực thi 6 cron job tự động.

---

## 2. Ma trận Phân quyền Chi tiết theo Chức năng & API thực tế

> **Ký hiệu:**
> - `✓` : Toàn quyền trên tài nguyên theo API `@PreAuthorize`.
> - `✓ (Sở hữu/Giao)` : Được phép gọi endpoint nhưng Service kiểm tra quyền sở hữu dữ liệu (căn hộ đang cư trú/sở hữu active, phản ánh tự tạo, nhiệm vụ được phân công, thành viên phòng chat, v.v.).
> - `R` : Chỉ xem / đọc (`GET` / tải xuống).
> - `R (Công khai)` : Chỉ xem các bản ghi đã xuất bản (`published = true`) hoặc thông số công khai.
> - `✗` : Bị từ chối (`403 Forbidden` từ Spring Security / Service).

| Phân hệ / Chức năng | ADMIN | MANAGER | ACCOUNTANT | TECHNICIAN | RESIDENT | Ghi chú đối chiếu Backend thực tế |
|---|---|---|---|---|---|---|
| **Xác thực & Tài khoản cá nhân** | | | | | | |
| Đăng nhập / Làm mới token / Đăng xuất | `✓` | `✓` | `✓` | `✓` | `✓` | `permitAll()` trong `SecurityConfig` |
| Tự đăng ký tài khoản Cư dân | Guest | Guest | Guest | Guest | Guest | Public tạo user mang vai trò `RESIDENT` |
| Quên / Đặt lại mật khẩu (`forgot`/`reset`) | Guest | Guest | Guest | Guest | Guest | Rate-limit 3 req/300s |
| Đổi mật khẩu & xem `/api/auth/me` | `✓` | `✓` | `✓` | `✓` | `✓` | `authenticated()` |
| **Quản trị Hệ thống & Người dùng** | | | | | | |
| CRUD User, Khóa/Mở, Gán Role, Reset PW | `✓` | `✗` | `✗` | `✗` | `✗` | `@PreAuthorize("hasRole('ADMIN')")` |
| Xem danh sách Kỹ thuật viên | `✓` | `✓` | `✗` | `✗` | `✗` | `GET /api/users/technicians` |
| Xem danh sách Role (`GET /api/roles`) | `✓` | `✗` | `✗` | `✗` | `✗` | Hiện chưa gọi ở UI (`UsersPage` hardcode list) |
| Xem `GET /api/activity-logs` | `✓` | `✗` | `✗` | `✗` | `✗` | Audit hệ thống chỉ dành cho `ADMIN` |
| Xem cài đặt công khai (`/settings/public`) | `✓` | `✓` | `✓` | `✓` | `✓` | Trả tên/địa chỉ/logo tòa nhà |
| Xem tất cả cấu hình (`/api/settings`) | `✓` | `R` | `R` | `✗` | `✗` | Đọc `ADMIN`, `MANAGER`, `ACCOUNTANT` |
| Sửa cấu hình (`PUT /api/settings/{key}`) | `✓` | `✗` | `✗` | `✗` | `✗` | Chỉ `ADMIN` |
| **Dashboard & Báo cáo** | | | | | | |
| `GET /api/dashboard/admin` | `✓` | `✓` | `✗` | `✗` | `✗` | |
| `GET /api/dashboard/accountant` | `✓` | `✗` | `✓` | `✗` | `✗` | |
| `GET /api/dashboard/technician` | `✗` | `✗` | `✗` | `✓` | `✗` | `@PreAuthorize("hasRole('TECHNICIAN')")` |
| `GET /api/dashboard/resident` | `✗` | `✗` | `✗` | `✗` | `✓` | `@PreAuthorize("hasRole('RESIDENT')")` |
| Báo cáo tài chính & Xuất CSV/XLSX | `✓` | `R` | `✓` | `✗` | `✗` | `GET /api/reports/*` |
| **Tòa nhà, Tầng, Căn hộ, Cư dân & Xe** | | | | | | |
| Xem danh sách tòa nhà (`GET /api/buildings`) | `R` | `R` | `R` | `R` | `R` | `isAuthenticated()` |
| Thêm / Sửa / Xóa Tòa nhà & Tầng | `✓` | `✓` | `✗` | `✗` | `✗` | `GET /floors` mở thêm `ACCOUNTANT` |
| Xem DS Căn hộ & Chi tiết căn hộ | `R` | `R` | `R` | `✗` | `✓ (Sở hữu)` | `RESIDENT` dùng `/my` hoặc `/{id}` bị kiểm IDOR |
| Thêm / Sửa / Xóa mềm Căn hộ | `✓` | `✓` | `✗` | `✗` | `✗` | |
| Tra cứu vị trí căn hộ (`lookup*`, `directory`) | `R` | `R` | `✗` | `✗` | `R` | Phục vụ cư dân gửi yêu cầu cư trú |
| Xem & CRUD Cư dân, Gán/Chuyển/Kết thúc | `✓` | `✓` | `✗` | `✗` | `✓ (Sở hữu)` | `RESIDENT` chỉ xem `/residents/me` hoặc `/{id}` của mình |
| Gửi kích hoạt tài khoản cho cư dân offline | `✓` | `✓` | `✗` | `✗` | `✗` | `POST /api/residents/{id}/send-activation` |
| Xem & CRUD Phương tiện (`vehicles`) | `✓` | `✓` | `R` | `✗` | `✓ (Sở hữu)` | `RESIDENT` xem `/my` và CRUD xe căn hộ mình |
| **Xác thực Cư trú, Lời mời & Hợp đồng** | | | | | | |
| Gửi/Sửa lại/Hủy yêu cầu cư trú online | `✗` | `✗` | `✗` | `✗` | `✓ (Sở hữu)` | `POST /residency-requests`, `PUT .../resubmit`, `POST .../cancel` |
| Xem DS & Duyệt/Yêu cầu thêm/Từ chối/Offline | `✓` | `✓` | `✗` | `✗` | `✗` | `/api/manager/residency-requests*` |
| Upload/Tải tài liệu hồ sơ cư trú | `✓` | `✓` | `✗` | `✗` | `✓ (Sở hữu)` | Check chủ sở hữu request |
| Gia hạn thuê / Kết thúc sở hữu / Quét quá hạn | `✓` | `✓` | `✗` | `✗` | `✗` | `/api/manager/tenancies*`, `/ownerships*` |
| Tạo / Hủy lời mời thành viên | `✓` | `✓` | `✗` | `✗` | `✓ (Sở hữu)` | Chủ hộ/cư dân chính căn hộ |
| Chấp nhận lời mời (`accept`) | `✗` | `✗` | `✗` | `✗` | `✓ (Được mời)` | Kiểm tra `matchesInvitee` |
| Xem, Tạo, Sửa, Verify, Reject, Extend, Terminate Hợp đồng | `✓` | `✓` | `✗` | `✗` | `✓ (Xem/Tải)` | `RESIDENT` chỉ gọi `/my`, `/{id}`, `/document/download` của mình |
| **Loại phí, Điện Nước, Hóa đơn & Thanh toán** | | | | | | |
| Xem danh mục Loại phí (`GET /api/fees`) | `R` | `R` | `R` | `✗` | `R` | |
| Tạo / Sửa Loại phí (`POST/PUT /api/fees`) | `✓` | `✗` | `✓` | `✗` | `✗` | `MANAGER` bị chặn `403` |
| Xem chỉ số, tổng quan, báo cáo, `.xlsx` điện nước | `R` | `R` | `R` | `✗` | `✓ (Xem /my)` | KTV dùng `/my-tasks` |
| Thiết lập kỳ ghi & Khóa/Mở khóa kỳ | `✓` | `✓` | `✗` | `✗` | `✗` | `@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")` — chú ý `ACCOUNTANT` bị chặn ở Controller! |
| Quản lý Biểu giá bậc thang (CRUD `/tariffs`) | `✓` | `R` | `✓` | `✗` | `✗` | `MANAGER` chỉ xem danh sách & lịch sử |
| Quét AI công tơ (`POST .../ai-scan`) | `✓` | `✓` | `✓` | `✓ (Giao)` | `✗` | KTV kiểm tra task được giao |
| Nộp chỉ số công tơ (`technician-submit`) | `✗` | `✗` | `✗` | `✓ (Giao)` | `✗` | `hasRole('TECHNICIAN')` |
| Lưu nháp hàng loạt & Xác nhận chốt chỉ số | `✓` | `✓` | `✓` | `✗` | `✗` | `batch` & `/{id}/confirm` |
| Phát hành hóa đơn từ chỉ số điện nước | `✓` | `✗` | `✓` | `✗` | `✗` | `generate-invoices` |
| Xem hóa đơn toàn tòa / hóa đơn căn hộ | `R` | `R` | `R` | `✗` | `✓ (Sở hữu)` | `RESIDENT` dùng `/my` và `/{id}` |
| Lập/Sửa/Hủy hóa đơn, Sinh hàng loạt, Quét quá hạn | `✓` | `✗` | `✓` | `✗` | `✗` | |
| Tải Hóa đơn PDF/PNG & Phiếu thu PDF | `✓` | `✓` | `✓` | `✗` | `✓ (Sở hữu)` | IDOR check trong `FinanceService` |
| Xem danh sách Giao dịch thanh toán | `R` | `R` | `R` | `✗` | `✗` | Cư dân xem thanh toán lồng trong chi tiết hóa đơn |
| Gửi chứng từ thanh toán (`POST /api/payments`) | `✓` | `✗` | `✓` | `✗` | `✓ (Chuyển khoản)` | `RESIDENT` bị khóa `BANK_TRANSFER` & không `autoConfirm` |
| Xác nhận / Từ chối thanh toán & CRUD TK Ngân hàng | `✓` | `✗` | `✓` | `✗` | `✗` | |
| **Phản ánh, Bảo trì & Trợ lý AI** | | | | | | |
| Tạo phản ánh (Thủ công & AI Assistant) + Đánh giá | `✗` | `✗` | `✗` | `✗` | `✓ (Sở hữu)` | `@PreAuthorize("hasRole('RESIDENT')")` |
| Xem danh sách phản ánh (`GET /api/complaints`) | `✓` | `✓` | `✗` | `✗` | `✓ (Sở hữu)` | KTV xem qua `/complaint-assignments/my-tasks` |
| Xem chi tiết, Bình luận, Thêm ảnh phản ánh | `✓` | `✓` | `✗` | `✓ (Giao)` | `✓ (Sở hữu)` | `enforceReadAccess` trong `ComplaintService` |
| Xác nhận, Từ chối, Phân công, Đóng, Mở lại | `✓` | `✓` | `✗` | `✗` | `✗` | |
| Tiếp nhận, Trả lại việc & Cập nhật trạng thái xử lý | `✗` | `✗` | `✗` | `✓ (Giao)` | `✗` | `PATCH /status` gắn cứng `hasRole('TECHNICIAN')` |
| Xem Tài sản, Lịch & Ghi nhật ký bảo trì | `✓` | `✓` | `✗` | `✓` | `✗` | Chỉ `ADMIN`/`MANAGER` tạo/sửa Asset & Schedule |
| Hỏi Trợ lý AI HomeHub (`/api/ai/assistant/ask`) | `✓` | `✓` | `✓` | `✓` | `✓` | Dữ liệu context cô lập chặt theo vai trò |
| AI Phân tích phản ánh (`/complaints/{id}/analyze`) | `✓` | `✓` | `✗` | `✓ (Giao)` | `✗` | Check KTV được phân công trên phản ánh |
| **Thông báo, Tài liệu, Chat & Google Sheets** | | | | | | |
| Tạo Bảng tin (`POST /api/announcements`) | `✓` | `✓` | `✗` | `✗` | `✗` | |
| Xem Bảng tin & Quản lý Thông báo cá nhân | `✓` | `✓` | `✓` | `✓` | `✓` | Lọc theo `targetType`/`userId` |
| Xem & Tải Tài liệu tòa nhà (`GET /api/documents*`) | `✓` | `✓` | `R (Công khai)` | `R (Công khai)` | `R (Công khai)` | Nháp chỉ hiện cho `ADMIN`, `MANAGER` |
| Upload / Xóa Tài liệu tòa nhà | `✓` | `✓` | `✗` | `✗` | `✗` | |
| Chat REST & WebSocket STOMP (`/api/chat/*`, `/ws-chat`) | `✓` | `✓` | `✓` | `✓` | `✓` | Kiểm tra thành viên phòng, `isBanned`, `isRestricted`, `memberRole`, `ChatUserBlock` |
| Google Sheets: Config, Test, Ensure tabs, Retry, Resolve | `✓` | `✗` | `✗` | `✗` | `✗` | Chỉ `ADMIN` |
| Google Sheets: Inspect, Sync, Import Preview/Apply, Logs | `✓` (20) | `✓` (13) | `✓` (7) | `✓` (5) | `✗` | Lọc module theo `GoogleSheetsMappingService` |
| Google Sheets: Xem xung đột (`conflicts`) | `✓` | `✓` | `✗` | `✗` | `✗` | Chỉ `ADMIN` được resolve |
| Kiểm tra sức khỏe Tích hợp (`/api/integrations/*`) | `✓` | `✗` | `✗` | `✗` | `✗` | Chỉ `ADMIN` (chưa nối UI Frontend) |
| Upload ảnh chung (`POST /api/files/upload`) | `✓` | `✓` | `✓` | `✓` | `✓` | `isAuthenticated()` |

---

## 3. Cơ chế Kiểm soát Sở hữu Dữ liệu (IDOR Prevention) tại Service

HomeHub không chỉ kiểm tra vai trò (RBAC) ở Controller mà thực thi **chống truy cập trái phép theo ID đối tượng (IDOR)** trong từng Service:

1. **Căn hộ & Cư dân (`BuildingService`)**:
   - `requireResidentApartmentAccess(userId, apartmentId)`: Kiểm tra User có hồ sơ `Resident` liên kết và tồn tại bản ghi `ACTIVE` trong `apartment_residents` hoặc `apartment_owners` cho đúng `apartmentId`.
   - `getResidentById(id)`: Nếu caller là `RESIDENT` (không phải `ADMIN`/`MANAGER`), bắt buộc `resident.getUser().getId().equals(currentUserId)`.
2. **Tài chính (`FinanceService`)**:
   - `getInvoiceById`, `createPayment`, `exportInvoicePdf`, `exportInvoicePng`, `exportPaymentReceiptPdf`: Khi `isResidentOnly()` = true (`RESIDENT` không kiêm staff role), đều gọi `buildingService.requireResidentApartmentAccess(userId, invoice.getApartment().getId())`.
   - `createPayment`: ép buộc `PaymentMethod.BANK_TRANSFER` và bỏ qua mọi cờ `autoConfirm` nếu người gọi là cư dân.
3. **Phản ánh (`ComplaintService`)**:
   - `searchComplaints`: Nếu `isResidentOnly()`, cưỡng bức lọc theo `residentId` hoặc căn hộ active của cư dân.
   - `enforceReadAccess(complaint)`: Chỉ cho qua nếu là `ADMIN`/`MANAGER`, `TECHNICIAN` có bản ghi trong `complaint_assignments`, hoặc `RESIDENT` là người tạo hoặc thuộc căn hộ của phản ánh.
   - `acceptTask`, `returnTask`, `updateStatusByTechnician`: Khớp `assignment.getTechnician().getId().equals(currentUserId)` và `assignment.isCurrent() == true`.
   - `submitRating`: Khớp `complaint.getResident().getId().equals(currentResidentId)`.
4. **Hợp đồng & Cư trú (`ContractService`, `ResidencyVerificationService`)**:
   - `ContractService.enforceReadAccess`: `RESIDENT` chỉ xem/tải được hợp đồng nếu là `signerResident` hoặc `ApartmentOwner` active của căn hộ đó.
   - `ResidencyVerificationService`: `ResidencyRequest` chỉ cho người tạo (cư dân `resident.id` hoặc `submittedByUser.id`) xem chi tiết, upload tài liệu, resubmit, cancel hoặc tải document của chính request đó; lời mời `acceptInvitation` kiểm tra `matchesInvitee` (SĐT/email/user).
5. **Chat & WebSocket (`ChatRoomService`, `ChatMessageService`, `WebSocketAuthChannelInterceptor`)**:
   - STOMP `SUBSCRIBE /topic/chat.room.{roomId}` xác thực tại tầng Channel Interceptor rằng user là thành viên `isActive = true` và `isBanned = false` trước khi cho phép nghe kênh phòng chat.
   - REST tải file đính kèm `GET /api/chat/attachments/{attachmentId}/download` kiểm tra membership trên `att.getRoomId()`, trạng thái thu hồi/xóa mềm và quyền moderator/sender trên sửa/xóa/thu hồi/ghim.
6. **Trợ lý AI (`HomeHubAiService`)**:
   - Context dữ liệu nạp vào prompt cho `RESIDENT` chỉ truy vấn `myApartments`, `myInvoices`, `myReadings`, `myVehicles`, `myComplaints`, `myContracts` và `searchVisibleAnnouncements`. Không bao giờ nạp danh sách cư dân/hóa đơn căn hộ khác hay PII hệ thống.
