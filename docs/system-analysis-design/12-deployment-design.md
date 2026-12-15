# 12. THIẾT KẾ TRIỂN KHAI (DEPLOYMENT DESIGN)

Tài liệu mô tả cấu hình triển khai thực tế của HomeHub theo từng môi trường, phân biệt rõ phần **đã cấu hình sẵn trong repository**, **đã build kiểm chứng cục bộ** và **phần vận hành trên cloud chưa kiểm thử live**.

---

## 1. Tổng quan Môi trường Triển khai

| Môi trường | Web Frontend | Backend API | Database | File Storage | Trạng thái kiểm chứng |
|---|---|---|---|---|---|
| **Local Dev** | Vite Dev Server (`:5173`, proxy `/api`) | Spring Boot Maven (`:8080`) | PostgreSQL / MySQL / H2 | Local `uploads/` & `private-uploads/` | Đã chạy & kiểm chứng (`mvn test`, `npm test`, Playwright E2E) |
| **Local Docker** (`docker-compose.yml`) | Nginx (`:5173 -> 80`) phục vụ SPA build | Container Dockerfile (`:8080`, Spring profile `prod`?) | `mysql:8.0` (`:3306`, init `apartment_management.sql`) | Volume `backend_uploads` | Cấu hình sẵn trong `docker-compose.yml` |
| **Production Web + API** (`vercel.json` + `render.yaml`) | **Vercel** (`frontend/dist`, CDN HTTPS) | **Render Web Service** (Docker, Spring profile `render`) | **Render Managed PostgreSQL** (`buildingcare-db`) | Local container disk hoặc **Cloudinary** HTTPS | Cấu hình sẵn trong `render.yaml` & `vercel.json`; chưa deploy live trong phiên cục bộ |
| **Mobile Android** | Bundled static `frontend/dist` trong Capacitor WebView | Gọi tới Render Production Backend (`VITE_API_BASE_URL`) | Dùng chung DB Backend | Ghi tạm `Cache`/`Documents/HomeHub` trên máy Android | Đã build & verify `app-debug.apk` (`10,554,788` bytes); AAB release chờ keystore |

---

## 2. Cấu hình Chi tiết từng Nền tảng

### 2.1. Vercel – Web Frontend Production (`vercel.json`, `frontend/vercel.json`)
- **Build pipeline:** `installCommand: "cd frontend && npm ci"`, `buildCommand: "cd frontend && npm run build"`, `outputDirectory: "frontend/dist"`.
- **SPA Fallback Routing (`rewrites`):** Điều hướng mọi đường dẫn UI (`/admin/*`, `/resident/*`, `/login`...) về `/index.html`, ngoại trừ các đường dẫn tĩnh `/api/*`, `/assets/*`, `/img/*`, `/favicon.svg`, `/logo-homehub.svg`, `/manifest.webmanifest`, `/sw.js`.
- **Biến môi trường Vercel:**
  - `VITE_API_BASE_URL` = URL Backend Production (ví dụ `https://buildingcare-backend.onrender.com/api`).

### 2.2. Render – Backend & Managed PostgreSQL (`render.yaml`, `application-render.yml`, `backend/Dockerfile`)
- **Database Service (`buildingcare-db`):** Managed PostgreSQL (plan `free`, DB `buildingcare`, user `buildingcare`).
- **Web Service (`buildingcare-backend`):**
  - Build từ `backend/Dockerfile` (`eclipse-temurin:21-jre` runtime).
  - Healthcheck endpoint: `GET /api/health`.
  - Spring Profile: `SPRING_PROFILES_ACTIVE=render`.
  - Schema management: `JPA_DDL_AUTO=update`, `FLYWAY_ENABLED=false` (mặc định trong YAML) kết hợp `PostgresSchemaHardener` tự chạy các lệnh `CREATE UNIQUE INDEX IF NOT EXISTS ... WHERE ...` khi khởi động.
  - Chính sách bảo mật Production: `APP_SEED_ENABLED=false`, `APP_DEMO_ACCOUNTS_ENABLED=false`, `JWT_COOKIE_SECURE=true`, `JWT_COOKIE_SAME_SITE=None` (bắt buộc cho cookie giữa Vercel và Render khác domain).
  - Bắt buộc khai báo mật khẩu admin ban đầu `APP_BOOTSTRAP_ADMIN_USERNAME` / `APP_BOOTSTRAP_ADMIN_PASSWORD` (tối thiểu 12 ký tự đủ hoa/thường/số) và `JWT_SECRET` (tự sinh hoặc secret >= 32 ký tự).

### 2.3. Android Capacitor Build (`scripts/build-android.sh`, `frontend/android/`)
- **Định danh & SDK:** `applicationId = "com.homehub.buildingcare"`, `appName = "HomeHub"`, `minSdkVersion = 24`, `compileSdkVersion = 36`, `targetSdkVersion = 36`, `versionCode = 1`, `versionName = "1.0.0"`.
- **An toàn mạng & Dữ liệu Android (`AndroidManifest.xml`):**
  - Bản Release: `android:allowBackup="false"`, `android:usesCleartextTraffic="false"` (chỉ gọi HTTPS).
  - Bản Debug (`src/debug/`): Dùng `network_security_config.xml` cho phép HTTP tới `10.0.2.2`, `localhost`, `127.0.0.1` khi test với emulator/máy cục bộ.
  - Quyền tối thiểu đúng chức năng: `INTERNET`, `ACCESS_NETWORK_STATE`, `CAMERA`, `READ_MEDIA_IMAGES` (và `READ_EXTERNAL_STORAGE` `maxSdkVersion=32`, `WRITE_EXTERNAL_STORAGE` `maxSdkVersion=28`), `POST_NOTIFICATIONS`, `VIBRATE`.
- **Quy trình Build chuẩn (`./scripts/build-android.sh [debug|release|both]`):**
  1. `cd frontend && npm run build` (tạo bundle `dist/` với `VITE_API_BASE_URL` production).
  2. `npx cap sync android` (copy `dist/` vào `android/app/src/main/assets/public/` & cập nhật Capacitor plugin).
  3. `./gradlew assembleDebug` (luôn tạo được APK cài thử nghiệm) và `./gradlew bundleRelease` nếu có `keystore.properties` hoặc `ANDROID_KEYSTORE_*`.
- **Signing & Firebase Push:**
  - Nếu thiếu `frontend/android/keystore.properties` và biến môi trường `ANDROID_KEYSTORE_*`, Gradle không ký release AAB.
  - Nếu thiếu `frontend/android/app/google-services.json`, Gradle tự bỏ qua plugin `com.google.gms.google-services` và ứng dụng tắt Push FCM an toàn (giữ Local Notification).

---

## 3. Danh sách Biến môi trường cần Cấu hình

### 3.1. Backend (`backend/.env` hoặc Render Env Vars)
- **Cốt lõi & Bảo mật:** `SPRING_PROFILES_ACTIVE`, `PORT`, `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JPA_DDL_AUTO`, `FLYWAY_ENABLED`, `JWT_SECRET`, `JWT_ACCESS_EXPIRATION_MS`, `JWT_REFRESH_EXPIRATION_MS`, `JWT_COOKIE_SECURE`, `JWT_COOKIE_SAME_SITE`.
- **CORS & Frontend URL:** `APP_FRONTEND_URL`, `APP_CORS_ALLOWED_ORIGINS`.
- **Khởi tạo & Demo:** `APP_BOOTSTRAP_ADMIN_USERNAME`, `APP_BOOTSTRAP_ADMIN_PASSWORD`, `APP_BOOTSTRAP_ADMIN_EMAIL`, `APP_SEED_ENABLED` (`false` ở prod), `APP_DEMO_ACCOUNTS_ENABLED` (`false` ở prod).
- **AI Gemini:** `GEMINI_API_KEY`, `GEMINI_MODEL`, `GEMINI_VISION_MODEL`, `AI_COMPLAINT_ENABLED`, `HOMEHUB_AI_ENABLED`.
- **Google Sheets:** `GOOGLE_SHEETS_ENABLED`, `GOOGLE_SHEETS_SPREADSHEET_ID`, `GOOGLE_SHEETS_CREDENTIALS_JSON` (hoặc path).
- **Lưu trữ & Email:** `STORAGE_PROVIDER` (`local` hoặc `cloudinary`), `CLOUDINARY_CLOUD_NAME`, `CLOUDINARY_API_KEY`, `CLOUDINARY_API_SECRET`, `MAIL_ENABLED`, `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`.

### 3.2. Frontend & Android (`frontend/.env.production`)
- `VITE_API_BASE_URL`: URL gốc của Backend API (bắt buộc HTTPS cho Production Web & Android APK).
- *(Tùy chọn cho bản Release Android)*: `ANDROID_KEYSTORE_FILE`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD` (hoặc file `frontend/android/keystore.properties`) và `frontend/android/app/google-services.json` (nếu bật Firebase Push).
