# HomeHub · BuildingCare

Hệ thống quản lý vận hành tòa nhà chung cư toàn diện cho **Web Application** (React + Vite) và **Android Application** (Capacitor), kết hợp Backend **Java 21 + Spring Boot 3.5.x**.

---

## 1. Công nghệ & Kiến trúc

- **Web Frontend:** React 18, Vite, Tailwind CSS, React Router DOM, Axios, React Hook Form, Zod, Recharts, Lucide React, `@stomp/stompjs`.
- **Android Native Shell:** Capacitor 8 (`com.homehub.buildingcare`), Android SDK (API 24 → 36), `SecureStorage` (Android Keystore), `Camera`, `Filesystem`, `Share`, `Network`, `Keyboard`, `StatusBar`, `SplashScreen`, `LocalNotifications`, `PushNotifications`, và `HomeHubDocument` plugin mở PDF trực tiếp qua `FileProvider`.
- **Backend:** Java 21, Spring Boot 3.5.15, Spring Security + JWT (Access Token in-memory + Refresh Token rotation qua `HttpOnly` Cookie trên Web và Secure Storage trên Android), WebSocket STOMP (`/ws-chat`), Spring Data JPA, OpenPDF, Apache POI (`.xlsx`), Google Gemini AI & Google Sheets Two-Way Sync.
- **Database:** MariaDB / MySQL 8.0 (Local Development) và PostgreSQL (Production trên Render).

---

## 2. Cài đặt môi trường

### Yêu cầu tối thiểu
- **Java JDK:** 21 (`Temurin 21` hoặc tương đương)
- **Node.js:** 20+ (khuyến nghị 22.x LTS) và **npm**
- **Database:** MariaDB / MySQL 8.0 (local) hoặc PostgreSQL 15+ (production)
- **Android Build (tùy chọn khi build APK/AAB):**
  - Android SDK (`ANDROID_HOME` / `ANDROID_SDK_ROOT`, `platform-tools`, `build-tools;36.0.0`, `platforms;android-36`)
  - Gradle Wrapper đã tích hợp sẵn tại `frontend/android/gradlew`

Kiểm tra nhanh môi trường:
```bash
java -version
node -v
npm -v
echo "$ANDROID_HOME"
```

---

## 3. Cấu hình Database

### Local (MariaDB / MySQL 8.0)
1. Khởi động dịch vụ MariaDB/MySQL:
   ```bash
   sudo systemctl start mariadb
   ```
2. Tạo database và tài khoản:
   ```sql
   CREATE DATABASE IF NOT EXISTS buildingcare CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
   CREATE USER IF NOT EXISTS 'buildingcare'@'localhost' IDENTIFIED BY '<your_db_password>';
   GRANT ALL PRIVILEGES ON buildingcare.* TO 'buildingcare'@'localhost';
   FLUSH PRIVILEGES;
   ```
3. Nạp schema khởi tạo (nếu là database mới):
   ```bash
   mariadb -u root -p buildingcare < database/apartment_management.sql
   ```
   Các script migration tham chiếu nằm tại `backend/src/main/resources/db/migration/mysql/V1..V8`. Khi backend khởi động ở local (`JPA_DDL_AUTO=update`), `PostgresSchemaHardener` cũng tự kiểm tra tương thích cột nullable trên MySQL/MariaDB.

### Production (PostgreSQL)
- Backend sử dụng `PostgresSchemaHardener` tự động chạy idempotent toàn bộ script `backend/src/main/resources/db/migration/postgresql/V1..V8` (bảng `app_schema_migrations`) khi khởi động, **không xóa hay reset dữ liệu hiện có**.

---

## 4. Chạy Backend (Java 21 + Spring Boot)

1. Tạo file cấu hình từ template:
   ```bash
   cd backend
   cp .env.example .env
   ```
2. Cập nhật các biến quan trọng trong `backend/.env` (không commit file `.env`):
   - `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `DB_DRIVER`
   - `JWT_SECRET` (tối thiểu 32 bytes / Base64 mạnh trong production)
   - `CORS_ALLOWED_ORIGINS`, `FRONTEND_URL`
   - `GEMINI_API_KEY` (tùy chọn cho Trợ lý AI & OCR đồng hồ)
   - `CLOUDINARY_CLOUD_NAME`, `CLOUDINARY_API_KEY`, `CLOUDINARY_API_SECRET` (khuyến nghị bật trong production để không mất file khi restart container)
   - `GOOGLE_SHEETS_ENABLED`, `GOOGLE_SHEETS_SPREADSHEET_ID`, `GOOGLE_SERVICE_ACCOUNT_JSON` hoặc `GOOGLE_APPLICATION_CREDENTIALS` (tùy chọn)
   - `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_FROM` (cho Quên mật khẩu / kích hoạt tài khoản)
   - `APP_BOOTSTRAP_ADMIN_USERNAME`, `APP_BOOTSTRAP_ADMIN_PASSWORD`, `APP_BOOTSTRAP_ADMIN_EMAIL` (tạo Admin lần đầu khi `APP_SEED_ENABLED=false`)
3. Nạp biến môi trường và khởi chạy:
   ```bash
   cd backend
   set -a && source .env && set +a
   ./mvnw spring-boot:run
   ```
   - API: `http://localhost:8080`
   - Health check: `http://localhost:8080/api/health`
   - Swagger UI: `http://localhost:8080/swagger-ui.html`

---

## 5. Chạy Frontend (Development)

```bash
cd frontend
cp .env.example .env.local   # Nếu cần ghi đè biến local
npm install
npm run dev
```
Truy cập `http://localhost:5173`. Vite dev server tự động proxy `/api` và `/uploads` về `http://localhost:8080`.

> Lưu ý: Không bao giờ đặt `GEMINI_API_KEY`, `CLOUDINARY_API_SECRET`, hoặc Service Account credentials vào file `.env*` của Frontend.

---

## 6. Build Web Production

1. Kiểm tra biến môi trường Production tại `frontend/.env.production`:
   ```env
   VITE_APP_ENV=production
   VITE_API_BASE_URL=https://buildingcare-backend.onrender.com/api
   VITE_APP_NAME=HomeHub BuildingCare
   ```
2. Chạy unit test và build bundle production:
   ```bash
   cd frontend
   npm test
   npm run build
   ```
   Kết quả build nằm trong `frontend/dist/`.
3. Triển khai Vercel sử dụng `vercel.json` (SPA rewrite đã loại trừ `/api/*`, `/assets/*`, `/img/*`, `manifest.webmanifest`, `sw.js`).

---

## 7. Build Android (Capacitor)

Phạm vi chính thức hỗ trợ **Android (`com.homehub.buildingcare`)**.

### Đồng bộ & Build Debug APK (trỏ Backend Production)
```bash
./scripts/build-android.sh debug
```
Hoặc chạy từng bước:
```bash
cd frontend
npm run build:web
npx cap sync android
cd android
./gradlew assembleDebug --no-daemon
```
- **Đầu ra Debug APK:** `frontend/android/app/build/outputs/apk/debug/app-debug.apk`

### Build Release APK & AAB (yêu cầu Keystore hợp lệ)
1. Sao chép mẫu signing và điền thông tin keystore thực của bạn (không commit file `keystore.properties` hay `*.jks`):
   ```bash
   cp frontend/android/keystore.properties.example frontend/android/keystore.properties
   ```
   Hoặc truyền qua biến môi trường: `ANDROID_KEYSTORE_PATH`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`.
2. Build Release APK & AAB:
   ```bash
   ./scripts/build-android.sh release
   ```
   - **Release APK:** `frontend/android/app/build/outputs/apk/release/`
   - **Release AAB:** `frontend/android/app/build/outputs/bundle/release/app-release.aab`

### Cài APK lên thiết bị Android để kiểm thử
1. Bật **Developer Options** và **USB Debugging** trên thiết bị Android (hoặc khởi động Android Emulator).
2. Kiểm tra thiết bị đã kết nối và cài APK:
   ```bash
   adb devices
   adb install -r frontend/android/app/build/outputs/apk/debug/app-debug.apk
   ```

---

## 8. Kiểm thử tự động

- **Backend Unit & Integration Tests (H2 MySQL mode):**
  ```bash
  cd backend && ./mvnw test
  ```
- **Frontend Unit Tests:**
  ```bash
  cd frontend && npm test
  ```
- **Playwright End-to-End Tests (Chromium, Backend/Frontend cô lập + Gemini & Sheets stubs):**
  ```bash
  cd frontend && npm run test:e2e
  ```

---

## 9. Tài liệu chi tiết

- [Kiến trúc hệ thống](docs/ARCHITECTURE.md) & [Kiến trúc Multi-Platform](docs/MULTI_PLATFORM_ARCHITECTURE.md)
- [Đặc tả API](docs/API.md) & [Postman Collection](docs/BuildingCare.postman_collection.json)
- [Cơ sở dữ liệu](docs/DATABASE.md) & [ERD](docs/ERD.md)
- [Triển khai Vercel & Render](docs/DEPLOY_VERCEL_RENDER.md)
- [Tích hợp Google Sheets](docs/GOOGLE_SHEETS_INTEGRATION.md)
- [Vận hành & Backup Runbook](docs/HOMEHUB_OPERATIONS_AND_BACKUP_RUNBOOK.md)
