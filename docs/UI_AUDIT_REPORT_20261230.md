# Báo cáo Kiểm thử Giao diện Trực tiếp (Live UI & CRUD Audit) — HomeHub

- **Ngày kiểm thử:** 2026-12-30
- **Môi trường:** Frontend `http://127.0.0.1:5173` (Vite dev) + Backend `http://127.0.0.1:8080` (Spring Boot profile `test`, H2 in-memory + `DemoDataSeeder`)
- **Tài khoản đã kiểm tra:** `admin` (`ADMIN`), `accountant` (`ACCOUNTANT`), `resident1` (`RESIDENT`), `tech1` (`TECHNICIAN`)
- **Phạm vi:** Kiểm tra trực tiếp trên trình duyệt toàn bộ trang sidebar, modal, tab, Floating Chat Widget và thao tác **Thêm / Sửa / Xóa (CRUD)** thực tế. **Không chỉnh sửa code trong lượt kiểm tra này.**

---

## 1. Lỗi nghiêm trọng / Lỗi chức năng (Functional & Backend Bugs)

### 1.1. Kế toán — Từ chối thanh toán bị lỗi HTTP 500 (`/accountant/payments`)
- **Thao tác:** Bấm `Từ chối` trên giao dịch chờ duyệt `TT-00055` (`id: 110`), nhập lý do từ chối và xác nhận.
- **Hiện tượng trên UI:**
  - `POST /api/payments/110/reject` trả về **HTTP 500 Internal Server Error**.
  - Hiển thị toast lỗi chung `"Đã xảy ra lỗi hệ thống. Vui lòng thử lại sau"`.
  - Modal `"Từ chối thanh toán"` giữ nguyên trạng thái mở và không có thông báo lỗi inline.
- **Nguyên nhân gốc (từ log Backend):**
  - `java.lang.NullPointerException: Cannot invoke "java.lang.Long.longValue()" because "current" is null` tại `org.hibernate.engine.internal.Versioning.increment(Versioning.java:167)` khi `FinancePaymentService.rejectPayment` (dòng 224) gọi `notificationService.notifyApartmentResidents` làm Hibernate auto-flush entity `Payment` có `@Version` (`Long version`) bị `null` từ dữ liệu seed.

### 1.2. Admin — Dropdown chọn căn hộ khi Đăng ký phương tiện (`/admin/vehicles`)
- **Cho phép chọn căn hộ trống:**
  - Chọn căn hộ chưa có cư dân (`A0501`) trong modal `"Đăng ký phương tiện"` bị lỗi `POST /api/vehicles` **HTTP 400** (`"Căn hộ chưa có cư dân để gắn phương tiện"`).
  - Dropdown không lọc bỏ căn hộ trống và không hiển thị trạng thái trống/đang sử dụng để người dùng nhận biết trước.
- **Thiếu các tầng 1–4 trong dropdown:**
  - Dropdown chỉ tải 60 căn hộ bắt đầu từ tầng 5 (`A0501`–`A1204`), thiếu các căn tầng 1–4 (`A0101`–`A04xx`) dù hệ thống vẫn có phương tiện đang hoạt động ở các tầng này.

---

## 2. Lỗi giao diện, bố cục & dữ liệu hiển thị (UI / UX)

| STT | Màn hình / Khu vực | Mô tả vấn đề |
| :-: | :--- | :--- |
| 1 | Toàn hệ thống (Toast vs Chat FAB / Header) | Toast góc dưới-phải (ví dụ `"Đã phát hành thông báo"` ở `/admin/announcements`) đè lên nút `"Mở HomeHub Chat"`. Toast chào mừng góc trên-phải (`"Đăng nhập thành công!..."`) đè lên chuông thông báo và liên kết hồ sơ ở header. |
| 2 | `/resident/utility-readings` | Nút Floating Chat góc dưới-phải che khuất nút `"Sau"` của phân trang bảng. |
| 3 | `/accountant/payments` | Bảng bị tràn ngang (horizontal overflow) ở độ phân giải `1280x900` khi hiển thị các nút hành động `Duyệt` / `Từ chối`. |
| 4 | `/admin/hvac/ai-optimization` | Bảng lịch sử vận hành hiển thị mã enum thô `"SIMULATION_RESET"` thay vì nhãn tiếng Việt. |
| 5 | `/accountant/hvac/maintenance` | Bảng lịch sử bảo trì hiển thị mã enum thô `"COMPLETED"` thay vì nhãn tiếng Việt. |
| 6 | `/admin/announcements` | Có chức năng tạo thông báo mới nhưng bảng chưa có nút **Sửa** / **Xóa**. |
| 7 | `/admin/residents` | Bảng chưa có nút **Xóa** cư dân (chỉ có `Gán căn`, `Cấp/kích hoạt tài khoản`, `Lịch sử cư trú`, `Sửa`). |
| 8 | `/login` | Khi `POST /api/auth/login` trả về HTTP 401 và mở hộp thoại `"Đăng nhập thất bại"` (hiển thị cả nút `"Đã hiểu"` và `"Cancel"`), nút submit phía sau vẫn giữ trạng thái disabled `"Đang đăng nhập..."` cho tới khi đóng hộp thoại. |
| 9 | `/admin/google-sheets`, `/technician/integrations/google-sheets` | Trang và cả 5 tab load bình thường (0 lỗi API), nhưng KPI `"Hàng đợi / Lỗi"` hiển thị `0 / 69` lỗi đồng bộ lịch sử trong dữ liệu seed. |

---

## 3. Lỗi Accessibility & HTML Semantics

1. **Floating Chat Modals (`CreateConversationModal`, `RoomMembersModal`):**
   - Thiếu thuộc tính `role="dialog"`.
   - Không đóng được bằng phím `Escape`.
   - Nút đóng `X` thiếu `aria-label`.
2. **Thẻ tương tác lồng nhau (`<button>` bên trong `<a href>`):**
   - Xuất hiện tại nút hành động trên dòng bảng `/admin/complaints`, các thẻ quick-action trên Dashboard Cư dân, và `/resident/ai-assistant` (`"Chat với HomeHub AI"`).
3. **Nút icon thiếu `aria-label`:**
   - Các nút icon Sửa / Xóa trên bảng `/admin/hvac/schedules`.

---

## 4. Tổng hợp các khu vực & CRUD đã kiểm tra đạt (0 lỗi Console / API)

### 4.1. Floating Chat Widget (`admin`)
- Tải danh sách phòng, chuyển phòng, hiển thị feed tin nhắn.
- Mở và đóng `CreateConversationModal` (tab 1-1 & `"Tạo nhóm riêng"`) và `RoomMembersModal`.
- Thu gọn / đóng cửa sổ chat.
- **CRUD:** Gửi tin nhắn vào phòng `Ban quản lý`, chỉnh sửa nội dung và thu hồi tin nhắn thành công (`"Tin nhắn đã được thu hồi"`).

### 4.2. Vai trò Admin (`admin`)
- **Quản lý tòa nhà & cư dân:** `/admin/dashboard`, `/admin/floors`, `/admin/apartments` (CRUD: tạo `A0599` tầng 5 → sửa `75.5 m²` → xóa), `/admin/residents` (CRUD: tạo & sửa cư dân test), `/admin/residency-requests` (modal chi tiết & đăng ký offline), `/admin/contracts` (modal tạo & chi tiết), `/admin/vehicles` (CRUD đạt trên căn `A0502`: tạo → sửa → ngừng hoạt động; lỗi trên `A0501` như mục 1.2).
- **Vận hành & bảo trì:** `/admin/complaints`, `/admin/complaints/35`, `/admin/inspections`, `/admin/inspections/6`, `/admin/maintenance` (CRUD: tạo & sửa thiết bị bảo trì), `/admin/technicians` (modal hồ sơ).
- **Tích hợp Google Sheets:** `/admin/google-sheets` (kiểm tra cả 5 tab `OPERATIONS`, `STRUCTURE`, `CONFLICTS`, `LOGS`, `CONFIG`).
- **Smart HVAC:** Dashboard, Monitoring, Equipment List, Schedules (CRUD: tạo → sửa → xóa `"Test Audit Schedule"`), **AI Optimization** (chạy `"Phân tích môi trường"`, `"AI Đề xuất tối ưu"`, bảng `"Lịch sử tối ưu AI"` hiển thị đầy đủ dữ liệu và phân trang), HVAC Maintenance (modal tạo kế hoạch & tab Lịch sử).
- **Hệ thống:** `/admin/users`, `/admin/announcements` (CRUD: tạo mới), `/admin/documents`, `/admin/settings`, `/admin/ai-assistant`, `/admin/profile`.

### 4.3. Vai trò Kế toán (`accountant`)
- `/accountant/dashboard`, `/accountant/fees` (CRUD: tạo & sửa `AUDIT_FEE_3220`), `/accountant/utility-readings` (các tab gồm Biểu giá Điện/Nước & AI/Ảnh modal).
- `/accountant/invoices` (AI Thông báo phí, Print preview, chi tiết, CRUD: tạo `HD-202701-A0502` → sửa → hủy; tạo `HD-202702-A0502` → ghi nhận thanh toán tiền mặt `TT-4D944773`).
- `/accountant/payments` (lọc, cấu hình ngân hàng, duyệt/kiểm tra `TT-4D944773` đạt; **từ chối `TT-00055` lỗi HTTP 500** như mục 1.1).
- `/accountant/reports`, `/accountant/hvac/maintenance`, `/accountant/notifications`, `/accountant/profile`, `/accountant/integrations/google-sheets`, `/accountant/ai-assistant`.

### 4.4. Vai trò Cư dân (`resident1`)
- `/resident/dashboard`, `/resident/apartment` (Căn hộ đã xác minh, Yêu cầu cư trú, Lịch sử, modal `"Liên kết căn hộ bằng mã"` & tra cứu `A0502` tầng 5).
- `/resident/contracts`, `/resident/vehicles`, `/resident/invoices`, `/resident/utility-readings` (+ modal chi tiết).
- `/resident/complaints`, `/resident/complaints/create` (CRUD: tạo `PA-261230-A86E2` & bình luận trên `/resident/complaints/36`), `/resident/complaints/ai-assistant`.
- `/resident/documents`, `/resident/ai-assistant`, `/resident/notifications`, `/resident/profile`.

### 4.5. Vai trò Kỹ thuật viên (`tech1`)
- `/technician/dashboard` (Kanban: nhận việc `PA-35` từ `Chờ tiếp nhận` → `Đang xử lý`, mở modal `"Cập nhật / Gửi NT"`, lưu nhật ký & vật tư thành công).
- `/technician/tasks`, `/technician/maintenance`, `/technician/inspections`, `/technician/utility-readings` (kiểm tra kỳ 12/2026, modal `Chụp / AI Scan`, kỳ 01/2027).
- `/technician/hvac/equipment`, `/technician/hvac/monitoring`, `/technician/hvac/maintenance`, `/technician/integrations/google-sheets`, `/technician/ai-assistant`, `/technician/notifications`, `/technician/profile`.
