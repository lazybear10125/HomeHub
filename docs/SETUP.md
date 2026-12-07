# Hướng dẫn Cài đặt & Khởi chạy — BuildingCare

## 1. Yêu cầu môi trường
- **Java JDK 21**
- **MySQL 8.0** (hoặc MariaDB tương thích)
- **Node.js 20+** và **npm**
- (Tùy chọn) **Docker & Docker Compose**

---

## 2. Cách 1: Chạy bằng Docker Compose (Khuyến nghị cho môi trường mới)

1. Khởi chạy toàn bộ hệ thống (MySQL 8 + Backend Spring Boot + Frontend Nginx):
   ```bash
   docker compose up --build -d
   ```
2. Truy cập:
   - Frontend: `http://localhost:5173`
   - Backend API: `http://localhost:8080`
   - Swagger UI: `http://localhost:8080/swagger-ui.html`

> Lưu ý: Kiểm tra và thay đổi các biến môi trường trong `docker-compose.yml` trước khi triển khai thực tế.

---

## 3. Cách 2: Chạy thủ công (Local Development)

### Bước 1: Khởi tạo Database MySQL
Đăng nhập MySQL với quyền quản trị và chạy script khởi tạo:
```bash
mysql -u root -p < database/apartment_management.sql
```
Tạo user DB riêng (nếu chưa có):
```sql
CREATE USER IF NOT EXISTS 'buildingcare'@'localhost' IDENTIFIED BY 'change_me_db_password';
GRANT ALL PRIVILEGES ON buildingcare.* TO 'buildingcare'@'localhost';
FLUSH PRIVILEGES;
```

### Bước 2: Cấu hình và chạy Backend
```bash
cd backend
cp .env.example .env
# Chỉnh sửa DB_PASSWORD, JWT_SECRET, APP_SEED_PASSWORD trong .env hoặc export ra môi trường
set -a; source .env; set +a
./mvnw spring-boot:run
```
Khi `APP_SEED_ENABLED=true` và `APP_SEED_PASSWORD` được đặt, hệ thống tự động tạo dữ liệu mẫu gồm 5 vai trò (`admin`, `manager`, `accountant`, `tech1`, `tech2`, `resident1`, `resident2`) sử dụng mật khẩu bạn cấu hình trong `APP_SEED_PASSWORD`.

### Bước 3: Chạy kiểm thử Backend (JUnit + Mockito + MockMvc)
```bash
cd backend
./mvnw test
```
Bộ test chạy trên H2 chế độ MySQL (`application-test.yml`), không làm ảnh hưởng dữ liệu thật.

### Bước 4: Cấu hình và chạy Frontend
```bash
cd frontend
cp .env.example .env
npm install
npm run dev
```
Truy cập trình duyệt tại `http://localhost:5173`.
