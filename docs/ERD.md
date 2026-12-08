# Entity Relationship Diagram (ERD) — BuildingCare

## 1. Tổng quan quan hệ thực thể

Hệ thống BuildingCare được thiết kế chuẩn hóa (3NF) cho quy mô một tòa chung cư trên MySQL 8, đảm bảo toàn vẹn tham chiếu và lưu vết lịch sử nghiệp vụ (cư trú, phân công, trạng thái phản ánh, đơn giá hóa đơn, thanh toán).

```mermaid
erDiagram
    users ||--o{ user_roles : has
    roles ||--o{ user_roles : assigned_to
    users ||--o{ refresh_tokens : owns
    users ||--o{ password_reset_tokens : resets
    users ||--o| residents : linked_account
    users ||--o{ notifications : receives
    users ||--o{ activity_logs : generates

    buildings ||--o{ floors : contains
    buildings ||--o{ apartments : hosts
    floors ||--o{ apartments : contains
    apartments ||--o{ apartment_owners : owned_by
    residents ||--o{ apartment_owners : owns_apartments
    apartments ||--o{ apartment_residents : residency_history
    residents ||--o{ apartment_residents : resides_in
    apartments ||--o{ residency_requests : receives_requests
    residents ||--o{ residency_requests : submits_requests
    users ||--o{ residency_requests : creates_offline_or_online
    residency_requests ||--o{ residency_documents : attaches_docs
    apartments ||--o{ resident_invitations : invites_to
    apartments ||--o{ residency_relationship_logs : audit_history

    apartments ||--o{ vehicles : hosts
    residents ||--o{ vehicles : owns

    apartments ||--o{ complaints : relates_to
    residents ||--o{ complaints : submits
    complaint_categories ||--o{ complaints : classifies
    complaints ||--o{ complaint_attachments : has_files
    complaints ||--o{ complaint_assignments : assigned_history
    users ||--o{ complaint_assignments : technician_tasks
    complaints ||--o{ complaint_comments : has_comments
    complaints ||--o{ complaint_status_history : status_log
    complaints ||--o| complaint_ratings : rated_by

    apartments ||--o{ invoices : billed_to
    invoices ||--o{ invoice_items : contains
    fee_types ||--o{ invoice_items : priced_from
    invoices ||--o{ payments : paid_by
    apartments ||--o{ payments : belongs_to
```

## 2. Chi tiết quan hệ chính

| Quan hệ | Loại | Giải thích nghiệp vụ |
|---|---|---|
| `users` — `roles` (qua `user_roles`) | N - N | Một người dùng có thể có một hoặc nhiều vai trò. |
| `users` — `refresh_tokens` | 1 - N | Một người dùng có thể có nhiều phiên refresh token, hỗ trợ thu hồi khi logout. |
| `floors` — `apartments` | 1 - N | Một tầng gồm nhiều căn hộ. |
| `apartments` — `residents` (qua `apartment_owners`) | N - N | Quản lý quyền **sở hữu** độc lập với cư trú; hỗ trợ 1 người sở hữu nhiều căn hộ (có thể không sinh sống) và nhiều đồng sở hữu. |
| `apartments` — `residents` (qua `apartment_residents`) | N - N | Lưu lịch sử **cư trú** theo thời gian (`start_date`, `end_date`, `status`: `ACTIVE`/`EXPIRED`/`ENDED`, `active`, `relationship_type`). |
| `residency_requests` — `residency_documents` | 1 - N | Quy trình gửi yêu cầu & tài liệu xác minh chờ Manager phê duyệt (`PENDING`/`APPROVED`/`REJECTED`/`CANCELLED`). |
| `apartments` — `resident_invitations` | 1 - N | Lời mời thành viên gia đình tham gia căn hộ; khi xác nhận tạo `residency_requests` chờ Manager duyệt cuối. |
| `apartments` — `residency_relationship_logs` | 1 - N | Nhật ký bất biến toàn bộ thay đổi quan hệ sở hữu, cư trú, thuê và xác minh. |
| `apartments` / `residents` — `vehicles` | 1 - N | Phương tiện gắn với căn hộ và cư dân chủ sở hữu/đăng ký. |
| `complaints` — `complaint_assignments` | 1 - N | Lưu toàn bộ lịch sử phân công kỹ thuật viên (`is_current` đánh dấu người đang phụ trách). |
| `complaints` — `complaint_status_history` | 1 - N | Lưu mọi chuyển đổi trạng thái phản ánh, không ghi đè lịch sử cũ. |
| `complaints` — `complaint_ratings` | 1 - 1 | Mỗi phản ánh chỉ được cư dân đánh giá 1 lần sau khi xử lý xong. |
| `invoices` — `invoice_items` | 1 - N | Lưu chi tiết các khoản phí và **snapshot đơn giá** tại thời điểm lập hóa đơn. |
| `invoices` — `payments` | 1 - N | Cho phép thanh toán nhiều đợt (một phần) và lưu lịch sử giao dịch kể cả bị từ chối. |
