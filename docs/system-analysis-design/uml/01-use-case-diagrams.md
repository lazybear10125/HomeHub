# UML 01 – SƠ ĐỒ USE CASE (USE CASE DIAGRAMS & HƯỚNG DẪN STARUML)

> **Quy ước chuẩn UML trong tài liệu này (tuyệt đối không dùng tùy tiện):**
> - **Association (`——`):** Kết nối trực tiếp giữa Actor và Use Case mà Actor chủ động khởi phát hoặc tham gia.
> - **`<<include>>` (`- - ->`, mũi tên hướng từ Use Case gốc sang Use Case được bao gồm):** Hành vi **bắt buộc** luôn được thực thi như một phần con của Use Case gốc (ví dụ: *Kiểm tra quyền sở hữu căn hộ*, *Xác thực JWT / Kiểm tra phiên*, *Ghi nhật ký hoạt động*, *Gửi thông báo*).
> - **`<<extend>>` (`- - ->`, mũi tên hướng từ Use Case mở rộng VỀ Use Case gốc):** Hành vi **tùy chọn / có điều kiện**, chỉ xảy ra ở một nhánh nhất định (ví dụ: *Soạn phản ánh bằng Trợ lý AI* mở rộng cho *Gửi phản ánh*, *Quét ảnh công tơ bằng AI Vision OCR* mở rộng cho *Ghi nhận chỉ số điện/nước*, *Xuất Hóa đơn PDF/PNG* mở rộng cho *Xem chi tiết hóa đơn*).
> - **Generalization (`——▷`, mũi tên tam giác rỗng):** Quan hệ kế thừa giữa Actor (ví dụ: `ADMIN`, `MANAGER`, `ACCOUNTANT`, `TECHNICIAN`, `RESIDENT` kế thừa từ Actor trừu tượng `Authenticated User`) hoặc giữa Use Case chuyên biệt và Use Case tổng quát.

---

## SƠ ĐỒ 1: USE CASE TỔNG THỂ HỆ THỐNG HOMEHUB (`UC_Overall_HomeHub`)

### 1. Thông tin StarUML
- **Tên sơ đồ trong StarUML:** `UC_00_Overall_System` (`UMLUseCaseDiagram`)
- **Mục đích:** Toàn cảnh các phân hệ nghiệp vụ trong `System Boundary: HomeHub (BuildingCare) System` và mối tương tác với 5 vai trò người dùng cùng các dịch vụ ngoài.
- **Tác nhân (Actors):**
  - Primary Actors: `Guest`, `Authenticated User` (Abstract), `RESIDENT`, `TECHNICIAN`, `ACCOUNTANT`, `MANAGER`, `ADMIN`.
  - Secondary / External Actors (đặt bên phải System Boundary): `Google Gemini API`, `Google Sheets API`, `SMTP Mail Server`, `Cloudinary Storage` *(Optional)*, `Scheduler (Cron)`.
- **Quan hệ Generalization giữa Actor:**
  - `ADMIN ——▷ Authenticated User`
  - `MANAGER ——▷ Authenticated User`
  - `ACCOUNTANT ——▷ Authenticated User`
  - `TECHNICIAN ——▷ Authenticated User`
  - `RESIDENT ——▷ Authenticated User`

### 2. Sơ đồ minh họa cấu trúc tổng thể

```mermaid
flowchart LR
    Guest([Guest])
    AuthUser([Authenticated User])
    ADMIN([ADMIN]) --> AuthUser
    MANAGER([MANAGER]) --> AuthUser
    ACCOUNTANT([ACCOUNTANT]) --> AuthUser
    TECHNICIAN([TECHNICIAN]) --> AuthUser
    RESIDENT([RESIDENT]) --> AuthUser

    subgraph HomeHub["System Boundary: HomeHub (BuildingCare)"]
        UC_Auth["Đăng ký / Đăng nhập / Quên MK"]
        UC_Profile["Quản lý Phiên & Đổi mật khẩu"]
        UC_UserAdmin["Quản lý Người dùng, Vai trò & Cài đặt"]
        UC_Building["Quản lý Tòa nhà, Tầng, Căn hộ & Cư dân"]
        UC_Residency["Xác thực Cư trú, Lời mời & Hợp đồng"]
        UC_Vehicle["Quản lý Phương tiện"]
        UC_Utility["Quản lý Biểu giá, Kỳ ghi & Chỉ số Điện/Nước"]
        UC_Finance["Quản lý Biểu phí, Hóa đơn & Thanh toán"]
        UC_Complaint["Quản lý Phản ánh & Phân công Kỹ thuật"]
        UC_Maintenance["Quản lý Tài sản & Bảo trì Phòng ngừa"]
        UC_Comm["Bảng tin, Thông báo & Tài liệu Tòa nhà"]
        UC_Chat["Chat Thời gian thực (REST + STOMP)"]
        UC_AiAsk["Hỏi đáp Trợ lý AI HomeHub"]
        UC_GS["Đồng bộ Google Sheets 2 chiều"]
    end

    Gemini(["Google Gemini API"])
    GSheets(["Google Sheets API"])
    SMTP(["SMTP Mail Server"])

    Guest --- UC_Auth
    AuthUser --- UC_Profile
    AuthUser --- UC_Comm
    AuthUser --- UC_Chat
    AuthUser --- UC_AiAsk

    ADMIN --- UC_UserAdmin
    MANAGER --- UC_Building
    MANAGER --- UC_Residency
    MANAGER --- UC_Vehicle
    MANAGER --- UC_Complaint
    MANAGER --- UC_Maintenance
    ACCOUNTANT --- UC_Utility
    ACCOUNTANT --- UC_Finance
    TECHNICIAN --- UC_Complaint
    TECHNICIAN --- UC_Maintenance
    TECHNICIAN --- UC_Utility
    RESIDENT --- UC_Residency
    RESIDENT --- UC_Vehicle
    RESIDENT --- UC_Finance
    RESIDENT --- UC_Complaint

    UC_AiAsk --- Gemini
    UC_Complaint --- Gemini
    UC_Utility --- Gemini
    UC_GS --- GSheets
    UC_Auth --- SMTP
```

---

## SƠ ĐỒ 2: USE CASE RIÊNG CHO `ADMIN` (`UC_01_Admin`)

### 1. Danh sách Use Case & Quan hệ chính xác
- **System Boundary:** `HomeHub - Admin Workspace`
- **Actor:** `ADMIN` (chính), `SMTP Mail Server`, `Google Gemini API`, `Google Sheets API` (phụ).
- **Use Cases của `ADMIN` (Association trực tiếp):**
  1. `UC-A01`: Xem Dashboard Quản trị (`/admin/dashboard`)
  2. `UC-A02`: Quản lý Tài khoản Người dùng (`Tìm kiếm`, `Tạo`, `Sửa`, `Khóa/Mở`, `Gán Role`, `Cấp Reset MK`)
  3. `UC-A03`: Quản lý Cấu hình Hệ thống (`PUT /api/settings/{key}`) & Xem Nhật ký Hoạt động (`GET /api/activity-logs`)
  4. `UC-A04`: Kiểm tra Sức khỏe Tích hợp (`/api/integrations/status`, `/test-all` – *API-only*)
  5. `UC-A05`: Cấu hình & Giải quyết Xung đột Google Sheets (`PUT config`, `test-connection`, `ensure-tabs`, `retry-failed`, `resolve conflict`)
  6. `UC-A06`: Thừa hưởng toàn quyền vận hành của `MANAGER` & `ACCOUNTANT` trên các phân hệ: Tòa nhà/Căn hộ/Cư dân, Cư trú & Hợp đồng, Phương tiện, Biểu phí, Biểu giá & Kỳ ghi Điện nước, Hóa đơn & Thanh toán, Phản ánh (trừ tạo/đánh giá của `RESIDENT` & `PATCH /status` của `TECHNICIAN`), Bảo trì, Thông báo, Tài liệu, Chat & Trợ lý AI.
- **Quan hệ `<<include>>` / `<<extend>>`:**
  - `UC-A02 (Khóa tài khoản)` `<<include>>` `Thu hồi toàn bộ Refresh Token`
  - `UC-A02 (Gán vai trò)` `<<include>>` `Đồng bộ thành viên phòng Chat mặc định`
  - `UC-A02 (Cấp Reset MK)` `<<extend>>` → `UC-A02 (Quản lý Người dùng)` (hoặc kết nối `SMTP Mail Server` nếu mail bật)
  - `UC-A05 (Cấu hình Google Sheets)` `<<extend>>` ← `Kiểm tra kết nối & Tạo Tab thiếu (ensure-tabs)`
  - `UC-A03` / `UC-A02` / `UC-A05` `<<include>>` `Ghi ActivityLog`

---

## SƠ ĐỒ 3: USE CASE RIÊNG CHO `MANAGER` (`UC_02_Manager`)

### 1. Danh sách Use Case & Quan hệ chính xác
- **System Boundary:** `HomeHub - Manager Workspace`
- **Actor:** `MANAGER` (chính), `Google Gemini API`, `Google Sheets API` (phụ).
- **Use Cases của `MANAGER`:**
  1. `UC-M01`: Xem Dashboard Quản lý & Báo cáo Tài chính (chỉ đọc báo cáo/hóa đơn/thanh toán/loại phí)
  2. `UC-M02`: Quản lý Tòa nhà, Tầng & Căn hộ (CRUD + xóa mềm căn hộ)
  3. `UC-M03`: Quản lý Hồ sơ Cư dân, Gán/Chuyển/Kết thúc cư trú & Kích hoạt tài khoản
  4. `UC-M04`: Thẩm định Yêu cầu Cư trú Online, Tiếp nhận Offline & Gia hạn/Kết thúc Sở hữu
  5. `UC-M05`: Quản lý Hợp đồng Căn hộ (`Tạo`, `Sửa`, `Upload scan`, `Verify`, `Request More Info`, `Reject`, `Extend`, `Terminate`)
  6. `UC-M06`: Quản lý Phương tiện
  7. `UC-M07`: Lập Kỳ ghi & Khóa/Mở khóa Kỳ ghi Điện Nước; Xem & Xác nhận Chỉ số Điện Nước
  8. `UC-M08`: Tiếp nhận, Từ chối, Phân công KTV, Nghiệm thu Đóng/Mở lại Phản ánh
  9. `UC-M09`: Quản lý Tài sản Tòa nhà, Mã QR & Lịch Bảo trì Phòng ngừa
  10. `UC-M10`: Phát hành Thông báo Tòa nhà & Quản lý Kho Tài liệu Nội quy
  11. `UC-M11`: Tham gia & Kiểm duyệt Phòng Chat mặc định (`restrict`), Đồng bộ 13 module Google Sheets & Hỏi Trợ lý AI
- **Quan hệ `<<include>>` & `<<extend>>` chuẩn:**
  - `UC-M04 (Phê duyệt yêu cầu cư trú)` `<<include>>` `Cập nhật Apartment thành OCCUPIED`
  - `UC-M04 (Phê duyệt yêu cầu cư trú)` `<<include>>` `Đồng bộ phòng Chat Cư dân`
  - `UC-M05 (Verify hợp đồng)` `<<include>>` `Tự động liên kết ApartmentOwner / ApartmentResident`
  - `UC-M05 (Terminate hợp đồng)` `<<include>>` `Kết thúc cư trú & Vô hiệu hóa xe liên kết`
  - `UC-M08 (Phân tích phản ánh bằng AI)` `<<extend>>` → `UC-M08 (Xem chi tiết Phản ánh)` (kết nối `Google Gemini API`)
  - `UC-M08 (Đóng/Mở lại phản ánh)` `<<extend>>` → `UC-M08 (Quản lý Phản ánh)` (chỉ thực hiện khi phản ánh ở `RESOLVED`)
- **Lưu ý phân quyền:** Không vẽ cho `MANAGER` các Use Case `Tạo/Sửa FeeType`, `Lập/Hủy Hóa đơn`, `Duyệt/Từ chối Thanh toán`, `Quản lý User/Settings`.

---

## SƠ ĐỒ 4: USE CASE RIÊNG CHO `ACCOUNTANT` (`UC_03_Accountant`)

### 1. Danh sách Use Case & Quan hệ chính xác
- **System Boundary:** `HomeHub - Accountant Workspace`
- **Actor:** `ACCOUNTANT` (chính), `Google Gemini API`, `Google Sheets API` (phụ).
- **Use Cases của `ACCOUNTANT`:**
  1. `UC-AC01`: Xem Dashboard Kế toán & Xuất Báo cáo Tài chính (`.csv`, `.xlsx`)
  2. `UC-AC02`: Tạo & Cập nhật Danh mục Loại phí (`FeeType`)
  3. `UC-AC03`: Quản lý Biểu giá Điện/Nước bậc thang/cố định (`UtilityTariff`) & Xem lịch sử sửa giá
  4. `UC-AC04`: Xem/Nhập hàng loạt & Xác nhận Chỉ số Điện Nước (tính tiền bậc thang & phát hiện bất thường)
  5. `UC-AC05`: Tạo Hóa đơn lẻ, Phát hành Hóa đơn Hàng loạt (`generate-batch` & `generate-invoices` điện nước), Sửa, Hủy & Quét Quá hạn
  6. `UC-AC06`: Xuất Hóa đơn PDF/PNG & Phiếu thu PDF
  7. `UC-AC07`: Ghi nhận Thanh toán trực tiếp (`autoConfirm`), Xác nhận / Từ chối Chứng từ Chuyển khoản của Cư dân
  8. `UC-AC08`: Quản lý Tài khoản Ngân hàng Thu hộ (`PaymentAccount` cho VietQR)
  9. `UC-AC09`: Đồng bộ 7 module Tài chính lên Google Sheets, Hỏi Trợ lý AI & Chat nội bộ
- **Quan hệ `<<include>>` & `<<extend>>`:**
  - `UC-AC05 (Phát hành hóa đơn điện nước)` `<<include>>` `Đánh dấu UtilityMeterReading thành BILLED`
  - `UC-AC07 (Xác nhận thanh toán)` `<<include>>` `Cập nhật công nợ & trạng thái Hóa đơn (PAID/PARTIALLY_PAID)`
  - `UC-AC06 (Xuất PDF/PNG Hóa đơn)` `<<extend>>` → `UC-AC05 (Quản lý Hóa đơn)`
  - `UC-AC04 (Xử lý chỉ số giảm bất thường)` `<<extend>>` → `UC-AC04 (Xác nhận chỉ số công tơ)` (kích hoạt khi `consumption < 0`)
- **Lưu ý phân quyền thực tế:** Trong Controller hiện tại, `Tạo/Khóa kỳ ghi chỉ số điện nước` chỉ mở cho `ADMIN`, `MANAGER`, nên không gắn `ACCOUNTANT` với Use Case đó.

---

## SƠ ĐỒ 5: USE CASE RIÊNG CHO `TECHNICIAN` (`UC_04_Technician`)

### 1. Danh sách Use Case & Quan hệ chính xác
- **System Boundary:** `HomeHub - Technician Workspace`
- **Actor:** `TECHNICIAN` (chính), `Google Gemini API`, `Google Sheets API` (phụ).
- **Use Cases của `TECHNICIAN`:**
  1. `UC-T01`: Xem Dashboard Kỹ thuật viên
  2. `UC-T02`: Xem danh sách Nhiệm vụ Phản ánh được giao (`/my-tasks`)
  3. `UC-T03`: Tiếp nhận (`Accept`) hoặc Trả lại (`Return`) Nhiệm vụ Phản ánh
  4. `UC-T04`: Cập nhật Tiến độ Xử lý Phản ánh (`IN_PROGRESS`, `WAITING_RESIDENT`, `RESOLVED`) kèm Ảnh sau sửa & Bình luận
  5. `UC-T05`: Dùng AI Phân tích Phản ánh được phân công (`/complaints/{id}/analyze`)
  6. `UC-T06`: Xem Tài sản, Lịch bảo trì & Ghi Nhật ký Bảo trì Thiết bị (`POST /api/maintenance/logs`)
  7. `UC-T07`: Xem Nhiệm vụ Ghi Chỉ số & Nộp Chỉ số Công tơ Điện/Nước (`technician-submit`)
  8. `UC-T08`: Quét ảnh Công tơ bằng AI Vision OCR (`ai-scan`)
  9. `UC-T09`: Chat nội bộ/phòng kỹ thuật, Đọc Tài liệu công khai/Thông báo, Hỏi Trợ lý AI & Đồng bộ 5 module kỹ thuật lên Google Sheets
- **Quan hệ `<<include>>` & `<<extend>>`:**
  - `UC-T03`, `UC-T04`, `UC-T05`, `UC-T07` `<<include>>` `Kiểm tra phân công hợp lệ của Kỹ thuật viên`
  - `UC-T08 (Quét AI OCR công tơ)` `<<extend>>` → `UC-T07 (Nộp chỉ số công tơ)`
  - `UC-T05 (AI Phân tích phản ánh)` `<<extend>>` → `UC-T02 (Xem chi tiết nhiệm vụ)`
  - `UC-T06 (Ghi nhật ký bảo trì)` `<<include>>` `Tự động tính lại nextDueDate cho Lịch bảo trì` (nếu gắn `scheduleId`)

---

## SƠ ĐỒ 6: USE CASE RIÊNG CHO `RESIDENT` (`UC_05_Resident`)

### 1. Danh sách Use Case & Quan hệ chính xác
- **System Boundary:** `HomeHub - Resident Portal & Mobile App`
- **Actor:** `RESIDENT` (chính), `Google Gemini API` (phụ).
- **Use Cases của `RESIDENT`:**
  1. `UC-R01`: Xem Dashboard Cư dân & Tổng quan Căn hộ của tôi
  2. `UC-R02`: Tra cứu Căn hộ, Nộp / Bổ sung / Hủy Yêu cầu Xác thực Cư trú & Upload Giấy tờ
  3. `UC-R03`: Gửi, Hủy hoặc Chấp nhận Lời mời Thành viên Căn hộ (`ResidentInvitation`)
  4. `UC-R04`: Xem Hợp đồng Căn hộ của mình & Tải bản PDF hợp đồng
  5. `UC-R05`: Đăng ký, Cập nhật & Hủy Phương tiện cho Căn hộ của mình
  6. `UC-R06`: Xem Chỉ số Điện/Nước tiêu thụ hàng tháng (`/api/utility-readings/my`)
  7. `UC-R07`: Xem Hóa đơn, Tải Hóa đơn PDF/PNG & Gửi Chứng từ Chuyển khoản Thanh toán + Tải Phiếu thu PDF
  8. `UC-R08`: Tạo Phản ánh Sự cố Thủ công & Đính kèm ảnh hiện trường
  9. `UC-R09`: Soạn & Gửi Phản ánh qua Trợ lý AI Hội thoại (`/api/ai/complaints/*`)
  10. `UC-R10`: Theo dõi tiến độ, Bình luận, Yêu cầu Mở lại (qua BQL? - *Wait: UI `ComplaintDetailPage` có nút gửi comment/rating, chỉ BQL mới gọi `/reopen`*) & Đánh giá 1–5 sao khi Phản ánh xong
  11. `UC-R11`: Đọc Bảng tin Thông báo, Tài liệu Nội quy Công khai, Chat (Cộng đồng/Tầng/1-1/Nhóm) & Hỏi Trợ lý AI cá nhân
- **Quan hệ `<<include>>` & `<<extend>>`:**
  - `UC-R04`, `UC-R05`, `UC-R07`, `UC-R08`, `UC-R09` `<<include>>` `Kiểm tra quyền sở hữu/cư trú Căn hộ (IDOR Guard)`
  - `UC-R09 (Soạn phản ánh bằng AI)` `<<extend>>` → `UC-R08 (Tạo phản ánh)` *(hoặc vẽ thành 2 Use Case con cùng trỏ sang `<<include>> Lưu hồ sơ Phản ánh`)*
  - `UC-R10 (Đánh giá chất lượng 1–5 sao)` `<<extend>>` → `UC-R10 (Theo dõi chi tiết Phản ánh)` *(chỉ mở rộng khi trạng thái đạt `RESOLVED`/`CLOSED` và chưa đánh giá)*
  - `UC-R07 (Gửi chứng từ chuyển khoản)` `<<include>>` `Upload ảnh chứng từ`

---

## HƯỚNG DẪN TỪNG BƯỚC VẼ TRÊN STARUML

1. **Tạo Diagram:** Chuột phải vào Model → `Add Diagram` → chọn **`Use Case Diagram`**.
2. **Tạo System Boundary:** Chọn công cụ **`UseCase Subject`** trên Toolbox, kéo thành hình chữ nhật lớn và đặt tên chính xác (ví dụ `HomeHub (BuildingCare) System`).
3. **Tạo Actor:**
   - Chọn **`Actor`** đặt ngoài System Boundary (trái cho người dùng, phải cho External Systems như `Google Gemini API`, `Google Sheets API`, `SMTP Mail Server`).
   - Trên sơ đồ Tổng thể, dùng **`Generalization`** kéo từ `ADMIN`, `MANAGER`, `ACCOUNTANT`, `TECHNICIAN`, `RESIDENT` về `Authenticated User` (chỉnh `isAbstract = true` trong Properties của `Authenticated User`).
4. **Tạo Use Case & Association:** Kéo **`Use Case`** vào bên trong `UseCase Subject`. Nối Actor với Use Case bằng **`Association`** (tắt mũi tên điều hướng nếu cần sạch theo chuẩn UML).
5. **Tạo `<<include>>` và `<<extend>>` đúng chiều:**
   - Chọn **`Include`**: kéo từ **Use Case chính** → **Use Case con bắt buộc**.
   - Chọn **`Extend`**: kéo từ **Use Case mở rộng (tùy chọn)** → **Use Case chính được mở rộng** *(lỗi phổ biến nhất là kéo ngược chiều Extend từ Use Case chính ra ngoài!)*. Có thể điền `Extension Point` (ví dụ `status == RESOLVED`) trên Use Case gốc.
6. **Lỗi thường gặp cần tránh:**
   - Không gán nhầm quyền (ví dụ kéo `RESIDENT` vào duyệt thanh toán hay kéo `MANAGER` vào tạo loại phí `FeeType`).
   - Không dùng `<<include>>` cho các nhánh tùy chọn (như AI OCR hay Xuất PDF) — phải dùng `<<extend>>`.
   - Không vẽ Use Case mà không có System Boundary.
