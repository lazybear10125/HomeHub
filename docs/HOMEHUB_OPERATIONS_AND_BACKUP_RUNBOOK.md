# HOMEHUB – PRODUCTION OPERATIONS, BACKUP & VERIFICATION RUNBOOK

Tài liệu hướng dẫn vận hành hệ thống HomeHub trong môi trường Production (Render + Vercel + PostgreSQL), sao lưu & khôi phục dữ liệu, và danh sách kiểm tra khi kích hoạt API keys thực tế.

---

## 1. Kiến trúc triển khai & Biến môi trường bắt buộc (Production / Render)

### Backend (`backend/` trên Render)
Cấu hình bằng profile `prod` (hoặc `render`) trong `backend/render.yaml`:
- `SPRING_PROFILES_ACTIVE=prod` (bắt buộc; profile `prod` tự động tắt toàn bộ `DemoDataSeeder` và tài khoản demo).
- `DATABASE_URL` / `DB_USERNAME` / `DB_PASSWORD`: chuỗi JDBC PostgreSQL Production.
- `JWT_SECRET`: tối thiểu **32 bytes ngẫu nhiên** (`openssl rand -base64 48`). Ứng dụng sẽ từ chối khởi động nếu thiếu hoặc quá ngắn ở `prod`/`render`.
- `APP_BOOTSTRAP_ADMIN_USERNAME`, `APP_BOOTSTRAP_ADMIN_PASSWORD` (tối thiểu 12 ký tự gồm hoa + thường + số), `APP_BOOTSTRAP_ADMIN_EMAIL`: chỉ tạo Admin đầu tiên nếu chưa có tài khoản `ADMIN` nào trong DB, **không bao giờ ghi đè** admin hiện có.
- `CORS_ALLOWED_ORIGINS`: URL chính xác của Vercel Frontend (ví dụ `https://frontend-tiktok-ui.vercel.app`).
- `CLOUDINARY_CLOUD_NAME`, `CLOUDINARY_API_KEY`, `CLOUDINARY_API_SECRET`: lưu ảnh & tài liệu bền vững (Render local disk là ephemeral).
- `AI_ENABLED=true`, `AI_API_KEY`: Google Gemini API key thực (xem Mục 4).
- `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`: SMTP gửi link đặt lại mật khẩu / kích hoạt tài khoản cư dân (nếu chưa cấu hình SMTP, Admin vẫn có thể gửi link kích hoạt/reset trực tiếp qua hộp thoại sao chép liên kết).

### Frontend (`frontend/` trên Vercel)
- `VITE_API_BASE_URL=https://<backend-render-host>/api`
- Không nhúng bất kỳ secret key (`AI_API_KEY`, `JWT_SECRET`, `CLOUDINARY_API_SECRET`) nào vào biến `VITE_*`.

---

## 2. Sao lưu & Diễn tập khôi phục PostgreSQL (Backup & Restore Drill)

### Backup thủ công / định kỳ (`pg_dump`)
```bash
DATE_TAG=$(date +%Y%m%d_%H%M%S)
pg_dump "$PRODUCTION_POSTGRES_URL" \
  --format=custom \
  --no-owner \
  --no-acl \
  --file="homehub_backup_${DATE_TAG}.dump"
```

### Kiểm tra file backup & diễn tập khôi phục trên DB staging riêng
Tuyệt đối **không** chạy `pg_restore` trực tiếp lên Production DB đang chạy khi chưa kiểm tra trên staging database tách biệt:
```bash
# 1. Tạo DB diễn tập tách biệt
createdb -h localhost -U postgres homehub_restore_drill

# 2. Khôi phục từ file .dump
pg_restore \
  --clean --if-exists \
  --no-owner --no-acl \
  --dbname="postgresql://postgres:password@localhost:5432/homehub_restore_drill" \
  "homehub_backup_${DATE_TAG}.dump"

# 3. Kiểm tra tính toàn vẹn bảng cốt lõi & số lượng bản ghi
psql "postgresql://postgres:password@localhost:5432/homehub_restore_drill" -c "
  SELECT 'users' AS tbl, COUNT(*) FROM users
  UNION ALL SELECT 'apartments', COUNT(*) FROM apartments
  UNION ALL SELECT 'invoices', COUNT(*) FROM invoices
  UNION ALL SELECT 'payments', COUNT(*) FROM payments
  UNION ALL SELECT 'complaints', COUNT(*) FROM complaints
  UNION ALL SELECT 'building_assets', COUNT(*) FROM building_assets;
"
```

---

## 3. Khởi động nhanh cục bộ & Kiểm thử hồi quy (Local & Verification)

### Chạy đầy đủ kiểm thử trước khi release
```bash
# 1. Backend full test suite (Unit + Security + PostgreSQL JPQL Compatibility + Integration)
cd backend && ./mvnw clean test

# 2. Frontend unit tests & production bundle
cd frontend && npm test && npm run build

# 3. Kiểm tra không lộ secret vào bundle dist/
grep -rn "AI_API_KEY\|JWT_SECRET\|CLOUDINARY_API_SECRET" frontend/dist/ || echo "OK: no backend secrets in dist"

# 4. Playwright E2E (chạy cô lập trên H2 test profile + Gemini HTTP stub)
cd frontend && npm run test:e2e
```

---

## 4. Hướng dẫn xác minh HomeHub AI với Google Gemini API Key thật

Trong môi trường phát triển/CI không có `AI_API_KEY` thật, toàn bộ unit/integration tests và E2E của HomeHub AI sử dụng Mockito mock hoặc Gemini HTTP stub cục bộ (`http://127.0.0.1:19090`). Khi triển khai hoặc test thủ công với **Gemini API Key thật**:

1. Thiết lập biến môi trường tạm thời trên staging/local:
   ```bash
   export AI_ENABLED=true
   export AI_API_KEY="<GEMINI_API_KEY>"
   export AI_BASE_URL="https://generativelanguage.googleapis.com/v1beta"
   export AI_MODEL="gemini-2.5-flash"
   export AI_FALLBACK_MODEL="gemini-2.0-flash"
   ```
2. Đăng nhập với tài khoản `RESIDENT`, mở `/resident/complaints/ai-assistant`.
3. Xác minh 3 kịch bản trực tiếp trên trình duyệt:
   - **Hỏi đáp nội quy / biểu phí**: gửi *"Nội quy giờ yên tĩnh và biểu phí quản lý hiện hành thế nào?"* -> Gemini trả lời dựa trên tài liệu đã xuất bản & biểu phí active trong DB, **không** tự gửi phản ánh.
   - **Tạo phản ánh có follow-up**: gửi *"Nhà tôi bị rò nước"* -> *"Ở dưới bồn rửa bếp"* -> kiểm tra Draft Card, sửa tay tiêu đề/ưu tiên, gửi phản ánh thành công.
   - **Cảnh báo khẩn cấp**: gửi *"Hành lang tầng 3 có mùi gas"* -> `safetyWarning` xuất hiện với hướng dẫn liên hệ 114/115.

---

## 5. Tổng hợp các giai đoạn Roadmap đã hoàn tất

- **Giai đoạn 1–2 (Roadmap 4.1 phần 1)**: Bảo mật Production (`prod`/`render`), tắt demo seed trên Production, Bootstrap Admin từ ENV, `JWT_SECRET` validation, `@JsonIgnore` refresh token, phân quyền `GET /api/announcements` & `/api/announcements/{id}` theo vai trò/nhiều căn hộ.
- **Giai đoạn 3–4 (Roadmap 4.1 phần 2–5)**: Bảo mật upload (magic bytes, Cloudinary streaming), Partial Unique Indexes PostgreSQL & soft-delete reuse, đồng bộ `UserService` ↔ `Resident` & `ApartmentOwner`, sửa `PESSIMISTIC_WRITE` chống double payment/assignment, bảo toàn `editedFields` trên AI Draft Card.
- **Giai đoạn 5–6 (Roadmap 4.2)**: Chỉ số điện/nước theo kỳ tích hợp hóa đơn hàng loạt, nhắc nợ quá hạn/SLA tự động (`@Scheduled`), chuông thông báo đa vai trò, tự động khóa xe khi kết thúc cư trú, vòng đời kỹ thuật viên trả lại công việc & ảnh trước/sau sửa chữa, module **Thiết bị & Bảo trì định kỳ**.
- **Giai đoạn 7–8 (Roadmap 4.3)**: Xuất Hóa đơn/Phiếu thu **PDF**, xuất Báo cáo tài chính **Excel `.xlsx`** & CSV an toàn công thức, báo cáo công nợ căn hộ & cơ cấu doanh thu, lọc & IP trên Activity Log, **Kho Nội quy & Tài liệu tòa nhà**, lọc/phân trang hóa đơn & phương tiện cho cư dân.
- **Giai đoạn 9–10 (Roadmap 4.4–4.5)**: AI Q&A nội quy/biểu phí từ dữ liệu đã xuất bản, **QR Code động cho thiết bị bảo trì** (`/technician/maintenance?assetId=...`), **PWA** (`manifest.webmanifest`, `sw.js`), làm sạch rate-limiter & XSS sanitization, xử lý lỗi chuẩn hóa (`GlobalExceptionHandler`, Axios `_retry`), bộ Integration Tests & Playwright E2E toàn diện.
