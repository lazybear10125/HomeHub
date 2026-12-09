# HOMEHUB – HƯỚNG DẪN TRIỂN KHAI & KIỂM THỬ 3 HẠNG MỤC MỚI

Tài liệu tổng hợp cấu hình triển khai (Render / PostgreSQL + Vercel) và quy trình kiểm thử cho 3 hạng mục:
1. Quản lý Hợp đồng căn hộ ([APARTMENT_CONTRACT_MANAGEMENT.md](file:///home/bear/Projects/HomeHub/docs/APARTMENT_CONTRACT_MANAGEMENT.md))
2. In A4, Xuất PDF tiếng Việt & PNG Hóa đơn ([INVOICE_PRINT_EXPORT.md](file:///home/bear/Projects/HomeHub/docs/INVOICE_PRINT_EXPORT.md))
3. Tích hợp Google Sheets hai chiều ([GOOGLE_SHEETS_INTEGRATION.md](file:///home/bear/Projects/HomeHub/docs/GOOGLE_SHEETS_INTEGRATION.md))

---

## 1. Biến môi trường cần thiết trên Production (Render Blueprint `render.yaml`)

- **Database**: `DB_URL` / `DB_USERNAME` / `DB_PASSWORD` (PostgreSQL). Script migration `V4__contracts_invoices_google_sheets.sql` tự động áp dụng an toàn (idempotent) khi khởi động qua `PostgresSchemaHardener` trên PostgreSQL mà không xóa dữ liệu cũ.
- **Lưu trữ file hợp đồng bảo mật**: Cấu hình đầy đủ `CLOUDINARY_CLOUD_NAME`, `CLOUDINARY_API_KEY`, `CLOUDINARY_API_SECRET` để file scan hợp đồng không mất khi Render restart container.
- **Google Sheets**: Cấu hình `GOOGLE_SHEETS_ENABLED=true`, `GOOGLE_SHEETS_SPREADSHEET_ID`, `GOOGLE_SERVICE_ACCOUNT_JSON` dưới dạng secret environment variable trên Render (không đưa vào Git, không đưa vào biến `VITE_*` của Frontend).

---

## 2. Thiết lập cấu hình hệ thống (`SystemSettings`)

Trong màn hình **Cấu hình & Nhật ký (`/admin/settings`)**:
- `BUILDING_NAME`, `BUILDING_ADDRESS`, `BUILDING_PHONE`, `BUILDING_LOGO_URL`: hiển thị trực tiếp lên mẫu Hóa đơn in A4, PDF và PNG.
- `CONTRACT_ALERT_DAYS` (mặc định `30,15,7`): các mốc ngày cảnh báo hợp đồng sắp hết hạn (hỗ trợ danh sách phân tách bằng dấu phẩy).

---

## 3. Quy trình kiểm thử tự động

```bash
# 1. Backend full test suite (Unit + Contracts + Invoices PDF/PNG + Google Sheets Mock + PostgreSQL JPQL Compatibility)
cd backend && ./mvnw clean test

# 2. Frontend unit tests & build production
cd frontend && npm test && npm run build

# 3. Playwright E2E toàn hệ thống (H2 test profile + Gemini HTTP stub :19090 + Google Sheets HTTP stub :19091)
cd frontend && npm run test:e2e
```

---

## 4. Giới hạn cần lưu ý trước khi nghiệm thu Production thật

1. Nếu chưa cung cấp `GOOGLE_SERVICE_ACCOUNT_JSON` và `GOOGLE_SHEETS_SPREADSHEET_ID` thật, các bài kiểm thử Google Sheets chạy qua Mock/HTTP Stub (`GoogleSheetsClient` mock trong JUnit và `127.0.0.1:19091` trong `run-e2e.mjs`), **chưa kết nối vào Google Cloud Spreadsheet thật**.
2. File hợp đồng trên môi trường chưa cấu hình `CLOUDINARY_*` sẽ lưu tại thư mục cục bộ `PRIVATE_UPLOAD_DIR/contracts` (chỉ dùng cho dev/staging; Production Render bắt buộc gắn Cloudinary để tránh mất file khi restart).
3. Kiểm thử AI Chatbot dùng Gemini HTTP stub (`127.0.0.1:19090`) khi chưa có `AI_API_KEY` thật.
