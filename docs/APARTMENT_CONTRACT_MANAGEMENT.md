# HOMEHUB – QUẢN LÝ HỢP ĐỒNG CĂN HỘ (APARTMENT CONTRACT MANAGEMENT)

## 1. Kiến trúc & Phân tách nghiệp vụ

Module Quản lý Hợp đồng tách bạch rõ **Hợp đồng (`apartment_contracts`)**, **Quyền sở hữu (`apartment_owners`)** và **Quyền cư trú (`apartment_residents`)**:

- **`SALE` (Hợp đồng mua bán)**: Khi xác minh (`ACTIVE`), hệ thống liên kết người mua vào `apartment_owners` (kiểm tra tổng tỷ lệ sở hữu active ≤ 100%, không tự động xóa chủ sở hữu cũ), ghi `residency_relationship_logs`, và chỉ tạo `apartment_residents` (`OWNER`) nếu `alsoResiding = true`.
- **`RENT` (Hợp đồng thuê)**: Khi xác minh (`ACTIVE`), hệ thống liên kết người thuê vào `apartment_residents` với vai trò `TENANT` đúng `startDate`–`endDate`, cập nhật trạng thái căn hộ nếu `EMPTY → OCCUPIED`. Tuyệt đối không chuyển người thuê thành chủ sở hữu.
- **`OTHER` (Hợp đồng khác)**: Lưu trữ quản lý và lịch sử trạng thái mà không tự động tạo quan hệ sở hữu/thuê.
- **File scan bảo mật**: Chỉ chấp nhận `.pdf`, `.jpg`, `.jpeg`, `.png` qua kiểm tra MIME + magic bytes (`FileStorageService.storeProtectedContractDocument`), lưu vào Cloudinary private folder (`buildingcare-contracts`) hoặc `PRIVATE_UPLOAD_DIR/contracts`, tải về qua endpoint kiểm tra quyền. Upload file KHÔNG tự xác minh hợp đồng.

---

## 2. Trạng thái & Lịch sử (`contract_histories`)

- Trạng thái: `DRAFT` → `PENDING` ↔ `NEED_MORE_INFO` / `REJECTED` → `ACTIVE` → `EXPIRED` / `TERMINATED`.
- Tự động quét hết hạn & cảnh báo theo cấu hình `CONTRACT_ALERT_DAYS` (mặc định `30,15,7` ngày) trong `ScheduledOperationsService`, chống gửi trùng qua `last_expiry_alert_days`.
- Khi hợp đồng `RENT` hết hạn hoặc bị chấm dứt: chuyển `apartment_residents` liên kết thành `EXPIRED` / `ENDED` (giữ nguyên toàn bộ lịch sử), ngừng phương tiện gắn với cư dân rời căn nếu không còn quan hệ hợp lệ, và ghi `contract_histories` + `activity_logs`.

---

## 3. Danh sách API mới (`/api/contracts`)

| Method | Endpoint | Vai trò | Mô tả |
|---|---|---|---|
| `GET` | `/api/contracts` | `ADMIN, MANAGER` | Tìm kiếm, lọc theo căn hộ, loại, trạng thái, ngày |
| `GET` | `/api/contracts/my` | `RESIDENT` | Xem hợp đồng của cư dân / căn hộ sở hữu |
| `GET` | `/api/contracts/alerts-summary` | `ADMIN, MANAGER` | Thống kê hợp đồng sắp hết hạn, hết hạn, chờ duyệt, bị từ chối |
| `GET` | `/api/contracts/{id}` | `ADMIN, MANAGER, RESIDENT (chính chủ)` | Chi tiết hợp đồng + `histories` |
| `POST` | `/api/contracts` | `ADMIN, MANAGER` | Tạo hợp đồng mới (`DRAFT` / `PENDING`) |
| `PUT` | `/api/contracts/{id}` | `ADMIN, MANAGER` | Cập nhật hợp đồng chưa kích hoạt |
| `POST` | `/api/contracts/{id}/document` | `ADMIN, MANAGER` | Upload scan PDF/JPG/PNG bảo mật |
| `GET` | `/api/contracts/{id}/document/download` | `ADMIN, MANAGER, RESIDENT (chính chủ)` | Xem trước/tải file hợp đồng đã bảo vệ |
| `POST` | `/api/contracts/{id}/verify` | `ADMIN, MANAGER` | Xác minh hợp đồng & đồng bộ sở hữu/cư trú |
| `POST` | `/api/contracts/{id}/reject` | `ADMIN, MANAGER` | Từ chối kèm lý do bắt buộc |
| `POST` | `/api/contracts/{id}/request-more-info` | `ADMIN, MANAGER` | Yêu cầu bổ sung thông tin kèm lý do |
| `POST` | `/api/contracts/{id}/extend` | `ADMIN, MANAGER` | Gia hạn hợp đồng & cập nhật cư trú thuê |
| `POST` | `/api/contracts/{id}/terminate` | `ADMIN, MANAGER` | Chấm dứt hợp đồng kèm lý do & cập nhật cư trú |

---

## 4. Database Migration

Xem `backend/src/main/resources/db/migration/postgresql/V4__contracts_invoices_google_sheets.sql` và bản MySQL/MariaDB tương ứng: bảng `apartment_contracts`, `contract_histories`.
