# HOMEHUB – TÍCH HỢP GOOGLE SHEETS HAI CHIỀU

## 1. Nguyên tắc kiến trúc & Bảo mật

- **PostgreSQL là nguồn dữ liệu chính (Single Source of Truth)**. Google Sheets (`HOMEHUB - BUILDING MANAGEMENT`) chỉ phục vụ theo dõi, cộng tác cập nhật trường vận hành nằm trong **allowlist**, và xuất/báo cáo tổng hợp.
- **Không đồng bộ dữ liệu nhạy cảm**: tuyệt đối loại bỏ password, password hash, JWT, refresh token, API key, Service Account JSON, số CCCD/CMND, URL/path file hợp đồng bảo mật, chứng từ giao dịch, nội dung nhạy cảm.
- **Không vượt qua quy trình nghiệp vụ**: mọi thay đổi từ Google Sheets đi qua `GoogleSheetsImportService` để kiểm tra allowlist, validate kiểu dữ liệu, kiểm tra phiên bản/xung đột, ghi `ActivityLog` (`GOOGLE_SHEETS_IMPORT`) và từ chối các thao tác nhạy cảm (đổi `status` hợp đồng, xác minh hợp đồng, chấm dứt hợp đồng, sửa số tiền/trạng thái hóa đơn, xác nhận thanh toán, sửa role/password).
- **Chịu lỗi (Fault-tolerant)**: khi chưa cấu hình Google Cloud credentials hoặc Google Sheets API tạm gián đoạn, toàn bộ chức năng cốt lõi của HomeHub vẫn hoạt động bình thường.

---

## 2. Danh sách 20 Sheet & Quyền đồng bộ hai chiều

| Sheet | Module Key | Chiều từ Sheet → HomeHub |
|---|---|---|
| `Buildings` | `BUILDINGS` | Cho phép sửa `name`, `address`, `description` |
| `Floors` | `FLOORS` | Cho phép sửa `name`, `description` |
| `Apartments` | `APARTMENTS` | Cho phép sửa `note` |
| `Residents` | `RESIDENTS` | Cho phép sửa `fullName`, `hometown` (không lộ CCCD) |
| `Apartment Relationships` | `APARTMENT_RELATIONSHIPS` | Chỉ đọc |
| `Contracts` | `CONTRACTS` | Chỉ cho phép sửa `note` (không đồng bộ file scan, cấm xác minh/chấm dứt/sửa kỳ hạn từ Sheet) |
| `Vehicles` | `VEHICLES` | Cho phép sửa `note` |
| `Fee Types` | `FEE_TYPES` | Cho phép sửa `description` |
| `Invoices` | `INVOICES` | Chỉ cho phép sửa `note` (cấm sửa tổng tiền/đã thu/còn nợ/trạng thái) |
| `Invoice Items` | `INVOICE_ITEMS` | Chỉ đọc |
| `Payments` | `PAYMENTS` | Chỉ đọc (không lộ URL biên lai, cấm xác nhận thanh toán) |
| `Complaints` | `COMPLAINTS` | Chỉ đọc |
| `Technician Tasks` | `TECHNICIAN_TASKS` | Cho phép sửa `note` |
| `Announcements` | `ANNOUNCEMENTS` | Cho phép sửa `title` |
| `Maintenance` | `MAINTENANCE` | Cho phép sửa `description` |
| `Building Assets` | `BUILDING_ASSETS` | Cho phép sửa `location`, `note` |
| `Utility Tariffs` | `UTILITY_TARIFFS` | Cho phép sửa `description` (cấm sửa đơn giá/VAT/phụ phí) |
| `Utility Readings` | `UTILITY_METER_READINGS` | Cho phép sửa `note` (cấm sửa chỉ số/tiêu thụ/trạng thái/ảnh đồng hồ) |
| `Reports` | `REPORTS` | Chỉ đọc |
| `Sync Logs` | `SYNC_LOGS` | Chỉ đọc |

---

## 3. Hướng dẫn cấu hình Google Cloud Service Account

1. Truy cập **Google Cloud Console** → tạo hoặc chọn Project.
2. Vào **APIs & Services → Library** → bật **Google Sheets API**.
3. Vào **IAM & Admin → Service Accounts** → **Create Service Account** (ví dụ `homehub-sheets-sync`).
4. Trong tab **Keys** của Service Account → **Add Key → Create new key (JSON)** và tải file JSON về máy (KHÔNG commit file này lên GitHub).
5. Mở Google Spreadsheet hiện có của bạn (không tạo mới), lấy **Spreadsheet ID** từ URL (`https://docs.google.com/spreadsheets/d/<SPREADSHEET_ID>/edit`).
6. Bấm **Share** trên Spreadsheet và chia sẻ quyền **Editor** cho địa chỉ `client_email` của Service Account.
7. Thiết lập biến môi trường trên **Render** (khuyến nghị dùng **Render Secret Files**, tuyệt đối không lưu credentials trên ổ đĩa tạm) hoặc `.env` local:
   - **Cách khuyến nghị cho Render Production (Secret File):**
     1. Trên Render Dashboard → service `buildingcare-backend` → tab **Environment** → mục **Secret Files**.
     2. Tạo Secret File tại `/etc/secrets/google-service-account.json` và dán nội dung file JSON key của Service Account vào.
     3. Thêm Environment Variables:
        ```env
        GOOGLE_SHEETS_ENABLED=true
        GOOGLE_SHEETS_SPREADSHEET_ID=<SPREADSHEET_ID>
        GOOGLE_SERVICE_ACCOUNT_EMAIL=<client_email_cua_service_account>
        GOOGLE_APPLICATION_CREDENTIALS=/etc/secrets/google-service-account.json
        GOOGLE_SHEETS_SYNC_INTERVAL=300
        GOOGLE_SHEETS_BATCH_SIZE=100
        GOOGLE_SHEETS_RETRY_LIMIT=3
        ```
   - **Hoặc cấu hình `.env` local:**
     ```env
     GOOGLE_SHEETS_ENABLED=true
     GOOGLE_SHEETS_SPREADSHEET_ID=<SPREADSHEET_ID>
     GOOGLE_SERVICE_ACCOUNT_EMAIL=<client_email_cua_service_account>
     GOOGLE_APPLICATION_CREDENTIALS=/duong/dan/an/toan/google-service-account.json
     # Hoặc dùng GOOGLE_SERVICE_ACCOUNT_JSON=<NOI_DUNG_JSON_1_DONG>
     GOOGLE_SHEETS_SYNC_INTERVAL=300
     GOOGLE_SHEETS_BATCH_SIZE=100
     GOOGLE_SHEETS_RETRY_LIMIT=3
     ```

---

## 4. API & Giao diện quản trị (`/admin/integrations/google-sheets`)

- `GET /api/integrations/google-sheets/overview` (`ADMIN, MANAGER, ACCOUNTANT, TECHNICIAN`)
- `GET /api/integrations/google-sheets/inspect` (`ADMIN, MANAGER, ACCOUNTANT, TECHNICIAN` — kiểm tra cấu trúc tab & dòng hiện có, chỉ đọc)
- `POST /api/integrations/google-sheets/ensure-tabs` (`ADMIN` — tạo bổ sung tab còn thiếu, giữ nguyên toàn bộ dữ liệu cũ)
- `PUT /api/integrations/google-sheets/config` (`ADMIN`)
- `POST /api/integrations/google-sheets/test-connection` (`ADMIN`)
- `POST /api/integrations/google-sheets/sync` (`ADMIN, MANAGER, ACCOUNTANT, TECHNICIAN` — hỗ trợ `direction`: `EXPORT`, `IMPORT`, `BIDIRECTIONAL`, lọc đúng module theo vai trò)
- `POST /api/integrations/google-sheets/retry-failed` (`ADMIN`)
- `POST /api/integrations/google-sheets/import/preview` & `/import/apply` (`ADMIN, MANAGER, ACCOUNTANT, TECHNICIAN` — kiểm tra module allowlist & quyền)
- `GET /api/integrations/google-sheets/conflicts` (`ADMIN, MANAGER`) & `POST /api/integrations/google-sheets/conflicts/{id}/resolve` (`ADMIN`)
- `GET /api/integrations/google-sheets/logs` (`ADMIN, MANAGER, ACCOUNTANT, TECHNICIAN`)
- `RESIDENT` bị chặn `HTTP 403` trên toàn bộ endpoint tích hợp.
