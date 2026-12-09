# Thiết kế Cơ sở Dữ liệu — BuildingCare

## 1. Danh sách bảng (32 bảng)

### Nhóm 1: Tài khoản, Phân quyền & Hệ thống
1. `users`: Lưu thông tin đăng nhập, mật khẩu băm BCrypt (`password_hash`), trạng thái (`ACTIVE`/`LOCKED`), soft-delete (`deleted_at`).
2. `roles`: Danh mục 5 vai trò cố định (`ADMIN`, `MANAGER`, `ACCOUNTANT`, `TECHNICIAN`, `RESIDENT`).
3. `user_roles`: Bảng nối N-N giữa `users` và `roles` (`UNIQUE(user_id, role_id)`).
4. `refresh_tokens` *(bảng bổ sung)*: Lưu hash của Refresh Token, thời hạn `expires_at` và trạng thái thu hồi `revoked` để đảm bảo đăng xuất thu hồi token thực sự ở server.
4b. `password_reset_tokens` *(bảng bổ sung)*: Lưu SHA-256 hash của token đặt lại mật khẩu (`UNIQUE(token_hash)`), thời hạn `expires_at`, trạng thái đã dùng `used` / `used_at`.
5. `activity_logs`: Nhật ký thao tác quan trọng (đăng nhập, khóa tài khoản, tạo hóa đơn, xác nhận thanh toán, xử lý phản ánh).
6. `system_settings` *(bảng bổ sung)*: Cấu hình chung của tòa nhà (tên tòa nhà, cho phép thanh toán một phần, hạn thanh toán mặc định, giới hạn dung lượng upload).

### Nhóm 2: Tòa nhà, Cư dân, Sở hữu & Xác minh cư trú
7. `buildings` *(bảng bổ sung)*: Danh mục tòa nhà (`code` `UNIQUE`, `name`, `address`, `status`).
8. `floors`: Danh sách tầng thuộc tòa nhà (`building_id`, `UNIQUE(building_id, floor_number)`).
9. `apartments`: Căn hộ thuộc tòa nhà & tầng (`building_id`, `floor_id`, `floor_number`, `apartment_number`, `apartment_code` `UNIQUE` tự sinh `building.code + pad2(floor_number) + pad2(apartment_number)`, `UNIQUE(building_id, floor_number, apartment_number)`, diện tích `DECIMAL(10,2)`, trạng thái `EMPTY`/`OCCUPIED`/`MAINTENANCE`).
10. `residents`: Hồ sơ cá nhân cư dân (`id_card_number` nullable `UNIQUE`, liên kết tùy chọn `user_id` — được tạo tự động khi người dùng tự đăng ký tài khoản cư dân hoặc Ban quản lý tiếp nhận trực tiếp).
11. `apartment_owners` *(bảng bổ sung)*: Quản lý quan hệ **sở hữu** độc lập với cư trú (`ownership_type`: `SOLE`/`CO_OWNER`, `ownership_percentage` `DECIMAL(5,2)` tổng active `<= 100%`, `ownership_certificate_no`, `start_date`, `end_date`, `verification_status`, `active`, `approved_by`, `approved_at`).
12. `apartment_residents`: Lịch sử **cư trú** (`relationship_type`: `OWNER`, `MEMBER`, `TENANT`; `status`: `ACTIVE`/`EXPIRED`/`ENDED`; `start_date`, `end_date`, `landlord_name`, `landlord_phone`, `active`, `is_primary`). Không ghi đè mất lịch sử khi hết hạn thuê hoặc chuyển căn hộ.
13. `residency_requests` *(bảng bổ sung)*: Hồ sơ yêu cầu xác minh (`request_type`: `OWNERSHIP`/`TENANCY`/`FAMILY_MEMBER`, `status`: `PENDING`/`NEED_MORE_INFO`/`APPROVED`/`REJECTED`/`CANCELLED`, `channel`: `ONLINE`/`OFFLINE`, `created_by`, `ownership_percentage`, `sponsor_name`, `also_residing`, `active_dedupe_key` unique chống gửi trùng `PENDING`/`NEED_MORE_INFO`).
14. `residency_documents` *(bảng bổ sung)*: Tài liệu xác minh (`PURCHASE_CONTRACT`, `RENTAL_CONTRACT`, `OWNERSHIP_CERTIFICATE`, `HANDOVER_DOCUMENT`, `FAMILY_CONFIRMATION`, `OTHER`) lưu đường dẫn nội bộ được bảo vệ (`stored_path`), không public qua `/uploads/**`.
15. `resident_invitations` *(bảng bổ sung)*: Lời mời thành viên gia đình từ chủ hộ / Manager (`PENDING`/`ACCEPTED`/`EXPIRED`/`CANCELLED`), khi xác nhận sẽ tạo `residency_requests` chờ Manager phê duyệt cuối cùng.
16. `residency_relationship_logs` *(bảng bổ sung)*: Nhật ký bất biến theo dõi toàn bộ thay đổi (`from_status`, `to_status`, `reason`, `details`, `actor_user_id`).
17. `vehicles`: Phương tiện (`MOTORBIKE`, `CAR`, `OTHER`), kiểm soát trùng biển số đang hoạt động (`ACTIVE`) tại tầng Service và index `idx_vehicles_license_plate`.

### Nhóm 3: Phản ánh & Xử lý sự cố
12. `complaint_categories`: 6 danh mục mặc định (`TECHNICAL`, `CLEANING`, `SECURITY`, `ENVIRONMENT`, `UTILITIES`, `OTHER`).
13. `complaints`: Phản ánh của cư dân (`UNIQUE(code)`), trạng thái theo workflow chặt chẽ, kèm 4 cột nullable hỗ trợ HomeHub AI (`ai_summary`, `ai_suggested_priority`, `ai_suggested_category_code`, `client_request_id`) và ràng buộc chống gửi trùng `(resident_id, client_request_id)`.
14. `complaint_attachments`: Đường dẫn tệp/ảnh theo giai đoạn (`REPORT`, `BEFORE_FIX`, `AFTER_FIX`, `COMMENT`). Không lưu binary ảnh trong DB.
15. `complaint_assignments`: Lịch sử phân công kỹ thuật viên (`is_current`, `accepted_at`, `due_date`, `status`).
16. `complaint_comments`: Bình luận bổ sung giữa cư dân, ban quản lý và kỹ thuật viên.
17. `complaint_status_history`: Nhật ký chuyển trạng thái bất biến (chỉ thêm mới, không sửa/xóa).
18. `complaint_ratings`: Đánh giá chất lượng xử lý (1-5 sao) sau khi phản ánh đạt `RESOLVED` hoặc `CLOSED` (`UNIQUE(complaint_id)`).

### Nhóm 4: Tài chính (Phí, Hóa đơn & Thanh toán)
19. `fee_types`: Danh mục phí (`FIXED`, `PER_SQM`, `PER_VEHICLE`, `USAGE`), đơn giá `DECIMAL(15,2)`.
20. `invoices`: Hóa đơn hàng tháng (`UNIQUE(apartment_id, billing_year, billing_month)` chống tạo trùng kỳ).
21. `invoice_items`: Chi tiết dòng phí kèm snapshot `fee_name_snapshot`, `unit_snapshot`, `calculation_method_snapshot`, `unit_price_snapshot`. Thay đổi giá hiện tại không làm sai lệch hóa đơn cũ.
22. `payment_accounts` *(bảng bổ sung)*: Thông tin tài khoản ngân hàng nhận tiền và mẫu QR do quản trị/kế toán cấu hình.
23. `payments`: Giao dịch thanh toán (`BANK_TRANSFER`/`CASH`, trạng thái `PENDING`/`CONFIRMED`/`REJECTED`, `UNIQUE(transaction_reference)` chống xác nhận trùng mã giao dịch).

### Nhóm 5: Thông báo
24. `announcements`: Thông báo phát hành cho toàn cư dân, theo căn hộ hoặc theo vai trò.
25. `notifications`: Thông báo cá nhân hóa đến từng `user_id` kèm trạng thái `is_read`, `read_at`.

## 2. Ràng buộc & Chỉ mục trọng yếu
- Tiền tệ dùng `DECIMAL(15, 2)` để tránh sai số dấu phẩy động.
- Không xóa cứng dữ liệu nghiệp vụ có lịch sử (hóa đơn, thanh toán, phản ánh, cư trú).
- Khóa duy nhất nghiệp vụ:
  - `uk_invoices_apartment_period (apartment_id, billing_year, billing_month)`
  - `uk_payments_tx_ref (transaction_reference)`
  - `uk_c_rating_complaint (complaint_id)`
  - `uk_apartments_code (apartment_code)`
  - `uk_residents_id_card (id_card_number)`
  - `uk_res_req_active_dedupe (active_dedupe_key)` (chống gửi trùng yêu cầu `PENDING` đồng thời)
  - `uk_password_reset_tokens_hash (token_hash)`
  - `uk_res_inv_token (invitation_token_hash)`
  - `uk_complaints_resident_client_req (resident_id, client_request_id)` (chống gửi trùng phản ánh AI khi retry theo `client_request_id`)
