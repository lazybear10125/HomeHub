# Tài khoản đăng nhập mẫu (Local Demo)

Dữ liệu tài khoản được tạo bởi `DataInitializer` khi `APP_SEED_ENABLED=true`.

- **URL Frontend:** `http://localhost:5173`
- **URL Backend API:** `http://localhost:8080`
- **Swagger UI:** `http://localhost:8080/swagger-ui.html`
- **Mật khẩu chung (local dev):** `1`

## Danh sách tài khoản

| Username     | Mật khẩu | Vai trò      | Họ tên           | Email                        |
| :----------- | :------: | :----------- | :--------------- | :--------------------------- |
| `admin`      |   `1`    | `ADMIN`      | Nguyễn Quản Trị  | `admin@buildingcare.vn`      |
| `manager`    |   `1`    | `MANAGER`    | Trần Ban Quản Lý | `manager@buildingcare.vn`    |
| `accountant` |   `1`    | `ACCOUNTANT` | Lê Kế Toán       | `accountant@buildingcare.vn` |
| `tech1`      |   `1`    | `TECHNICIAN` | Phạm Kỹ Thuật    | `tech1@buildingcare.vn`      |
| `tech2`      |   `1`    | `TECHNICIAN` | Hoàng Bảo Trì    | `tech2@buildingcare.vn`      |
| `resident1`  |   `1`    | `RESIDENT`   | Nguyễn Văn An    | `resident1@buildingcare.vn`  |
| `resident2`  |   `1`    | `RESIDENT`   | Trần Thị Bình    | `resident2@buildingcare.vn`  |

> **Lưu ý:** Nếu chạy qua `docker-compose.yml` mà không đặt `APP_SEED_PASSWORD` trong môi trường, mật khẩu seed mặc định là `DemoPass@123`. Không dùng mật khẩu `1` cho môi trường production.
