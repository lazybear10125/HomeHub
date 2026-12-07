# Đặc tả Use Case — BuildingCare

## 1. Tác nhân hệ thống (5 Actors)
1. **ADMIN**: Quản trị hệ thống, tài khoản, vai trò, cấu hình chung, tài khoản ngân hàng, nhật ký hoạt động.
2. **MANAGER**: Ban quản lý vận hành tầng, căn hộ, cư dân, lịch sử cư trú, phương tiện, tiếp nhận & phân công phản ánh, kiểm duyệt kết quả, phát hành thông báo.
3. **ACCOUNTANT**: Kế toán quản lý biểu phí, lập hóa đơn đơn lẻ/hàng loạt, ghi nhận thanh toán tiền mặt, xác nhận/từ chối thanh toán chuyển khoản, theo dõi công nợ & báo cáo doanh thu.
4. **TECHNICIAN**: Nhân viên kỹ thuật tiếp nhận công việc được giao, cập nhật trạng thái xử lý, đính kèm ảnh trước/sau và báo cáo kết quả.
5. **RESIDENT**: Cư dân xem căn hộ, quản lý phương tiện cá nhân, theo dõi hóa đơn & thanh toán, gửi phản ánh, bình luận, đánh giá và nhận thông báo.

## 2. Các luồng Use Case chính

### UC-01: Xác thực & Phân quyền
- Đăng nhập (`/api/auth/login`) trả Access Token (JWT) và Refresh Token (lưu DB hash + HttpOnly cookie / token rotation).
- Từ chối đăng nhập nếu tài khoản `LOCKED` hoặc đã bị xóa mềm.
- Đăng xuất (`/api/auth/logout`) thu hồi Refresh Token trong `refresh_tokens`.
- Đổi mật khẩu (`/api/auth/change-password`) kiểm tra mật khẩu cũ bằng BCrypt.

### UC-02: Quản lý Căn hộ, Cư dân & Lịch sử cư trú
- Tạo/cập nhật tầng và căn hộ.
- Tạo hồ sơ cư dân, gắn vào căn hộ (`OWNER`, `MEMBER`, `TENANT`).
- Kết thúc cư trú (`end_date`, `active=false`) hoặc chuyển căn hộ mà vẫn giữ nguyên toàn bộ bản ghi lịch sử.
- Tự động cập nhật trạng thái căn hộ (`OCCUPIED` / `EMPTY`) khi thay đổi cư trú (nếu không ở trạng thái `MAINTENANCE`).

### UC-03: Quản lý Phương tiện
- Quản lý hoặc Cư dân đăng ký phương tiện thuộc căn hộ của mình.
- Kiểm tra không cho trùng biển số đang ở trạng thái `ACTIVE`.
- Ngừng đăng ký (`INACTIVE`) khi không còn sử dụng.

### UC-04: Phản ánh & Xử lý sự cố (State Machine chặt chẽ)
- Luồng trạng thái hợp lệ:
  - `PENDING` -> `CONFIRMED` | `REJECTED` (Manager/Admin)
  - `CONFIRMED` -> `ASSIGNED` | `REJECTED` (Manager/Admin)
  - `ASSIGNED` -> `IN_PROGRESS` (Technician được giao) hoặc `ASSIGNED` (Reassign bởi Manager)
  - `IN_PROGRESS` -> `WAITING_RESIDENT` | `RESOLVED` (Technician được giao)
  - `WAITING_RESIDENT` -> `IN_PROGRESS` | `RESOLVED` (Technician/Resident bổ sung thông tin)
  - `RESOLVED` -> `CLOSED` | `IN_PROGRESS` (Manager/Admin đóng hoặc yêu cầu xử lý lại)
- Mọi thao tác chuyển trạng thái đều ghi vào `complaint_status_history`.
- Cư dân chỉ được đánh giá (`complaint_ratings`) khi phản ánh ở trạng thái `RESOLVED` hoặc `CLOSED`.

### UC-05: Biểu phí, Hóa đơn & Thanh toán
- Tạo hóa đơn cho 1 căn hộ hoặc hàng loạt cho các căn hộ đang sử dụng theo `billing_month` + `billing_year`.
- Chặn tạo trùng hóa đơn cùng căn hộ + kỳ thanh toán.
- Lưu snapshot đơn giá vào `invoice_items`.
- Cư dân xem thông tin tài khoản nhận tiền & QR chuyển khoản với nội dung đối soát riêng (`BC-<INVOICE_CODE>`), có thể gửi yêu cầu xác nhận chuyển khoản (`PENDING`) kèm mã tham chiếu/ảnh biên lai.
- Kế toán ghi nhận thanh toán tiền mặt hoặc xác nhận/từ chối giao dịch chuyển khoản trong `@Transactional`:
  - Kiểm tra không vượt quá `remaining_amount`.
  - Kiểm tra không xác nhận lại giao dịch đã `CONFIRMED` hoặc trùng `transaction_reference`.
  - Cập nhật `paid_amount`, `remaining_amount` và trạng thái hóa đơn (`PARTIALLY_PAID` / `PAID`).
