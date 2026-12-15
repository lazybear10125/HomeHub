# 08. THIẾT KẾ CƠ SỞ DỮ LIỆU (DATABASE DESIGN)

Tài liệu đặc tả **toàn bộ 55 bảng thực tế** đang được ánh xạ từ 55 JPA Entity trong `com.buildingcare.entity` cùng với lịch sử migration `V1`–`V8` (`postgresql/` và `mysql/`), ràng buộc toàn vẹn, chỉ mục và đối chiếu khác biệt giữa lớp Entity với bảng vật lý.

> **Lưu ý về cấu hình CSDL:**
> - **Production (Render):** PostgreSQL (`render.yaml`, `application-render.yml`, `PostgresSchemaHardener.java`).
> - **Local Docker Compose:** MySQL 8.0 (`docker-compose.yml`).
> - **Kiểm thử tự động:** H2 In-memory (`application-test.yml` / `TestSecurityConfig`).
> - Các cột `BIGINT`/`IDENTITY` dùng `@GeneratedValue(strategy = GenerationType.IDENTITY)` làm khóa chính `id`. Các trường `LocalDateTime` tương ứng `TIMESTAMP` (Postgres) / `DATETIME` (MySQL); `LocalDate` → `DATE`; `boolean` → `BOOLEAN` / `TINYINT(1)`; `@Enumerated(EnumType.STRING)` → `VARCHAR(...)`.

---

## 1. Danh sách tổng quan 55 bảng theo 9 nhóm miền

| Nhóm miền | Số bảng | Danh sách bảng |
|---|---|---|
| **1. Hệ thống, User & Bảo mật** | 6 | `users`, `roles`, `user_roles`, `refresh_tokens`, `password_reset_tokens`, `system_settings`, `activity_logs` *(7 bảng — chi tiết bên dưới)* |
| **2. Tòa nhà & Căn hộ** | 3 | `buildings`, `floors`, `apartments` |
| **3. Cư dân, Cư trú & Xe** | 4 | `residents`, `apartment_owners`, `apartment_residents`, `vehicles` |
| **4. Xác thực Cư trú & Lời mời** | 4 | `residency_requests`, `residency_documents`, `resident_invitations`, `residency_relationship_logs` |
| **5. Hợp đồng Căn hộ** | 2 | `apartment_contracts`, `contract_histories` |
| **6. Tài chính (Phí, Hóa đơn, Thu hộ)** | 5 | `fee_types`, `invoices`, `invoice_items`, `payments`, `payment_accounts` |
| **7. Điện Nước, Kỳ ghi & Biểu giá** | 5 | `utility_billing_periods`, `utility_meter_readings`, `utility_tariffs`, `utility_tariff_tiers`, `utility_tariff_histories` |
| **8. Phản ánh & Bảo trì Tài sản** | 10 | `complaint_categories`, `complaints`, `complaint_attachments`, `complaint_assignments`, `complaint_comments`, `complaint_status_history`, `complaint_ratings`, `building_assets`, `maintenance_schedules`, `maintenance_logs` |
| **9. Thông báo, Tài liệu, Chat & Sync** | 15 | `announcements`, `notifications`, `building_documents`, `chat_rooms`, `chat_members`, `chat_messages`, `chat_message_attachments`, `chat_message_reads`, `chat_pinned_messages`, `chat_user_blocks`, `google_sheets_config`, `google_sheets_entity_mappings`, `google_sheets_sync_queue`, `google_sheets_sync_logs`, `google_sheets_conflicts` |

*(Tổng: 7 + 3 + 4 + 4 + 2 + 5 + 5 + 10 + 15 = **55 bảng**).*

---

## 2. Đặc tả chi tiết từng bảng (55 bảng)

### Nhóm 1: Hệ thống, User, Bảo mật & Audit (7 bảng)

#### 1. `users` – Lưu tài khoản đăng nhập hệ thống
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK (`IDENTITY`) | NOT NULL | Tự tăng |
| `username` | `VARCHAR(60)` | UK | NOT NULL | Tên đăng nhập duy nhất |
| `password_hash` | `VARCHAR(255)` | | NOT NULL | BCrypt hash |
| `full_name` | `VARCHAR(120)` | | NOT NULL | Họ tên |
| `email` | `VARCHAR(120)` | UK | NULL | Email duy nhất nếu có |
| `phone` | `VARCHAR(20)` | | NULL | Số điện thoại |
| `avatar_url` | `VARCHAR(500)` | | NULL | Ảnh đại diện |
| `status` | `VARCHAR(20)` | | NOT NULL | `ACTIVE` \| `LOCKED`, mặc định `ACTIVE` |
| `last_login_at` | `TIMESTAMP` | | NULL | Lần đăng nhập cuối |
| `created_at` | `TIMESTAMP` | | NOT NULL | `@PrePersist` |
| `updated_at` | `TIMESTAMP` | | NOT NULL | `@PreUpdate` |
| `deleted_at` | `TIMESTAMP` | | NULL | Xóa mềm |
- **Quan hệ & Cascade:** `1-N` với `user_roles` (`CascadeType.ALL`, `orphanRemoval = true`).

#### 2. `roles` – Danh mục vai trò chuẩn (`ADMIN`, `MANAGER`, `ACCOUNTANT`, `TECHNICIAN`, `RESIDENT`)
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `code` | `VARCHAR(30)` | UK | NOT NULL | `RoleCode` enum |
| `name` | `VARCHAR(80)` | | NOT NULL | Tên hiển thị |
| `description` | `VARCHAR(255)` | | NULL | Mô tả |

#### 3. `user_roles` – Bảng trung gian N-N giữa `users` và `roles`
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `user_id` | `BIGINT` | FK → `users(id)`, UK(`user_id,role_id`) | NOT NULL | `uk_user_roles` |
| `role_id` | `BIGINT` | FK → `roles(id)`, UK(`user_id,role_id`) | NOT NULL | Fetch `EAGER` |
| `assigned_at` | `TIMESTAMP` | | NOT NULL | `@PrePersist` |

#### 4. `refresh_tokens` – Lưu vết và thu hồi Refresh Token
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `user_id` | `BIGINT` | FK → `users(id)` | NOT NULL | |
| `token_hash` | `VARCHAR(255)` | UK | NOT NULL | |
| `expires_at` | `TIMESTAMP` | | NOT NULL | |
| `revoked` | `BOOLEAN` | | NOT NULL | `false` |
| `revoked_at` | `TIMESTAMP` | | NULL | |
| `created_at` | `TIMESTAMP` | | NOT NULL | |

#### 5. `password_reset_tokens` – Token đặt lại mật khẩu 1 lần
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `user_id` | `BIGINT` | FK → `users(id)` | NOT NULL | |
| `token_hash` | `VARCHAR(64)` | UK | NOT NULL | SHA-256 hex |
| `expires_at` | `TIMESTAMP` | | NOT NULL | |
| `used` | `BOOLEAN` | | NOT NULL | `false` |
| `used_at` | `TIMESTAMP` | | NULL | |
| `created_at` | `TIMESTAMP` | | NOT NULL | |

#### 6. `system_settings` – Tham số cấu hình hệ thống (tòa nhà, hạn thanh toán, upload, cảnh báo HĐ)
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `setting_key` | `VARCHAR(80)` | UK | NOT NULL | Khóa cấu hình |
| `setting_value` | `VARCHAR(500)` | | NOT NULL | Giá trị |
| `description` | `VARCHAR(255)` | | NULL | |
| `updated_by_user_id` | `BIGINT` | FK → `users(id)` | NULL | |
| `updated_at` | `TIMESTAMP` | | NOT NULL | `@PrePersist`/`@PreUpdate` |

#### 7. `activity_logs` – Nhật ký thao tác hệ thống
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `user_id` | `BIGINT` | FK → `users(id)` | NULL | |
| `username` | `VARCHAR(60)` | | NULL | |
| `action` | `VARCHAR(80)` | | NOT NULL | Tên hành động |
| `entity_type` | `VARCHAR(60)` | | NULL | Loại đối tượng |
| `entity_id` | `BIGINT` | | NULL | ID đối tượng |
| `details` | `VARCHAR(1000)` | | NULL | Chi tiết |
| `ip_address` | `VARCHAR(60)` | | NULL | |
| `created_at` | `TIMESTAMP` | | NOT NULL | |
- **Index (V1):** `idx_activity_logs_created (created_at DESC)`, `idx_activity_logs_entity (entity_type, entity_id)`.

---

### Nhóm 2: Tòa nhà, Tầng & Căn hộ (3 bảng)

#### 8. `buildings` – Tòa nhà chung cư
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `code` | `VARCHAR(20)` | UK | NOT NULL | Mã tòa nhà |
| `name` | `VARCHAR(100)` | | NOT NULL | Tên tòa nhà |
| `address` | `VARCHAR(255)` | | NULL | |
| `description` | `VARCHAR(255)` | | NULL | |
| `status` | `VARCHAR(20)` | | NOT NULL | `"ACTIVE"` |
| `created_at` / `updated_at` | `TIMESTAMP` | | NOT NULL | |

#### 9. `floors` – Tầng trong tòa nhà
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `building_id` | `BIGINT` | FK → `buildings(id)`, UK(`building_id,floor_number`) | NULL | `uk_floors_building_number` |
| `floor_number` | `INT` | UK(`building_id,floor_number`) | NOT NULL | |
| `name` | `VARCHAR(80)` | | NOT NULL | |
| `description` | `VARCHAR(255)` | | NULL | |
| `status` | `VARCHAR(20)` | | NOT NULL | `"ACTIVE"` |
| `created_at` / `updated_at` | `TIMESTAMP` | | NOT NULL | |

#### 10. `apartments` – Căn hộ chung cư
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `building_id` | `BIGINT` | FK → `buildings(id)` | NOT NULL | |
| `floor_id` | `BIGINT` | FK → `floors(id)` | NOT NULL | |
| `floor_number` | `INT` | | NOT NULL | |
| `apartment_number` | `VARCHAR(10)` | | NOT NULL | |
| `apartment_code` | `VARCHAR(30)` | Partial UK | NOT NULL | |
| `area` | `DECIMAL(10,2)` | | NOT NULL | m² |
| `room_count` | `INT` | | NOT NULL | `2` |
| `status` | `VARCHAR(20)` | | NOT NULL | `EMPTY`\|`OCCUPIED`\|`MAINTENANCE` |
| `note` | `VARCHAR(500)` | | NULL | |
| `created_at` / `updated_at` | `TIMESTAMP` | | NOT NULL | |
| `deleted_at` | `TIMESTAMP` | | NULL | Xóa mềm |
- **Indexes & Partial UK (V1 PG & Entity):** `idx_apartments_code_deleted`, `idx_apartments_slot_deleted`, `idx_apartments_status`; PostgreSQL partial unique indexes: `uk_apartments_code_active ON (apartment_code) WHERE deleted_at IS NULL` và `uk_apartments_slot_active ON (building_id, floor_number, apartment_number) WHERE deleted_at IS NULL`.

---

### Nhóm 3: Cư dân, Sở hữu, Cư trú & Phương tiện (4 bảng)

#### 11. `residents` – Hồ sơ nhân khẩu cư dân
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `user_id` | `BIGINT` | FK → `users(id)`, UK (1-1) | NULL | Cho phép cư dân chưa có tài khoản |
| `full_name` | `VARCHAR(120)` | | NOT NULL | |
| `id_card_number` | `VARCHAR(30)` | UK | NULL (V5) | Migration V5 chuyển sang nullable |
| `date_of_birth` | `DATE` | | NULL | |
| `gender` | `VARCHAR(15)` | | NULL | |
| `phone` | `VARCHAR(20)` | | NULL (V5) | Migration V5 chuyển sang nullable |
| `email` | `VARCHAR(120)` | | NULL | |
| `hometown` | `VARCHAR(200)` | | NULL | |
| `status` | `VARCHAR(20)` | | NOT NULL | `"ACTIVE"` |
| `created_at` / `updated_at` | `TIMESTAMP` | | NOT NULL | |
| `deleted_at` | `TIMESTAMP` | | NULL | |

#### 12. `apartment_owners` – Quan hệ chủ sở hữu / đồng sở hữu căn hộ
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `apartment_id` | `BIGINT` | FK → `apartments(id)` | NOT NULL | |
| `resident_id` | `BIGINT` | FK → `residents(id)` | NOT NULL | |
| `ownership_type` | `VARCHAR(20)` | | NOT NULL | `SOLE` \| `CO_OWNER` |
| `ownership_percentage` | `DECIMAL(5,2)` | | NOT NULL | `100.00` |
| `ownership_certificate_no` | `VARCHAR(100)` | | NULL | Số sổ hồng/HĐMB |
| `start_date` / `end_date` | `DATE` | | NOT NULL / NULL | |
| `verification_status` | `VARCHAR(20)` | | NOT NULL | `"APPROVED"` |
| `active` | `BOOLEAN` | | NOT NULL | `true` |
| `source_request_id` | `BIGINT` | | NULL | Tham chiếu lỏng tới `residency_requests.id` |
| `approved_by` | `BIGINT` | FK → `users(id)` | NULL | |
| `approved_at` | `TIMESTAMP` | | NULL | |
| `note` | `VARCHAR(500)` | | NULL | |
| `created_at` / `updated_at` | `TIMESTAMP` | | NOT NULL | |

#### 13. `apartment_residents` – Quan hệ cư trú (Chủ hộ, Thành viên, Người thuê)
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `apartment_id` | `BIGINT` | FK → `apartments(id)` | NOT NULL | |
| `resident_id` | `BIGINT` | FK → `residents(id)` | NOT NULL | |
| `relationship_type` | `VARCHAR(20)` | | NOT NULL | `OWNER`\|`MEMBER`\|`TENANT` |
| `start_date` / `end_date` | `DATE` | | NOT NULL / NULL | |
| `is_primary` | `BOOLEAN` | | NOT NULL | `false` |
| `active` | `BOOLEAN` | | NOT NULL | `true` |
| `status` | `VARCHAR(20)` | | NOT NULL | `ACTIVE`\|`EXPIRED`\|`ENDED` |
| `landlord_name` | `VARCHAR(120)` | | NULL | |
| `landlord_phone` | `VARCHAR(20)` | | NULL | |
| `source_request_id` | `BIGINT` | | NULL | |
| `approved_by` | `BIGINT` | FK → `users(id)` | NULL | |
| `approved_at` | `TIMESTAMP` | | NULL | |
| `note` | `VARCHAR(255)` | | NULL | |
| `created_at` / `updated_at` | `TIMESTAMP` | | NOT NULL | |

#### 14. `vehicles` – Phương tiện gắn với căn hộ & cư dân
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `apartment_id` | `BIGINT` | FK → `apartments(id)` | NOT NULL | |
| `resident_id` | `BIGINT` | FK → `residents(id)` | NOT NULL | |
| `vehicle_type` | `VARCHAR(20)` | | NOT NULL | `MOTORBIKE`\|`CAR`\|`OTHER` |
| `license_plate` | `VARCHAR(30)` | Partial UK | NOT NULL | |
| `brand` / `model` / `color` | `VARCHAR(60/60/30)` | | NULL | |
| `status` | `VARCHAR(20)` | | NOT NULL | `ACTIVE`\|`INACTIVE` |
| `registered_at` / `deactivated_at` | `DATE` | | NOT NULL / NULL | |
| `note` | `VARCHAR(255)` | | NULL | |
| `created_at` / `updated_at` | `TIMESTAMP` | | NOT NULL | |
- **Indexes:** `idx_vehicles_plate_status`, `idx_vehicles_apartment_status`, `idx_vehicles_resident_status`; PostgreSQL partial unique index: `uk_vehicles_plate_active ON (UPPER(license_plate)) WHERE status = 'ACTIVE'`.

---

### Nhóm 4: Xác thực Cư trú & Lời mời (4 bảng)

#### 15. `residency_requests` – Yêu cầu xác nhận cư trú (Online & Offline)
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `resident_id` | `BIGINT` | FK → `residents(id)` | NOT NULL | |
| `apartment_id` | `BIGINT` | FK → `apartments(id)` | NOT NULL | |
| `request_type` | `VARCHAR(30)` | | NOT NULL | `OWNERSHIP`\|`TENANCY`\|`FAMILY_MEMBER` |
| `relationship_type` | `VARCHAR(20)` | | NOT NULL | `OWNER`\|`MEMBER`\|`TENANT` |
| `status` | `VARCHAR(20)` | | NOT NULL | `PENDING`\|`NEED_MORE_INFO`\|`APPROVED`\|`REJECTED`\|`CANCELLED` |
| `channel` | `VARCHAR(20)` | | NOT NULL | `ONLINE`\|`OFFLINE` |
| `created_by` | `BIGINT` | FK → `users(id)` | NULL | |
| `active_dedupe_key` | `VARCHAR(120)` | UK | NULL | `<resId>:<aptId>:<type>` chống gửi trùng khi đang mở |
| `also_residing` | `BOOLEAN` | | NOT NULL | `false` |
| `ownership_type` | `VARCHAR(20)` | | NULL | `SOLE`\|`CO_OWNER` |
| `ownership_percentage` | `DECIMAL(5,2)` | | NULL | |
| `ownership_certificate_no` | `VARCHAR(100)` | | NULL | |
| `sponsor_name` | `VARCHAR(120)` | | NULL | |
| `landlord_name` / `landlord_phone` | `VARCHAR(120/20)` | | NULL | |
| `start_date` / `end_date` | `DATE` | | NOT NULL / NULL | |
| `id_card_number` | `VARCHAR(30)` | | NULL | |
| `note` | `VARCHAR(500)` | | NULL | |
| `submitted_at` | `TIMESTAMP` | | NOT NULL | |
| `reviewed_by` | `BIGINT` | FK → `users(id)` | NULL | |
| `reviewed_at` | `TIMESTAMP` | | NULL | |
| `rejection_reason` | `VARCHAR(500)` | | NULL | |
| `resubmitted_count` | `INT` | | NOT NULL | `0` |
| `created_at` / `updated_at` | `TIMESTAMP` | | NOT NULL | |
- **Indexes (V1):** `idx_residency_requests_status_submitted (status, submitted_at DESC)`, `idx_residency_requests_apt_status (apartment_id, status)`.

#### 16. `residency_documents` – Giấy tờ chứng minh kèm yêu cầu cư trú
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `request_id` | `BIGINT` | FK → `residency_requests(id)` | NOT NULL | |
| `document_type` | `VARCHAR(40)` | | NOT NULL | `DocumentType` enum |
| `file_name` | `VARCHAR(255)` | | NOT NULL | |
| `stored_path` | `VARCHAR(500)` | | NOT NULL | |
| `content_type` | `VARCHAR(100)` | | NULL | |
| `file_size` | `BIGINT` | | NOT NULL | `0` |
| `uploaded_by` | `BIGINT` | FK → `users(id)` | NOT NULL | |
| `uploaded_at` | `TIMESTAMP` | | NOT NULL | |
| `verification_status` | `VARCHAR(20)` | | NOT NULL | `PENDING`\|`APPROVED`\|`REJECTED` |
| `verified_by` | `BIGINT` | FK → `users(id)` | NULL | |
| `verified_at` | `TIMESTAMP` | | NULL | |
| `rejection_reason` | `VARCHAR(500)` | | NULL | |

#### 17. `resident_invitations` – Lời mời thành viên vào căn hộ
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `apartment_id` | `BIGINT` | FK → `apartments(id)` | NOT NULL | |
| `invited_by_user_id` | `BIGINT` | FK → `users(id)` | NOT NULL | |
| `invitee_resident_id` | `BIGINT` | FK → `residents(id)` | NULL | |
| `invitee_name` / `invitee_email` / `invitee_phone` | `VARCHAR(120/120/20)` | | NOT NULL / NULL / NOT NULL | |
| `relationship_type` | `VARCHAR(20)` | | NOT NULL | `MEMBER` |
| `invitation_token_hash` | `VARCHAR(64)` | UK | NOT NULL | |
| `status` | `VARCHAR(20)` | | NOT NULL | `PENDING`\|`ACCEPTED`\|`EXPIRED`\|`CANCELLED` |
| `residency_request_id` | `BIGINT` | | NULL | ID request tạo sau khi accept |
| `start_date` | `DATE` | | NOT NULL | |
| `expires_at` / `accepted_at` | `TIMESTAMP` | | NOT NULL / NULL | |
| `note` | `VARCHAR(500)` | | NULL | |
| `created_at` / `updated_at` | `TIMESTAMP` | | NOT NULL | |

#### 18. `residency_relationship_logs` – Nhật ký lịch sử thay đổi quan hệ cư trú/sở hữu
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `apartment_id` | `BIGINT` | FK → `apartments(id)` | NOT NULL | |
| `resident_id` | `BIGINT` | FK → `residents(id)` | NOT NULL | |
| `request_id` | `BIGINT` | | NULL | |
| `relation_category` | `VARCHAR(30)` | | NOT NULL | |
| `action` | `VARCHAR(50)` | | NOT NULL | |
| `from_status` / `to_status` | `VARCHAR(30)` | | NULL | |
| `reason` / `details` | `VARCHAR(500)` | | NULL | |
| `actor_user_id` | `BIGINT` | FK → `users(id)` | NULL | |
| `created_at` | `TIMESTAMP` | | NOT NULL | |

---

### Nhóm 5: Hợp đồng Căn hộ (2 bảng – Migration V4)

#### 19. `apartment_contracts` – Hợp đồng Mua bán / Thuê / Dịch vụ căn hộ
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `contract_code` | `VARCHAR(50)` | UK | NOT NULL | Mã hợp đồng |
| `contract_type` | `VARCHAR(20)` | | NOT NULL | `SALE`\|`RENT`\|`OTHER` *(Lưu ý enum code `ContractType` là `SALE`, `RENT`, `OTHER`)* |
| `apartment_id` | `BIGINT` | FK → `apartments(id)` | NOT NULL | |
| `signer_resident_id` | `BIGINT` | FK → `residents(id)` | NULL | |
| `signer_name` / `signer_phone` / `signer_email` / `signer_id_card` | `VARCHAR(120/20/120/30)` | | NOT NULL / NULL... | |
| `signer_role` | `VARCHAR(30)` | | NOT NULL | `BUYER`\|`TENANT`\|`REPRESENTATIVE`\|`OTHER` |
| `signed_date` / `start_date` / `end_date` | `DATE` | | NULL / NOT NULL / NULL | |
| `contract_value` | `DECIMAL(18,2)` | | NULL | |
| `status` | `VARCHAR(25)` | | NOT NULL | `DRAFT`\|`PENDING`\|`NEED_MORE_INFO`\|`ACTIVE`\|`EXPIRED`\|`TERMINATED`\|`REJECTED` |
| `also_residing` | `BOOLEAN` | | NOT NULL | `true` |
| `ownership_percentage` | `DECIMAL(5,2)` | | NULL | |
| `document_stored_path` / `document_file_name` / `document_content_type` | `VARCHAR(500/255/100)` | | NULL | |
| `document_file_size` | `BIGINT` | | NULL | `0` |
| `residency_request_id` | `BIGINT` | FK → `residency_requests(id)` | NULL | |
| `linked_owner_id` / `linked_residency_id` | `BIGINT` | FK SQL (V4 PG) | NULL | FK logic trong JPA bằng `Long` |
| `rejection_reason` / `termination_reason` | `VARCHAR(500)` | | NULL | |
| `note` | `VARCHAR(1000)` | | NULL | |
| `last_expiry_alert_days` | `INT` | | NULL | Mốc cảnh báo gần nhất đã gửi |
| `created_by_user_id` | `BIGINT` | FK → `users(id)` | NOT NULL | |
| `verified_by_user_id` / `terminated_by_user_id` | `BIGINT` | FK → `users(id)` | NULL | |
| `verified_at` / `terminated_at` / `deleted_at` | `TIMESTAMP` | | NULL | |
| `version` | `BIGINT` | `@Version` | NOT NULL | `0` (Optimistic Locking) |
| `sync_source` | `VARCHAR(30)` | | NOT NULL | `"HOMEHUB"` |
| `created_at` / `updated_at` | `TIMESTAMP` | | NOT NULL | |
- **Indexes (V4):** `idx_contracts_apartment_status`, `idx_contracts_type_end`, `idx_contracts_signer_res`.

#### 20. `contract_histories` – Lịch sử biến động hợp đồng
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `contract_id` | `BIGINT` | FK → `apartment_contracts(id)` | NOT NULL | |
| `action` | `VARCHAR(50)` | | NOT NULL | `CREATE`, `VERIFY`, `EXTEND`, `TERMINATE`, `AUTO_EXPIRE`... |
| `from_status` / `to_status` | `VARCHAR(30)` | | NULL | |
| `reason` / `detail` | `VARCHAR(500/1000)` | | NULL | |
| `actor_user_id` | `BIGINT` | FK → `users(id)` | NULL | |
| `created_at` | `TIMESTAMP` | | NOT NULL | |
- **Index (V4):** `idx_contract_hist_contract (contract_id, created_at DESC)`.

---

### Nhóm 6: Tài chính – Phí, Hóa đơn & Thanh toán (5 bảng)

#### 21. `fee_types` – Danh mục loại phí dịch vụ
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `code` | `VARCHAR(40)` | UK | NOT NULL | |
| `name` | `VARCHAR(120)` | | NOT NULL | |
| `unit` | `VARCHAR(40)` | | NOT NULL | |
| `calculation_method` | `VARCHAR(30)` | | NOT NULL | `FIXED`\|`PER_SQM`\|`PER_VEHICLE`\|`USAGE` |
| `default_unit_price` | `DECIMAL(15,2)` | | NOT NULL | |
| `category` | `VARCHAR(40)` | | NOT NULL | `FeeCategory` enum |
| `active` | `BOOLEAN` | | NOT NULL | `true` |
| `description` | `VARCHAR(255)` | | NULL | |
| `created_at` / `updated_at` | `TIMESTAMP` | | NOT NULL | |

#### 22. `invoices` – Hóa đơn thanh toán theo căn hộ & kỳ
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `invoice_code` | `VARCHAR(40)` | UK | NOT NULL | |
| `apartment_id` | `BIGINT` | FK → `apartments(id)`, UK(`apartment_id,billing_year,billing_month`) | NOT NULL | `uk_invoices_apartment_period` |
| `billing_month` | `INT` | UK composite | NOT NULL | |
| `billing_year` | `INT` | UK composite | NOT NULL | |
| `due_date` | `DATE` | | NOT NULL | |
| `total_amount` / `paid_amount` / `remaining_amount` | `DECIMAL(15,2)` | | NOT NULL | Mặc định `0` |
| `status` | `VARCHAR(25)` | | NOT NULL | `UNPAID`\|`PARTIALLY_PAID`\|`PAID`\|`OVERDUE`\|`CANCELLED` |
| `note` | `VARCHAR(500)` | | NULL | |
| `created_by_user_id` | `BIGINT` | FK → `users(id)` | NOT NULL | |
| `created_at` / `updated_at` | `TIMESTAMP` | | NOT NULL | |
- **Cascade & Index:** `1-N` `items` (`CascadeType.ALL, orphanRemoval = true`). V1 index: `idx_invoices_status_due (status, due_date)`, `idx_invoices_period (billing_year, billing_month)`.

#### 23. `invoice_items` – Chi tiết khoản phí trong hóa đơn (dạng snapshot)
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `invoice_id` | `BIGINT` | FK → `invoices(id)` | NOT NULL | |
| `fee_type_id` | `BIGINT` | FK → `fee_types(id)` | NOT NULL | |
| `fee_name_snapshot` / `unit_snapshot` | `VARCHAR(120/40)` | | NOT NULL | Lưu cố định tên/đơn vị lúc xuất |
| `calculation_method_snapshot` | `VARCHAR(30)` | | NOT NULL | |
| `quantity` | `DECIMAL(12,2)` | | NOT NULL | `1` |
| `unit_price_snapshot` / `amount` | `DECIMAL(15,2)` | | NOT NULL | |
| `note` | `VARCHAR(255)` | | NULL | |
| `calculation_detail_json` | `TEXT` | | NULL | Thêm ở V6 PG (JSON bậc thang điện/nước) |

#### 24. `payments` – Giao dịch thanh toán & chứng từ chuyển khoản
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `payment_code` | `VARCHAR(40)` | UK | NOT NULL | `TT-...` |
| `invoice_id` | `BIGINT` | FK → `invoices(id)` | NOT NULL | |
| `apartment_id` | `BIGINT` | FK → `apartments(id)` | NOT NULL | |
| `amount` | `DECIMAL(15,2)` | | NOT NULL | |
| `payment_method` | `VARCHAR(25)` | | NOT NULL | `BANK_TRANSFER`\|`CASH` |
| `status` | `VARCHAR(25)` | | NOT NULL | `PENDING`\|`CONFIRMED`\|`REJECTED` |
| `transaction_reference` | `VARCHAR(100)` | UK | NULL | Mã GD ngân hàng duy nhất |
| `transfer_content` | `VARCHAR(200)` | | NULL | |
| `proof_image_url` | `VARCHAR(500)` | | NULL | Ảnh biên lai |
| `note` / `rejection_reason` | `VARCHAR(500)` | | NULL | |
| `recorded_by_user_id` | `BIGINT` | FK → `users(id)` | NOT NULL | |
| `confirmed_by_user_id` | `BIGINT` | FK → `users(id)` | NULL | |
| `paid_at` / `confirmed_at` | `TIMESTAMP` | | NOT NULL / NULL | |
| `created_at` / `updated_at` | `TIMESTAMP` | | NOT NULL | |
- **Indexes (V1):** `idx_payments_invoice_status (invoice_id, status)`, `idx_payments_apartment_paid (apartment_id, paid_at DESC)`.

#### 25. `payment_accounts` – Tài khoản ngân hàng nhận tiền của BQL (sinh VietQR)
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `bank_name` / `bank_code` | `VARCHAR(120/30)` | | NOT NULL | |
| `account_number` / `account_holder` | `VARCHAR(50/120)` | | NOT NULL | |
| `qr_template_url` | `VARCHAR(500)` | | NULL | |
| `active` | `BOOLEAN` | | NOT NULL | `true` |
| `created_at` / `updated_at` | `TIMESTAMP` | | NOT NULL | |

---

### Nhóm 7: Điện Nước, Kỳ ghi & Biểu giá bậc thang (5 bảng – V2 & V6)

#### 26. `utility_billing_periods` – Kỳ ghi chỉ số điện/nước hàng tháng
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `utility_type` | `VARCHAR(20)` | UK(`utility_type,billing_year,billing_month`) | NOT NULL | `ELECTRICITY`\|`WATER` |
| `billing_month` / `billing_year` | `INT` | UK composite | NOT NULL | |
| `start_date` / `end_date` | `DATE` | | NOT NULL | |
| `reminder_at` / `lock_at` | `TIMESTAMP` | | NULL | |
| `assigned_user_id` | `BIGINT` | FK → `users(id)` | NULL | |
| `status` | `VARCHAR(20)` | | NOT NULL | `OPEN`\|`LOCKED`\|`CLOSED` |
| `total_apartments` | `INT` | | NOT NULL | `0` |
| `auto_generated` / `reminder_sent` | `BOOLEAN` | | NOT NULL | `false` |
| `note` | `VARCHAR(500)` | | NULL | |
| `created_by_user_id` | `BIGINT` | FK → `users(id)` | NULL | |
| `created_at` / `updated_at` | `TIMESTAMP` | | NOT NULL | |
- **Indexes:** `uk_utility_periods_type_ym`, `idx_utility_periods_status_ym (status, billing_year, billing_month)`.

#### 27. `utility_meter_readings` – Bản ghi chỉ số công tơ & kết quả AI OCR / Tính tiền
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `apartment_id` | `BIGINT` | FK → `apartments(id)`, UK(`apartment_id,utility_type,billing_year,billing_month`) | NOT NULL | `uk_utility_readings_apt_type_period` |
| `period_id` | `BIGINT` | FK → `utility_billing_periods(id)` | NULL | |
| `utility_type` | `VARCHAR(20)` | UK composite | NOT NULL | `ELECTRICITY`\|`WATER` |
| `billing_month` / `billing_year` | `INT` | UK composite | NOT NULL | |
| `previous_index` / `current_index` / `consumption` | `DECIMAL(12,2)` | | NOT NULL / NULL / NOT NULL | `@PrePersist` tính `consumption` |
| `status` | `VARCHAR(30)` | | NOT NULL | `NOT_RECORDED`\|`RECORDED`\|`PENDING_CONFIRMATION`\|`CONFIRMED`\|`ANOMALY`\|`BILLED` |
| `note` / `meter_image_url` | `VARCHAR(255/500)` | | NULL | |
| `ai_detected_index` | `DECIMAL(12,2)` | | NULL | |
| `ai_detected_utility_type` | `VARCHAR(20)` | | NULL | |
| `ai_confidence` | `DECIMAL(5,4)` | | NULL | |
| `ai_model` / `ai_method` / `ai_image_quality` / `ai_raw_note` | `VARCHAR(80/50/40/500)` | | NULL | |
| `ai_detected_at` | `TIMESTAMP` | | NULL | |
| `anomaly_flag` / `anomaly_reason` | `BOOLEAN / VARCHAR(300)` | | NOT NULL (`false`) / NULL | |
| `recorded_by_user_id` / `confirmed_by_user_id` / `assigned_technician_id` | `BIGINT` | FK → `users(id)` | NULL | |
| `recorded_at` / `confirmed_at` / `billed_at` | `TIMESTAMP` | | NULL | |
| `tariff_id` / `billed_invoice_id` | `BIGINT` | | NULL | Snapshot tham chiếu |
| `tariff_code_snapshot` / `tariff_breakdown_json` | `VARCHAR(50) / TEXT` | | NULL | |
| `calculated_subtotal` / `calculated_vat_amount` / `calculated_surcharge_amount` / `calculated_total_amount` | `DECIMAL(15,2)` | | NULL | |
- **Indexes:** `idx_utility_period_type`, `idx_utility_status_period`.

#### 28. `utility_tariffs` – Biểu giá điện/nước
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `code` | `VARCHAR(50)` | UK | NOT NULL | |
| `name` | `VARCHAR(150)` | | NOT NULL | |
| `utility_type` / `pricing_method` | `VARCHAR(20)` | | NOT NULL | `UtilityType`, `FLAT`\|`TIERED` |
| `fixed_unit_price` | `DECIMAL(15,2)` | | NULL | |
| `vat_percent` / `surcharge_percent` | `DECIMAL(5,2)` | | NOT NULL | `0` |
| `surcharge_fixed` | `DECIMAL(15,2)` | | NOT NULL | `0` |
| `effective_from` / `effective_to` | `DATE` | | NOT NULL / NULL | |
| `active` | `BOOLEAN` | | NOT NULL | `true` |
| `description` | `VARCHAR(500)` | | NULL | |
| `created_by_user_id` / `updated_by_user_id` | `BIGINT` | FK → `users(id)` | NULL | |
| `created_at` / `updated_at` | `TIMESTAMP` | | NOT NULL | |
- **Cascade & Index:** `1-N` `tiers` (`CascadeType.ALL, orphanRemoval = true, OrderBy tierOrder ASC`). Index: `idx_utility_tariffs_type_active_eff`.

#### 29. `utility_tariff_tiers` – Chi tiết từng bậc thang của biểu giá
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `tariff_id` | `BIGINT` | FK → `utility_tariffs(id)` (`ON DELETE CASCADE`) | NOT NULL | |
| `tier_order` | `INT` | | NOT NULL | |
| `label` | `VARCHAR(80)` | | NULL | |
| `min_units` / `max_units` | `DECIMAL(12,2)` | | NOT NULL / NULL | |
| `unit_price` | `DECIMAL(15,2)` | | NOT NULL | |

#### 30. `utility_tariff_histories` – Nhật ký thay đổi biểu giá
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `tariff_id` | `BIGINT` | | NOT NULL | Tham chiếu lỏng (không FK SQL để giữ log) |
| `tariff_code` | `VARCHAR(50)` | | NOT NULL | |
| `action` | `VARCHAR(30)` | | NOT NULL | |
| `snapshot_json` | `TEXT` | | NOT NULL | |
| `changed_by_user_id` | `BIGINT` | FK → `users(id)` | NULL | |
| `changed_by_name` / `note` | `VARCHAR(120/300)` | | NULL | |
| `created_at` | `TIMESTAMP` | | NOT NULL | |

---

### Nhóm 8: Phản ánh Sự cố & Bảo trì Tài sản (10 bảng)

#### 31. `complaint_categories` – Danh mục loại sự cố
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `code` | `VARCHAR(40)` | UK | NOT NULL | `TECHNICAL`, `CLEANING`, `SECURITY`, `ENVIRONMENT`, `UTILITIES`, `OTHER` |
| `name` | `VARCHAR(100)` | | NOT NULL | |
| `description` | `VARCHAR(255)` | | NULL | |
| `active` | `BOOLEAN` | | NOT NULL | `true` |
| `created_at` | `TIMESTAMP` | | NOT NULL | |

#### 32. `complaints` – Hồ sơ phản ánh cư dân
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `code` | `VARCHAR(30)` | UK | NOT NULL | `PA-YYYY-NNN` |
| `apartment_id` | `BIGINT` | FK → `apartments(id)` | NOT NULL | |
| `resident_id` | `BIGINT` | FK → `residents(id)`, UK(`resident_id,client_request_id`) | NOT NULL | `uk_complaints_resident_client_req` |
| `category_id` | `BIGINT` | FK → `complaint_categories(id)` | NOT NULL | |
| `title` | `VARCHAR(200)` | | NOT NULL | |
| `description` | `TEXT` | | NOT NULL | |
| `location_detail` | `VARCHAR(255)` | | NULL | |
| `priority` | `VARCHAR(20)` | | NOT NULL | `LOW`\|`MEDIUM`\|`HIGH`\|`URGENT` |
| `status` | `VARCHAR(30)` | | NOT NULL | `PENDING`\|`CONFIRMED`\|`ASSIGNED`\|`IN_PROGRESS`\|`WAITING_RESIDENT`\|`RESOLVED`\|`CLOSED`\|`REJECTED` |
| `rejection_reason` / `resolution_summary` | `VARCHAR(500)` / `TEXT` | | NULL | |
| `ai_summary` / `ai_suggested_priority` / `ai_suggested_category_code` / `client_request_id` | `VARCHAR(500/20/40/64)` | | NULL | Idempotency + metadata AI |
| `due_date` / `resolved_at` / `closed_at` | `TIMESTAMP` | | NULL | |
| `created_at` / `updated_at` | `TIMESTAMP` | | NOT NULL | |
- **Indexes (V1):** `idx_complaints_status_priority`, `idx_complaints_apartment_created`.

#### 33. `complaint_assignments` – Phân công kỹ thuật viên
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `complaint_id` | `BIGINT` | FK → `complaints(id)`, Partial UK | NOT NULL | |
| `technician_id` | `BIGINT` | FK → `users(id)` | NOT NULL | |
| `assigned_by_user_id` | `BIGINT` | FK → `users(id)` | NOT NULL | |
| `assigned_at` | `TIMESTAMP` | | NOT NULL | |
| `accepted_at` / `due_date` | `TIMESTAMP` | | NULL | |
| `is_current` | `BOOLEAN` | | NOT NULL | `true` |
| `status` | `VARCHAR(30)` | | NOT NULL | `ASSIGNED`\|`ACCEPTED`\|`REASSIGNED`\|`COMPLETED`\|`RETURNED` |
| `note` | `VARCHAR(500)` | | NULL | |
- **Indexes:** `idx_complaint_assignments_current`, `idx_complaint_assignments_tech_current`; PG partial unique index: `uk_complaint_assignments_current ON (complaint_id) WHERE is_current = true`.

#### 34. `complaint_attachments` – Ảnh đính kèm hiện trường & sau sửa chữa
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `complaint_id` | `BIGINT` | FK → `complaints(id)` | NOT NULL | |
| `uploaded_by_user_id` | `BIGINT` | FK → `users(id)` | NOT NULL | |
| `attachment_stage` | `VARCHAR(20)` | | NOT NULL | `REPORT`\|`BEFORE_FIX`\|`AFTER_FIX`\|`COMMENT` |
| `file_url` / `file_name` / `file_type` | `VARCHAR(500/255/100)` | | NOT NULL / NOT NULL / NULL | |
| `file_size` | `BIGINT` | | NULL | |
| `created_at` | `TIMESTAMP` | | NOT NULL | |

#### 35. `complaint_comments` – Trao đổi bình luận trong phản ánh
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `complaint_id` | `BIGINT` | FK → `complaints(id)` | NOT NULL | |
| `user_id` | `BIGINT` | FK → `users(id)` | NOT NULL | |
| `content` | `TEXT` | | NOT NULL | |
| `created_at` | `TIMESTAMP` | | NOT NULL | |

#### 36. `complaint_status_history` – Lịch sử chuyển trạng thái phản ánh
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `complaint_id` | `BIGINT` | FK → `complaints(id)` | NOT NULL | |
| `from_status` / `to_status` | `VARCHAR(30)` | | NULL / NOT NULL | |
| `changed_by_user_id` | `BIGINT` | FK → `users(id)` | NOT NULL | |
| `note` | `VARCHAR(500)` | | NULL | |
| `created_at` | `TIMESTAMP` | | NOT NULL | |

#### 37. `complaint_ratings` – Đánh giá chất lượng xử lý (1-1 với `complaints`)
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `complaint_id` | `BIGINT` | FK → `complaints(id)`, UK (1-1) | NOT NULL | Tối đa 1 đánh giá/phản ánh |
| `resident_id` | `BIGINT` | FK → `residents(id)` | NOT NULL | |
| `rating` | `INT` | | NOT NULL | 1–5 |
| `feedback` | `VARCHAR(500)` | | NULL | |
| `created_at` | `TIMESTAMP` | | NOT NULL | |

#### 38. `building_assets` – Tài sản / Thiết bị kỹ thuật tòa nhà (V2)
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `code` | `VARCHAR(40)` | UK | NOT NULL | |
| `name` | `VARCHAR(150)` | | NOT NULL | |
| `category` | `VARCHAR(40)` | | NOT NULL | |
| `building_id` | `BIGINT` | FK → `buildings(id)` | NULL | |
| `location` / `serial_number` | `VARCHAR(200/100)` | | NULL | |
| `status` | `VARCHAR(30)` | | NOT NULL | `"ACTIVE"` |
| `installed_date` | `DATE` | | NULL | |
| `note` | `VARCHAR(500)` | | NULL | |
| `created_at` / `updated_at` | `TIMESTAMP` | | NOT NULL | |

#### 39. `maintenance_schedules` – Lịch bảo trì định kỳ (V2)
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `asset_id` | `BIGINT` | FK → `building_assets(id)` | NOT NULL | |
| `title` / `description` | `VARCHAR(180/500)` | | NOT NULL / NULL | |
| `frequency_days` | `INT` | | NOT NULL | |
| `next_due_date` | `DATE` | | NOT NULL | |
| `assigned_technician_id` | `BIGINT` | FK → `users(id)` | NULL | |
| `active` | `BOOLEAN` | | NOT NULL | `true` |
| `last_completed_at` | `TIMESTAMP` | | NULL | |
| `created_at` / `updated_at` | `TIMESTAMP` | | NOT NULL | |
- **Index (V2):** `idx_maint_sched_due_active (active, next_due_date)`.

#### 40. `maintenance_logs` – Nhật ký bảo trì thiết bị (V2)
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `asset_id` | `BIGINT` | FK → `building_assets(id)` | NOT NULL | |
| `schedule_id` | `BIGINT` | FK → `maintenance_schedules(id)` | NULL | |
| `performed_by_user_id` | `BIGINT` | FK → `users(id)` | NOT NULL | |
| `performed_at` | `TIMESTAMP` | | NOT NULL | |
| `result` | `VARCHAR(30)` | | NOT NULL | |
| `cost` | `DECIMAL(15,2)` | | NOT NULL | `0` |
| `summary` | `VARCHAR(1000)` | | NOT NULL | |
- **Index (V2):** `idx_maint_logs_asset_time (asset_id, performed_at DESC)`.

---

### Nhóm 9: Thông báo, Tài liệu, Chat & Đồng bộ Google Sheets (15 bảng)

#### 41. `announcements` – Bảng tin thông báo tòa nhà
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `title` / `content` | `VARCHAR(200)` / `TEXT` | | NOT NULL | |
| `target_type` | `VARCHAR(30)` | | NOT NULL | `ALL_RESIDENTS`\|`APARTMENT`\|`ROLE` |
| `target_role` | `VARCHAR(30)` | | NULL | |
| `target_apartment_id` | `BIGINT` | FK → `apartments(id)` | NULL | |
| `announcement_type` | `VARCHAR(30)` | | NOT NULL | `GENERAL`\|`MAINTENANCE`\|`BILLING`\|`URGENT` |
| `created_by_user_id` | `BIGINT` | FK → `users(id)` | NOT NULL | |
| `published_at` / `created_at` / `updated_at` | `TIMESTAMP` | | NOT NULL | |

#### 42. `notifications` – Thông báo cá nhân từng User
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `user_id` | `BIGINT` | FK → `users(id)` | NOT NULL | |
| `title` / `content` | `VARCHAR(200/500)` | | NOT NULL | |
| `type` | `VARCHAR(30)` | | NOT NULL | `NotificationType` enum |
| `reference_type` / `reference_id` | `VARCHAR(40)` / `BIGINT` | | NULL | |
| `is_read` | `BOOLEAN` | | NOT NULL | `false` |
| `read_at` / `created_at` | `TIMESTAMP` | | NULL / NOT NULL | |
- **Index (V1):** `idx_notifications_user_read_created (user_id, is_read, created_at DESC)`.

#### 43. `building_documents` – Kho tài liệu & nội quy (V3)
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `title` / `category` | `VARCHAR(200/40)` | | NOT NULL | |
| `description` / `content_summary` | `VARCHAR(500/2000)` | | NULL | |
| `file_name` / `stored_path` / `content_type` | `VARCHAR(255/500/100)` | | NOT NULL / NOT NULL / NULL | |
| `file_size` | `BIGINT` | | NOT NULL | `0` |
| `published` | `BOOLEAN` | | NOT NULL | `true` |
| `uploaded_by_user_id` | `BIGINT` | FK → `users(id)` | NULL | |
| `created_at` / `updated_at` | `TIMESTAMP` | | NOT NULL | |
- **Index (V3):** `idx_building_docs_pub_cat (published, category, created_at DESC)`.

#### 44. `chat_rooms` – Phòng chat (V7 + V8)
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `room_code` | `VARCHAR(80)` | UK | NOT NULL | |
| `name` / `description` | `VARCHAR(150/500)` | | NOT NULL / NULL | |
| `room_type` | `VARCHAR(30)` | | NOT NULL | `COMMUNITY`\|`FLOOR`\|`INTERNAL_MANAGEMENT`\|`INTERNAL_TECHNICIAN`\|`DIRECT`\|`CUSTOM_GROUP` |
| `floor_number` / `building_id` / `created_by_user_id` | `INT / BIGINT / BIGINT` | FK SQL ở V7 (`buildings`, `users`) | NULL | Trong JPA để kiểu scalar `Long` |
| `is_system_default` / `is_private` | `BOOLEAN` | | NOT NULL | `false` |
| `avatar_url` | `VARCHAR(600)` | | NULL | Thêm ở V8 |
| `last_message_id` / `last_message_sender_name` / `last_message_preview` / `last_message_at` | `BIGINT/VARCHAR(150/255)/TIMESTAMP` | | NULL | `last_message_sender_name` thêm ở V8 |
| `created_at` / `updated_at` | `TIMESTAMP` | | NOT NULL | |
- **Indexes (V7):** `idx_chat_rooms_type_floor`, `idx_chat_rooms_last_msg`.

#### 45. `chat_members` – Thành viên phòng chat & quyền kiểm duyệt (V7 + V8)
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `room_id` | `BIGINT` | FK → `chat_rooms(id) ON DELETE CASCADE`, UK(`room_id,user_id`) | NOT NULL | `uk_chat_members_room_user` |
| `user_id` | `BIGINT` | FK → `users(id) ON DELETE CASCADE`, UK(`room_id,user_id`) | NOT NULL | |
| `member_role` | `VARCHAR(20)` | | NOT NULL | `OWNER`\|`ADMIN`\|`MEMBER` |
| `is_active` / `is_auto_managed` / `muted` / `is_banned` / `is_restricted` | `BOOLEAN` | | NOT NULL | Mặc định `active=true`, còn lại `false` (`banned`/`restricted` thêm ở V8) |
| `restricted_reason` / `restricted_by_user_id` / `restricted_at` | `VARCHAR(300)/BIGINT/TIMESTAMP` | FK PG V8 → `users(id)` | NULL | Thêm ở V8 |
| `last_read_message_id` / `last_read_at` | `BIGINT / TIMESTAMP` | | NULL | |
| `joined_at` / `updated_at` | `TIMESTAMP` | | NOT NULL | |

#### 46. `chat_messages` – Tin nhắn chat (V7 + V8)
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `room_id` | `BIGINT` | FK → `chat_rooms(id) ON DELETE CASCADE`, UK(`room_id,sender_user_id,client_message_id`) | NOT NULL | |
| `sender_user_id` | `BIGINT` | FK → `users(id)`, UK composite | NOT NULL | |
| `reply_to_message_id` | `BIGINT` | FK → `chat_messages(id) ON DELETE SET NULL` | NULL | Self-referencing FK |
| `client_message_id` | `VARCHAR(80)` | UK composite | NULL | Idempotency |
| `message_type` | `VARCHAR(20)` | | NOT NULL | `TEXT`\|`IMAGE`\|`FILE`\|`MIXED`\|`SYSTEM` |
| `content` | `TEXT` | | NULL | |
| `is_recalled` / `recalled_by_user_id` / `recalled_at` | `BOOLEAN/BIGINT/TIMESTAMP` | | `NOT NULL(false)` / NULL | |
| `is_edited` / `edited_at` | `BOOLEAN/TIMESTAMP` | | `NOT NULL(false)` / NULL | V8 |
| `is_deleted` / `deleted_by_user_id` / `deleted_at` | `BOOLEAN/BIGINT/TIMESTAMP` | | `NOT NULL(false)` / NULL | V8 |
| `created_at` / `updated_at` | `TIMESTAMP` | | NOT NULL | |
- **Indexes (V7/V8):** `idx_chat_messages_room_id`, `idx_chat_messages_room_created`, `idx_chat_messages_room_deleted_id` (PG).

#### 47. `chat_message_attachments` – Tệp đính kèm tin nhắn (V7)
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `message_id` | `BIGINT` | FK → `chat_messages(id) ON DELETE CASCADE` | NOT NULL | |
| `room_id` / `uploader_user_id` | `BIGINT` | FK SQL ở V7 | NOT NULL | Scalar `Long` trong JPA |
| `file_name` / `stored_path` / `content_type` | `VARCHAR(255/600/120)` | | NOT NULL | |
| `file_size` | `BIGINT` | | NOT NULL | |
| `attachment_kind` | `VARCHAR(20)` | | NOT NULL | `IMAGE`\|`FILE` |
| `created_at` | `TIMESTAMP` | | NOT NULL | |

#### 48. `chat_message_reads` – Biên nhận đã đọc từng tin nhắn (V7)
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `message_id` | `BIGINT` | FK → `chat_messages(id) ON DELETE CASCADE`, UK(`message_id,user_id`) | NOT NULL | `uk_chat_reads_msg_user` |
| `room_id` | `BIGINT` | FK SQL V7 → `chat_rooms(id)` | NOT NULL | Scalar `Long` trong JPA |
| `user_id` | `BIGINT` | FK → `users(id) ON DELETE CASCADE`, UK | NOT NULL | |
| `read_at` | `TIMESTAMP` | | NOT NULL | |

#### 49. `chat_pinned_messages` – Tin nhắn được ghim trong phòng (V7)
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `room_id` | `BIGINT` | FK → `chat_rooms(id) ON DELETE CASCADE`, UK(`room_id,message_id`) | NOT NULL | `uk_chat_pinned_room_msg` |
| `message_id` | `BIGINT` | FK → `chat_messages(id) ON DELETE CASCADE`, UK | NOT NULL | |
| `pinned_by_user_id` | `BIGINT` | FK → `users(id)` | NOT NULL | |
| `is_active` | `BOOLEAN` | | NOT NULL | `true` |
| `pinned_at` / `unpinned_at` | `TIMESTAMP` | | NOT NULL / NULL | |

#### 50. `chat_user_blocks` – Danh sách chặn chat 1-1 giữa người dùng (V8)
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `blocker_user_id` | `BIGINT` | FK → `users(id) ON DELETE CASCADE`, UK(`blocker_user_id,blocked_user_id`) | NOT NULL | `uk_chat_user_blocks_pair` |
| `blocked_user_id` | `BIGINT` | FK → `users(id) ON DELETE CASCADE`, UK | NOT NULL | |
| `reason` | `VARCHAR(300)` | | NULL | |
| `created_at` | `TIMESTAMP` | | NOT NULL | |

#### 51. `google_sheets_config` – Cấu hình kết nối Google Sheets (V4)
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `enabled` / `paused` | `BOOLEAN` | | NOT NULL | `false` |
| `spreadsheet_id` / `spreadsheet_name` | `VARCHAR(180/200)` | | NULL | `"HOMEHUB - BUILDING MANAGEMENT"` |
| `sync_mode` / `sync_interval_seconds` | `VARCHAR(20) / INT` | | NOT NULL | `"MANUAL"` / `300` |
| `enabled_modules` / `last_cursor` | `VARCHAR(1000/120)` | | NULL | |
| `last_sync_at` | `TIMESTAMP` | | NULL | |
| `updated_by_user_id` | `BIGINT` | FK → `users(id)` | NULL | |
| `updated_at` | `TIMESTAMP` | | NOT NULL | |

#### 52. `google_sheets_entity_mappings` – Ánh xạ `stableKey` giữa bản ghi DB và dòng Sheet (V4)
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `module_name` | `VARCHAR(40)` | UK(`module_name,entity_id`) | NOT NULL | `uk_gs_mapping_mod_entity` |
| `entity_id` | `BIGINT` | UK composite | NOT NULL | |
| `stable_key` | `VARCHAR(80)` | UK | NOT NULL | |
| `sheet_name` | `VARCHAR(80)` | | NOT NULL | |
| `last_synced_version` / `last_remote_hash` / `last_synced_at` / `last_sync_source` | `BIGINT/VARCHAR(128)/TIMESTAMP/VARCHAR(30)` | | NULL | Default version `0`, source `"HOMEHUB"` |

#### 53. `google_sheets_sync_queue` – Hàng đợi đẩy dữ liệu bất đồng bộ (V4)
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `module_name` / `entity_id` | `VARCHAR(40) / BIGINT` | | NOT NULL | |
| `action` / `status` | `VARCHAR(20)` | | NOT NULL | `"UPSERT"` / `"PENDING"` |
| `retry_count` / `next_retry_at` / `last_error` | `INT / TIMESTAMP / VARCHAR(1000)` | | NOT NULL(`0`) / NULL / NULL | |
| `created_at` / `updated_at` | `TIMESTAMP` | | NOT NULL | |
- **Index (V4):** `idx_gs_queue_status_retry (status, next_retry_at, created_at)`.

#### 54. `google_sheets_sync_logs` – Nhật ký các phiên đồng bộ (V4)
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `module_name` / `sheet_name` / `direction` / `sync_mode` | `VARCHAR(40/80/30/20)` | | NOT NULL (trừ `sheet_name`) | |
| `success_count` / `failed_count` | `INT` | | NOT NULL | `0` |
| `status` / `error_message` | `VARCHAR(20/1000)` | | NOT NULL / NULL | |
| `actor_user_id` / `actor_username` | `BIGINT / VARCHAR(80)` | FK SQL V4 PG → `users(id)` | NULL | Scalar `Long` trong JPA |
| `started_at` / `finished_at` | `TIMESTAMP` | | NOT NULL / NULL | |
- **Index (V4):** `idx_gs_logs_time (started_at DESC)`.

#### 55. `google_sheets_conflicts` – Xung đột dữ liệu hai chiều chờ phân giải (V4)
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `module_name` / `entity_id` / `stable_key` / `sheet_name` | `VARCHAR(40)/BIGINT/VARCHAR(80)/VARCHAR(80)` | | NOT NULL | |
| `local_snapshot_json` / `remote_snapshot_json` | `TEXT` | | NULL | |
| `local_version` / `remote_version` | `BIGINT` | | NULL | |
| `status` | `VARCHAR(35)` | | NOT NULL | `"OPEN"` |
| `resolved_by_user_id` | `BIGINT` | FK → `users(id)` | NULL | |
| `resolved_at` / `resolution_note` | `TIMESTAMP / VARCHAR(500)` | | NULL | |
| `created_at` | `TIMESTAMP` | | NOT NULL | |
- **Index (V4):** `idx_gs_conflicts_status (status, created_at DESC)`.

---

## 3. Tổng hợp Quan hệ 1-1, 1-N, N-N & Cascade Behavior

| Quan hệ tiêu biểu | Loại | Cascade / Hành vi xóa |
|---|---|---|
| `User` ↔ `Resident` | `1-1` (`residents.user_id` unique) | Không cascade delete; khóa User đặt `Resident.status = INACTIVE`. |
| `Complaint` ↔ `ComplaintRating` | `1-1` (`complaint_ratings.complaint_id` unique) | Quản lý qua Repository. |
| `User` ↔ `Role` (qua `UserRole`) | `N-N` | `User.userRoles` dùng `CascadeType.ALL, orphanRemoval = true`. |
| `Invoice` → `InvoiceItem` | `1-N` | `CascadeType.ALL, orphanRemoval = true`. |
| `UtilityTariff` → `UtilityTariffTier` | `1-N` | `CascadeType.ALL, orphanRemoval = true` + SQL `ON DELETE CASCADE`. |
| `ChatRoom` → `ChatMember` / `ChatMessage` / `ChatPinnedMessage` | `1-N` | Hibernate `@OnDelete(action = CASCADE)` + SQL V7 `ON DELETE CASCADE`. |
| `ChatMessage` → `ChatMessageAttachment` / `ChatMessageRead` / `ChatPinnedMessage` | `1-N` | `@OnDelete(CASCADE)` + SQL `ON DELETE CASCADE`. |
| `ChatMessage` → `ChatMessage` (`reply_to_message_id`) | Self `1-N` | SQL V7 `ON DELETE SET NULL`. |
| `Building` → `Floor` → `Apartment` | `1-N` → `1-N` | Không cascade delete; Service chặn xóa nếu còn dữ liệu con active. |

---

## 4. Lịch sử Flyway Migration (`V1`–`V8`) & Điểm khác biệt Entity vs DB vật lý

### 4.1. Bảng tóm tắt Flyway `V1`–`V8`
- **`V1__constraints_and_indexes.sql`**: Xóa constraint unique cứng trên `apartments` (`PG`), tạo 4 partial unique index (`apartments`, `complaint_assignments`, `vehicles`) trên PostgreSQL và 11 index hiệu năng chung cho PG & MySQL.
- **`V2__utility_and_maintenance.sql`**: Tạo 4 bảng (`utility_meter_readings`, `building_assets`, `maintenance_schedules`, `maintenance_logs`) trên PG + 3 index trên cả 2 dialect.
- **`V3__building_documents.sql`**: Tạo bảng `building_documents` (PG) + index `idx_building_docs_pub_cat`.
- **`V4__contracts_invoices_google_sheets.sql`**: Tạo 7 bảng (`apartment_contracts`, `contract_histories`, `google_sheets_*`) trên cả PG (có FK SQL) & MySQL (không FK SQL).
- **`V5__nullable_resident_phone.sql`**: Nới lỏng `residents.phone` và `residents.id_card_number` thành nullable.
- **`V6__ai_utility_meter_and_tariffs.sql`**: Tạo 4 bảng biểu giá & kỳ ghi (`utility_billing_periods`, `utility_tariffs`, `utility_tariff_tiers`, `utility_tariff_histories`), bổ sung cột AI Vision/Tariff cho `utility_meter_readings` & `calculation_detail_json` cho `invoice_items` trên **PG** (MySQL V6 chỉ chỉnh nullable 2 cột).
- **`V7__floating_realtime_chat.sql`**: Tạo 6 bảng chat (`chat_rooms`, `chat_members`, `chat_messages`, `chat_message_attachments`, `chat_message_reads`, `chat_pinned_messages`).
- **`V8__chat_enhancements.sql`**: Bổ sung cột `avatar_url`, `last_message_sender_name`, `is_banned`, `is_restricted`, `is_edited`, `is_deleted` và tạo bảng `chat_user_blocks`.

### 4.2. Khác biệt quan trọng giữa JPA Entity (Class) và CSDL vật lý (ERD)
1. **FK dạng Scalar `Long` trong Entity nhưng có FK SQL ở DB (hoặc ngược lại):**
   - `ChatRoom.buildingId`, `ChatRoom.createdByUserId`, `ChatMember.restrictedByUserId`, `ChatMessage.recalledByUserId`, `ChatMessage.deletedByUserId`, `ChatMessageAttachment.roomId`, `ChatMessageAttachment.uploaderUserId`, `ChatMessageRead.roomId`, `GoogleSheetsSyncLog.actorUserId`, `ApartmentContract.linkedOwnerId`, `ApartmentContract.linkedResidencyId`: Trong Java Entity khai báo kiểu `Long` thuần thay vì `@ManyToOne`, nhưng trong Flyway PostgreSQL (`V4`, `V7`, `V8`) vẫn có `FOREIGN KEY` vật lý!
   - Ngược lại, `ApartmentOwner.sourceRequestId`, `ApartmentResident.sourceRequestId`, `ResidencyRelationshipLog.requestId`, `ResidentInvitation.residencyRequestId`, `UtilityMeterReading.tariffId`, `UtilityMeterReading.billedInvoiceId`, `UtilityTariffHistory.tariffId` là **tham chiếu lỏng (loose ID)** ở cả Java lẫn SQL (không tạo FK vật lý để giữ log/snapshot độc lập).
2. **Partial Unique Index chỉ tồn tại trên PostgreSQL & `PostgresSchemaHardener`:** MySQL không hỗ trợ `CREATE UNIQUE INDEX ... WHERE ...`, nên MySQL dựa hoàn toàn vào kiểm tra ở `BuildingService` / `VehicleService` / `ComplaintService`.
3. **V6 MySQL vs Hibernate:** Trên Docker Compose MySQL nếu bật `JPA_DDL_AUTO=validate` mà không chạy `update` trước thì các cột mới thêm ở V6 PostgreSQL cần được cập nhật vào schema MySQL tương ứng.
