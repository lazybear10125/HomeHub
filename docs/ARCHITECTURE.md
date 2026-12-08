# Kiến trúc hệ thống — BuildingCare (HomeHub)

## 1. Tổng quan kiến trúc 3 lớp
Hệ thống BuildingCare được xây dựng theo mô hình Client–Server tách biệt:
- **Frontend (`frontend/`):** React 18 + Vite + Tailwind CSS (Ocean Design System), React Router DOM, Axios (interceptor refresh token queue), React Hook Form + Zod, SweetAlert2 (module dùng chung `src/utils/swal.js`). Toàn bộ file trong `frontend/src` tuân thủ quy tắc đặt tên `kebab-case`.
- **Backend (`backend/`):** Java 21 + Spring Boot 3.5.15 tổ chức theo kiến trúc phân lớp:
  - `controller`: Tiếp nhận REST API, validate DTO (`@Valid`), phân quyền mức endpoint (`@PreAuthorize`).
  - `service`: Xử lý toàn bộ nghiệp vụ, giao dịch (`@Transactional`), kiểm tra quyền sở hữu/cư trú từng bản ghi (chống IDOR) và ghi nhật ký (`ActivityLogService`, `ResidencyRelationshipLogRepository`).
  - `repository`: Spring Data JPA truy vấn MySQL 8 / MariaDB (và H2 chế độ MySQL cho test).
  - `entity`: Mô hình chuẩn hóa 32 bảng phản ánh đúng nghiệp vụ quản lý tòa nhà (`Building`, `Floor`, `Apartment`, ...).
  - `security`: Spring Security stateless + JWT Access Token + HttpOnly Refresh Token rotation + `PasswordResetRateLimiter`.
  - `exception`: `GlobalExceptionHandler` chuẩn hóa phản hồi `ApiResponse<T>` cho `400`, `401`, `403`, `404`, `409`, `423`, `429`, `503`.

## 2. Kiến trúc phân hệ Authentication & Quan hệ Cư dân – Căn hộ

### 2.1 Tách biệt 3 khái niệm cốt lõi
1. **`User` (`users`):** Danh tính đăng nhập, mật khẩu BCrypt, trạng thái khóa/hoạt động và vai trò (`ADMIN`, `MANAGER`, `ACCOUNTANT`, `TECHNICIAN`, `RESIDENT`).
2. **`Resident` (`residents`):** Hồ sơ cá nhân của cư dân (họ tên, SĐT, email, CCCD/CMND). Tự động khởi tạo hoặc liên kết khi đăng ký tài khoản `RESIDENT`; không gán căn hộ mặc định.
3. **Quan hệ Căn hộ tách biệt thành 2 bảng độc lập:**
   - **`ApartmentOwner` (`apartment_owners`):** Quyền **sở hữu** đã được Manager xác minh (`SOLE` / `CO_OWNER`). Một người có thể sở hữu nhiều căn hộ (mà không bắt buộc sinh sống tại đó), và một căn hộ có thể có nhiều đồng sở hữu.
   - **`ApartmentResident` (`apartment_residents`):** Quan hệ **cư trú** thực tế (`OWNER`, `TENANT`, `MEMBER`) kèm `status` (`ACTIVE`, `EXPIRED`, `ENDED`), thời hạn thuê (`start_date`, `end_date`) và lịch sử bất biến.

### 2.2 Quy trình Xác minh, Tiếp nhận Trực tiếp & Bảo mật tài liệu
1. Cư dân gửi yêu cầu qua `/api/residency-requests` (`OWNERSHIP`, `TENANCY`, `FAMILY_MEMBER`) sau khi đối chiếu `apartmentCode + floorNumber` qua `/api/apartments/lookup` (hoặc hỗ trợ quên mã qua `/api/apartments/lookup-by-location`). Ràng buộc `active_dedupe_key` (`UNIQUE`) ngăn gửi trùng `PENDING`/`NEED_MORE_INFO` đồng thời.
2. Ban quản lý có thể tiếp nhận hồ sơ trực tiếp tại văn phòng qua `/api/manager/residency-requests/offline` (`channel=OFFLINE`, `createdBy=staff`); hồ sơ vẫn đi qua trạng thái `PENDING` chờ phê duyệt chuẩn, không cấp quyền tắt.
3. Tài liệu hợp đồng/giấy tờ (`PURCHASE_CONTRACT`, `RENTAL_CONTRACT`, `OWNERSHIP_CERTIFICATE`, `HANDOVER_DOCUMENT`, `FAMILY_CONFIRMATION`, `OTHER`) được lưu trong thư mục riêng biệt (`app.private-upload.dir`), **không** public qua `/uploads/**`, chỉ tải được qua `/api/residency-documents/{docId}/download` sau khi kiểm tra chủ sở hữu hồ sơ hoặc `ADMIN`/`MANAGER`.
4. `MANAGER`/`ADMIN` phê duyệt, yêu cầu bổ sung (`NEED_MORE_INFO`), hoặc từ chối (bắt buộc nhập lý do). Chỉ sau khi `APPROVED`, bản ghi trong `apartment_owners` (kèm `ownership_percentage <= 100%`) và/hoặc `apartment_residents` mới được kích hoạt.
5. Lịch sử thay đổi quan hệ được ghi bất biến vào `residency_relationship_logs` (`from_status`, `to_status`, `reason`); hết hạn hợp đồng thuê (`expireOverdueTenancies` chạy định kỳ `@Scheduled` hoặc theo thao tác Manager) chỉ chuyển bản ghi `TENANT` sang `EXPIRED` và giữ nguyên quyền sở hữu của chủ căn hộ.
