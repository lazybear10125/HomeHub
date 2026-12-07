# Tiến độ triển khai dự án BuildingCare

- **Giai đoạn hiện tại:** Hoàn tất toàn bộ 6 giai đoạn
- **Cập nhật lần cuối:** 2026-12-07

## 1. Đã hoàn thành
- [x] **Giai đoạn 1 — Khảo sát & Thiết kế:** Cấu trúc thư mục, schema 25 bảng (`database/apartment_management.sql`), `docs/ERD.md`, `docs/DATABASE.md`, `docs/USE_CASE.md`.
- [x] **Giai đoạn 2 — Database & Backend:** Spring Boot 3.5.15 + Java 21 + 25 JPA Entities + 25 Repositories + JWT Security (Access Token + HttpOnly Refresh Token rotation) + GlobalExceptionHandler + 10 Controllers + 11 Services + FileUploadService (local/Cloudinary) + DataInitializer.
- [x] **Giai đoạn 3 — Frontend:** React 18 + Vite + JS + Tailwind CSS + Axios interceptor refresh queue + AuthContext + ToastContext + UI components dùng chung + PortalLayout + ProtectedRoute.
- [x] **Giai đoạn 4 — Tích hợp nghiệp vụ:** Đầy đủ màn hình cho 5 vai trò (`ADMIN`, `MANAGER`, `ACCOUNTANT`, `TECHNICIAN`, `RESIDENT`) gồm Dashboard + Biểu đồ Recharts, Tầng/Căn hộ/Cư dân/Lịch sử cư trú, Phương tiện, Phản ánh (state machine + ảnh + bình luận + đánh giá), Phí/Hóa đơn/Thanh toán QR & đối soát, Thông báo & Nhật ký.
- [x] **Giai đoạn 5 — Kiểm thử:** Đã viết và chạy bộ test JUnit + Mockito + MockMvc bao phủ 24 tình huống nghiệp vụ & bảo mật bắt buộc; build production Frontend (`npm run build`).
- [x] **Giai đoạn 6 — Tài liệu & Triển khai:** `docs/API.md`, `docs/SETUP.md`, `README.md`, `docker-compose.yml`, `Dockerfile`, `.env.example`.

## 2. File đã tạo chính
- `database/apartment_management.sql`
- `backend/pom.xml`, `backend/src/main/java/com/buildingcare/**`, `backend/src/test/java/com/buildingcare/**`, `backend/.env.example`, `backend/Dockerfile`
- `frontend/package.json`, `frontend/src/**`, `frontend/.env.example`, `frontend/Dockerfile`, `frontend/nginx.conf`
- `docs/ERD.md`, `docs/DATABASE.md`, `docs/USE_CASE.md`, `docs/API.md`, `docs/SETUP.md`, `docs/PROGRESS.md`, `docs/DEMO_ACCOUNTS.md`, `docs/BuildingCare.postman_collection.json`
- `docker-compose.yml`, `README.md`, `.gitignore`

## 3. Lỗi / Lưu ý
- Cần cấu hình `DB_PASSWORD`, `JWT_SECRET`, `APP_SEED_PASSWORD` trong `.env` trước khi chạy môi trường MySQL/MariaDB thực tế (đã cập nhật `DB_DRIVER=org.mariadb.jdbc.Driver` và `DB_URL=jdbc:mariadb://...` trong `backend/.env.example`).
- Kiểm thử tích hợp Backend chạy trên H2 chế độ MySQL (`application-test.yml`, đã bổ sung dependency `com.h2database:h2` vào `backend/pom.xml` để `./mvnw test` chạy thành công).
