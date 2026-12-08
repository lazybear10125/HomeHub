# Hướng dẫn Dữ liệu Mẫu (Seed Data) — BuildingCare

Tài liệu này mô tả bộ dữ liệu mẫu dùng cho môi trường phát triển và kiểm thử (`dev`/`test`) được khởi tạo tự động qua `DataInitializer` + `DemoDataSeeder`.

## 1. Cấu hình kích hoạt & Bảo vệ môi trường Production

- Bộ dữ liệu mẫu chỉ chạy khi:
  1. Profile đang chạy **không phải** `prod` hoặc `production` (`@Profile("!prod")` trên `DemoDataSeeder` và kiểm tra profile trong `DataInitializer`).
  2. Biến môi trường `APP_SEED_ENABLED=true` và `APP_SEED_PASSWORD` có giá trị khác rỗng (xem `backend/.env` / `backend/.env.example`).
- Cơ chế idempotent: `DemoDataSeeder` kiểm tra tồn tại theo khóa tự nhiên (`username`, `building.code`, `(building_id, floor_number)`, `apartment_code`, `invoice_code`, `payment_code`, `complaint.code`, `license_plate`, `announcement.title`, v.v.) nên có thể khởi động lại nhiều lần **không sinh bản ghi trùng** và **không xóa dữ liệu thật hiện có**.

## 2. Tài khoản đăng nhập & Mật khẩu thử nghiệm

Mật khẩu thử nghiệm thống nhất (đồng bộ theo [DEMO_ACCOUNTS.md](file:///home/bear/Projects/HomeHub/docs/DEMO_ACCOUNTS.md), lưu dạng BCrypt hash trong `users.password_hash`, cấu hình qua `APP_SEED_PASSWORD` trong `backend/.env`):

- **Mật khẩu chung (local dev):** `1` (không dùng mật khẩu `1` cho môi trường production; nếu chạy `docker-compose.yml` không đặt biến môi trường thì mặc định là `DemoPass@123`).

### 2.1 Tài khoản nhân sự & quản trị (5 vai trò đầy đủ)

| Username | Email | Vai trò (`RoleCode`) | Họ tên |
|---|---|---|---|
| `admin` | `admin@buildingcare.vn` | `ADMIN` | Nguyễn Quản Trị |
| `manager` | `manager@buildingcare.vn` | `MANAGER` | Trần Ban Quản Lý |
| `accountant` | `accountant@buildingcare.vn` | `ACCOUNTANT` | Lê Kế Toán |
| `tech1` | `tech1@buildingcare.vn` | `TECHNICIAN` | Phạm Kỹ Thuật |
| `tech2` | `tech2@buildingcare.vn` | `TECHNICIAN` | Hoàng Bảo Trì |

### 2.2 Tài khoản Cư dân (`RESIDENT`) tiêu biểu để kiểm thử kịch bản

Có 24 tài khoản cư dân (`resident1` → `resident24`, cùng 12 hồ sơ thành viên gia đình bổ sung):

| Username | Email | SĐT | Kịch bản kiểm thử chính |
|---|---|---|---|
| `resident1` | `resident1@buildingcare.vn` | `0902000001` | Sở hữu nhiều căn hộ: ở tại `A0101` (3 thành viên), sở hữu không cư trú `A0501` (`EMPTY`), sở hữu cho thuê `A0805` |
| `resident2` | `resident2@buildingcare.vn` | `0902000002` | Thuê căn `A0201` (`TENANT`) đồng thời sở hữu `A0702` cho `resident7` thuê |
| `resident3`, `resident4` | `resident3@buildingcare.vn`, `resident4@buildingcare.vn` | `0902000003`, `0902000004` | Đồng sở hữu 50% / 50% căn hộ `A0202` |
| `resident5`, `resident6` | `resident5@buildingcare.vn`, `resident6@buildingcare.vn` | `0902000005`, `0902000006` | Đồng sở hữu 60% / 40% căn hộ `A0603` (`resident6` không cư trú) + `resident5` sở hữu thêm `A1101` |
| `resident7` | `resident7@buildingcare.vn` | `0902000007` | Người thuê đang hoạt động tại `A0702` (có lịch sử thuê cũ `EXPIRED`) |
| `resident9` | `resident9@buildingcare.vn` | `0902000009` | Chủ hộ gia đình đông thành viên tại `A0301` (4 người cư trú, nhiều phương tiện) |
| `resident18` | `resident18@buildingcare.vn` | `0902000018` | Hồ sơ tiếp nhận trực tiếp tại BQL (`OFFLINE`) đã phê duyệt tại `A1002` |
| `resident19` | `resident19@buildingcare.vn` | `0902000019` | Có yêu cầu `OWNERSHIP` đang chờ duyệt (`PENDING`) tại `A1102` (chưa được truy cập căn hộ) |
| `resident20` | `resident20@buildingcare.vn` | `0902000020` | Có yêu cầu `OWNERSHIP` bị từ chối (`REJECTED`) kèm lý do tại `A1004` |
| `resident21` | `resident21@buildingcare.vn` | `0902000021` | Có yêu cầu `TENANCY` ở trạng thái cần bổ sung (`NEED_MORE_INFO`) tại `A1204` |
| `resident22` | `resident22@buildingcare.vn` | `0902000022` | Có yêu cầu tiếp nhận trực tiếp `OFFLINE` đang chờ duyệt (`PENDING`) tại `A0903` |
| `resident24` | `resident24@buildingcare.vn` | `0902000024` | Chủ sở hữu căn `A1205` (3 phòng ngủ, nhiều thành viên & 3 phương tiện) |

## 3. Tổng quan dữ liệu nghiệp vụ được khởi tạo

- **Tòa nhà & Căn hộ:** `Tòa A` (`code = A`), đúng **12 tầng** (`Tầng 01` → `Tầng 12`), mỗi tầng **5 căn hộ** (`01` → `05`), tổng **60 căn hộ** (`A0101` → `A1205`).
  - Phân bố diện tích theo loại căn hộ: căn `01` (1 phòng ngủ: `48.0–53.4 m²`), căn `02–04` (2 phòng ngủ: `64.5–79.0 m²`), căn `05` (3 phòng ngủ: `90.0–106.8 m²`).
  - Trạng thái: phân bổ thực tế giữa `OCCUPIED`, `EMPTY` (gồm cả căn trống chưa có chủ và căn đã có chủ sở hữu nhưng chưa cư trú như `A0501`, `A1101`, `A0404`), và `MAINTENANCE` (`A0305`, `A0904`, `A1105`).
- **Phương tiện:** Đầy đủ `MOTORBIKE`, `CAR`, `OTHER` (xe đạp điện), có căn có 3 phương tiện và có bản ghi `INACTIVE`.
- **Phí, Hóa đơn & Thanh toán:** Dữ liệu hóa đơn 3 tháng liên tiếp trên các căn hộ đang sử dụng, bao phủ đủ `PAID`, `PARTIALLY_PAID`, `UNPAID`, `OVERDUE`; giao dịch thanh toán `BANK_TRANSFER` và `CASH` ở các trạng thái `CONFIRMED`, `PENDING`, `REJECTED` (khớp chính xác `totalAmount`, `paidAmount`, `remainingAmount`).
- **Phản ánh sự cố:** 16 phản ánh bao phủ đủ cả 8 trạng thái (`PENDING`, `CONFIRMED`, `ASSIGNED`, `IN_PROGRESS`, `WAITING_RESIDENT`, `RESOLVED`, `CLOSED`, `REJECTED`), kèm phân công kỹ thuật viên, bình luận, lịch sử chuyển trạng thái và đánh giá 4–5 sao.
- **Thông báo & Yêu cầu liên kết:** Thông báo toàn tòa (`ALL_RESIDENTS`), thông báo theo căn hộ (`APARTMENT`), thông báo cá nhân (`notifications`), yêu cầu liên kết đa kênh (`ONLINE`/`OFFLINE`) và lời mời thành viên gia đình.
