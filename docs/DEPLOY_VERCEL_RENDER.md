# Hướng dẫn Deploy Fullstack (Vercel Frontend + Render.com Backend)

## 1. Deploy Backend lên Render.com

### Cách 1: Dùng Blueprint (`render.yaml` — Khuyên dùng, 1 chạm)
1. Push code mới nhất lên GitHub (`git push origin main`).
2. Vào [Render Dashboard](https://dashboard.render.com) → **New +** → **Blueprint**.
3. Chọn repo `lazybear10125/HomeHub` → Render tự đọc [render.yaml](file:///home/bear/Projects/HomeHub/render.yaml), tạo đồng thời:
   - PostgreSQL Database `buildingcare-db` (gói `free`)
   - Docker Web Service `buildingcare-backend` (`backend/Dockerfile`, cổng `$PORT`, health check `/api/health`)
4. Chờ Build & Deploy xong (~5–8 phút lần đầu), kiểm tra URL backend hoạt động:
   - `https://<ten-service>.onrender.com/api/health` → trả `{"success":true,"data":{"status":"UP",...}}`

### Cách 2: Tạo thủ công Web Service (Docker) + PostgreSQL hoặc MySQL/MariaDB ngoài
Nếu tự tạo Web Service trên Render:
- **Language / Runtime:** `Docker`
- **Root Directory:** `backend` (hoặc để trống và chỉnh Dockerfile Path = `backend/Dockerfile`)
- **Health Check Path:** `/api/health`
- **Environment Variables:**
  - `DB_URL=jdbc:postgresql://<host>:<port>/<db>?sslmode=require` (hoặc `jdbc:mariadb://...` / `jdbc:mysql://...`)
  - `DB_USERNAME=...`
  - `DB_PASSWORD=...`
  - `JPA_DDL_AUTO=update`
  - `JWT_SECRET=<chuoi-ngau-nhien-it-nhat-32-ky-tu>`
  - `JWT_COOKIE_SECURE=true`
  - `JWT_COOKIE_SAME_SITE=None`
  - `CORS_ALLOWED_ORIGINS=https://home-hub-tiktok-ui.vercel.app,https://home-hub-tiktok-ui-*.vercel.app,http://localhost:*,http://127.0.0.1:*`
  - `FRONTEND_URL=https://home-hub-tiktok-ui.vercel.app`
  - `APP_SEED_ENABLED=true`
  - `APP_SEED_PASSWORD=1` (hoặc đổi mật khẩu mạnh hơn)
  - *(Nếu chạy `SPRING_PROFILES_ACTIVE=prod` và vẫn muốn tạo sẵn `DEMO_ACCOUNTS` an toàn mà không seed dữ liệu tòa nhà mẫu: đặt `APP_DEMO_ACCOUNTS_ENABLED=true` và `APP_DEMO_ACCOUNTS_PASSWORD=1`)*

> **Lưu ý gói Free của Render:** Render Free Web Service sẽ sleep sau 15 phút không có request; request đầu tiên sau khi ngủ mất ~30–50 giây để wake up, và ổ đĩa `/app/uploads` không giữ file vĩnh viễn khi restart (nếu cần lưu ảnh lâu dài, cấu hình thêm `CLOUDINARY_CLOUD_NAME`, `CLOUDINARY_API_KEY`, `CLOUDINARY_API_SECRET`).

## 2. Kết nối Frontend trên Vercel tới Render Backend

1. Trong **Vercel Dashboard → Project (`home-hub-tiktok-ui`) → Settings → Environment Variables**, thêm:
   - `VITE_API_BASE_URL=https://buildingcare-backend.onrender.com/api`
   - `VITE_APP_NAME=BuildingCare`
2. Trong **Settings → Deployment Protection**, tắt **Vercel Authentication** nếu muốn người dùng công khai vào trực tiếp không cần đăng nhập Vercel.
3. Vào **Deployments → Redeploy** để Vite đóng gói lại với `VITE_API_BASE_URL` mới.

## 3. Kiểm tra Production MySQL & Authentication

- **Tạo tài khoản `ADMIN` đầu tiên trên Production (khi `SPRING_PROFILES_ACTIVE=prod`):**
  Cấu hình tạm 3 biến môi trường trên Render rồi khởi động (sau đó có thể giữ hoặc gỡ `APP_BOOTSTRAP_ADMIN_PASSWORD` sau khi đã tạo xong):
  - `APP_BOOTSTRAP_ADMIN_USERNAME=admin`
  - `APP_BOOTSTRAP_ADMIN_PASSWORD=<mat-khau-manh>`
  - `APP_BOOTSTRAP_ADMIN_EMAIL=admin@ten-mien-cua-ban.vn`
- **Kiểm tra dữ liệu MySQL Production nếu tự import DB:**
  - `users.status = 'ACTIVE'`, `users.deleted_at IS NULL`
  - `users.password_hash` phải là chuỗi BCrypt bắt đầu bằng `$2a$` / `$2b$` / `$2y$` (không lưu plain text).
  - `user_roles` phải có bản ghi nối tới `roles` (`code = 'ADMIN'`).
- **Kiểm tra Cookie & CORS cross-domain (Vercel ↔ Render):**
  - `JWT_COOKIE_SECURE=true` và `JWT_COOKIE_SAME_SITE=None`
  - `CORS_ALLOWED_ORIGINS` phải chứa đúng origin Vercel (VD: `https://home-hub-tiktok-ui.vercel.app,https://home-hub-tiktok-ui-*.vercel.app`).

## 4. Triển khai HomeHub AI Smart Complaint Assistant (Render + PostgreSQL)

1. **Chạy migration DB an toàn trước khi bật tính năng (nếu không phụ thuộc Hibernate `ddl-auto=update`):**
   - PostgreSQL (Render): chạy `database/migrations/20261209_complaint_ai_metadata_postgres.sql`.
   - MySQL/MariaDB: chạy `database/migrations/20261209_complaint_ai_metadata_mysql.sql`.
   - Tất cả cột mới (`ai_summary`, `ai_suggested_priority`, `ai_suggested_category_code`, `client_request_id`) đều `NULL`, không ảnh hưởng phản ánh cũ.
2. **Cấu hình Environment Variables trên Render Web Service (`buildingcare-backend`):**
   - `AI_ENABLED=true`
   - `AI_PROVIDER=gemini`
   - `GEMINI_API_KEY=<Gemini API Key bí mật>` (khai báo ở Render Environment, không đưa vào `render.yaml`, Frontend hoặc GitHub)
   - `AI_BASE_URL=https://generativelanguage.googleapis.com/v1beta`
   - `GEMINI_MODEL=gemini-2.5-flash`
   - `GEMINI_FALLBACK_MODEL=gemini-2.5-flash-lite`
   - `AI_TIMEOUT_MS=20000`, `AI_MAX_RETRIES=1`, `AI_RATE_LIMIT_MAX_REQUESTS=20`, `AI_RATE_LIMIT_WINDOW_SECONDS=60`
3. **Frontend trên Vercel:** không thêm bất kỳ biến `VITE_*` nào liên quan tới `GEMINI_API_KEY` hay `AI_API_KEY`. Redeploy nếu có thay đổi code Frontend để cập nhật các route `/resident/ai-assistant`, `/resident/complaints/ai-assistant`, `/admin/ai-assistant`, `/accountant/ai-assistant`, `/technician/ai-assistant`.

## 5. Triển khai Google Sheets & Google Drive API trên Render

1. **Google Cloud Console (project `homehub-517202`):**
   - Bật **Google Sheets API** và **Google Drive API**.
   - Chia sẻ Google Spreadsheet (`GOOGLE_SHEETS_SPREADSHEET_ID`) với quyền **Editor** cho email Service Account (`client_email` trong file JSON).
2. **Cấu hình bảo mật trên Render (`buildingcare-backend`) — tuyệt đối không commit JSON lên GitHub/Vercel:**
   - **Cách khuyên dùng (Secret File):** Trong Render Service → **Secret Files**, tạo file `/etc/secrets/google-service-account.json` chứa nội dung JSON của Service Account, và đặt `GOOGLE_APPLICATION_CREDENTIALS=/etc/secrets/google-service-account.json`.
   - **Hoặc qua Environment Variable:** đặt `GOOGLE_SERVICE_ACCOUNT_JSON` (nội dung JSON 1 dòng hoặc chuỗi base64 của file JSON).
   - Đặt `GOOGLE_SHEETS_ENABLED=true` và `GOOGLE_SHEETS_SPREADSHEET_ID=<spreadsheet_id>`.
3. **Kiểm tra sau deploy (chỉ ADMIN):**
   - `GET /api/integrations/status` → kiểm tra trạng thái cấu hình an toàn (không lộ API Key/Private Key).
   - `POST /api/integrations/test-all` → kiểm tra kết nối thật tới Gemini API, Google Sheets API và quyền Editor qua Google Drive API.
