# BuildingCare — Apartment Management System

**Đề tài tốt nghiệp:** Xây dựng hệ thống quản lý chung cư và hỗ trợ tiếp nhận, xử lý phản ánh của cư dân trên nền tảng Web.

## Công nghệ sử dụng
- **Frontend:** React 18, Vite, JavaScript ES6+, Tailwind CSS, React Router DOM, Axios, React Hook Form, Zod, Recharts, Lucide React.
- **Backend:** Java 21, Spring Boot 3.5.x, Spring Security + JWT (Access + Refresh Token rotation via HttpOnly Cookie), Spring Data JPA, Bean Validation, SpringDoc OpenAPI (Swagger).
- **Database:** MySQL 8.0 (25 bảng chuẩn hóa, hỗ trợ lịch sử cư trú, lịch sử phân công & trạng thái phản ánh, snapshot đơn giá hóa đơn).

## Cấu trúc dự án
```
HomeHub/
├── backend/                  # Spring Boot 3.5.x REST API
├── frontend/                 # React + Vite + Tailwind CSS
├── database/
│   └── apartment_management.sql
├── docs/
│   ├── ERD.md
│   ├── DATABASE.md
│   ├── USE_CASE.md
│   ├── API.md
│   ├── SETUP.md
│   └── PROGRESS.md
└── docker-compose.yml
```

## Tài liệu liên quan
- [Hướng dẫn cài đặt & chạy dự án](docs/SETUP.md)
- [Đặc tả API](docs/API.md)
- [Thiết kế Cơ sở dữ liệu](docs/DATABASE.md) & [ERD](docs/ERD.md)
- [Đặc tả Use Case](docs/USE_CASE.md)
- [Tiến độ dự án](docs/PROGRESS.md)
