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

### Bước 5: Kích hoạt HomeHub AI – Smart Complaint Assistant (tùy chọn)
Cấu hình các biến môi trường **chỉ ở Backend** (`backend/.env`, không thêm tiền tố `VITE_` ở Frontend):
```env
AI_COMPLAINT_ENABLED=true
AI_PROVIDER=gemini
AI_API_KEY=<gemini-api-key-cua-ban>
AI_BASE_URL=https://generativelanguage.googleapis.com/v1beta
AI_MODEL=gemini-3.8-flash
AI_FALLBACK_MODEL=gemini-3.1-flash-lite
AI_TIMEOUT_MS=20000
AI_MAX_RETRIES=1
AI_RATE_LIMIT_MAX_REQUESTS=20
AI_RATE_LIMIT_WINDOW_SECONDS=60
```
Khi `AI_COMPLAINT_ENABLED=false` hoặc chưa có `AI_API_KEY`, cư dân vẫn gửi phản ánh bình thường qua biểu mẫu truyền thống (`/resident/complaints/create`).

### Bước 6: Chạy kiểm thử Frontend & E2E (Playwright)
```bash
cd frontend
npm test
npm run build
npm run test:e2e
```
`npm run test:e2e` tự khởi chạy Gemini HTTP stub (`127.0.0.1:19090`), Backend H2 in-memory profile `test` (`127.0.0.1:18080`) và Vite (`127.0.0.1:15173`), không tác động Database hoặc tài khoản Production.

---

## 4. Lệnh chạy nhanh mỗi ngày (bật Chatbot AI & Google Sheets)

Spring Boot **không tự đọc file `backend/.env`**. Nếu chỉ chạy `./mvnw spring-boot:run` mà chưa nạp `.env`, `GEMINI_API_KEY` sẽ bị rỗng (Chatbot AI không gọi được Gemini) và `GOOGLE_SHEETS_ENABLED` mặc định là `false`.

Mỗi lần khởi động lại máy hoặc mở terminal mới, chạy đúng các lệnh sau:

### Bước 1: Đảm bảo MariaDB / MySQL đang chạy
```bash
sudo systemctl start mariadb
# Hoặc nếu dùng MySQL:
# sudo systemctl start mysql
```

### Bước 2: Terminal 1 — Nạp `.env` và chạy Backend
```bash
cd backend && set -a && source .env && set +a && ./mvnw spring-boot:run
```
> Đảm bảo trong `backend/.env` đã có cấu hình Chatbot (`AI_ENABLED=true`, `GEMINI_API_KEY=...`) và Google Sheets (`GOOGLE_SHEETS_ENABLED=true`, `GOOGLE_SHEETS_SPREADSHEET_ID=...`, `GOOGLE_SERVICE_ACCOUNT_EMAIL=...`, `GOOGLE_APPLICATION_CREDENTIALS=...`). Xem hướng dẫn tạo credentials tại `docs/GOOGLE_SHEETS_INTEGRATION.md`.

### Bước 3: Terminal 2 — Chạy Frontend
```bash
cd frontend && npm run dev
```

Truy cập `http://localhost:5173`.
