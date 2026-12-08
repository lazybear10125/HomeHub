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
  - `CORS_ALLOWED_ORIGINS=https://frontend-tiktok-ui.vercel.app,https://*.vercel.app,http://localhost:5173`
  - `FRONTEND_URL=https://frontend-tiktok-ui.vercel.app`
  - `APP_SEED_ENABLED=true`
  - `APP_SEED_PASSWORD=1` (hoặc đổi mật khẩu mạnh hơn)

> **Lưu ý gói Free của Render:** Render Free Web Service sẽ sleep sau 15 phút không có request; request đầu tiên sau khi ngủ mất ~30–50 giây để wake up, và ổ đĩa `/app/uploads` không giữ file vĩnh viễn khi restart (nếu cần lưu ảnh lâu dài, cấu hình thêm `CLOUDINARY_CLOUD_NAME`, `CLOUDINARY_API_KEY`, `CLOUDINARY_API_SECRET`).

## 2. Kết nối Frontend trên Vercel tới Render Backend

1. Trong **Vercel Dashboard → Project (`frontend-tiktok-ui`) → Settings → Environment Variables**, thêm:
   - `VITE_API_BASE_URL=https://<ten-service>.onrender.com/api`
   - `VITE_APP_NAME=BuildingCare`
2. Trong **Settings → Deployment Protection**, tắt **Vercel Authentication** nếu muốn người dùng công khai vào trực tiếp không cần đăng nhập Vercel.
3. Vào **Deployments → Redeploy** để Vite đóng gói lại với `VITE_API_BASE_URL` mới.
