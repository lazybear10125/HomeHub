# AI-Powered Finance Notification — HomeHub / BuildingCare

## 1. Tổng quan
Tính năng mở rộng cho phép **Kế toán (`ACCOUNTANT`) / Quản trị (`ADMIN`)** dùng AI (Gemini qua `LlmProviderClient`, có fallback rule-based khi AI lỗi hoặc trả JSON không hợp lệ) phân tích dữ liệu hóa đơn/khoản phí thực tế theo kỳ hoặc căn hộ, tạo nội dung nhận xét & mô tả dễ hiểu, xem trước, lưu nháp (`DRAFT`), duyệt (`REVIEWED`), và xác nhận gửi (`SENT`) thông báo tài chính đến đúng **Cư dân (`RESIDENT`)** của từng căn hộ.

## 2. Database Schema
- **`finance_notifications`** (`FinanceNotification`):
  - `id`, `billing_month`, `billing_year`, `apartment_id`, `invoice_ids_csv`
  - `title`, `summary`, `description`, `payment_reminder`, `suggested_tone`, `recommendation`
  - `ai_generated`, `ai_model`, `status` (`DRAFT`, `REVIEWED`, `SENT`, `FAILED`), `failure_reason`
  - `created_by_user_id`, `reviewed_by_user_id`, `reviewed_at`, `sent_by_user_id`, `sent_at`
  - `total_recipients`, `sent_count`, `failed_count`, `created_at`, `updated_at`
- **`finance_notification_recipients`** (`FinanceNotificationRecipient`):
  - `id`, `finance_notification_id`, `resident_user_id`, `apartment_id`, `notification_id` (liên kết `notifications`), `invoice_ids_csv`, `delivery_status`, `error_message`, `created_at`
  - Unique constraint `uk_fin_notif_recipient_apt` trên `(finance_notification_id, resident_user_id, apartment_id)` để chống gửi trùng.

## 3. REST API
- `POST /api/finance/ai/analyze` (`ADMIN`, `ACCOUNTANT`): Phân tích hóa đơn thực tế và tạo gợi ý JSON có cấu trúc (`title`, `summary`, `description`, `paymentReminder`, `suggestedTone`, `recommendation`).
- `POST /api/finance/notifications/preview` (`ADMIN`, `ACCOUNTANT`): Xem trước nội dung, danh sách hóa đơn và số cư dân dự kiến nhận.
- `POST /api/finance/notifications/draft` (`ADMIN`, `ACCOUNTANT`): Lưu/cập nhật bản nháp `DRAFT` (hoặc `REVIEWED`).
- `POST /api/finance/notifications/{id}/review` (`ADMIN`, `ACCOUNTANT`): Chuyển trạng thái `DRAFT` → `REVIEWED`.
- `POST /api/finance/notifications/send` (`ADMIN`, `ACCOUNTANT`): Yêu cầu `confirmed: true`, gửi thông báo `NotificationType.INVOICE` (`referenceType = "FINANCE_NOTIFICATION"`) tới đúng cư dân/chủ hộ đang hoạt động.
- `GET /api/finance/notifications` (`ADMIN`, `MANAGER`, `ACCOUNTANT`): Danh sách đợt thông báo tài chính.
- `GET /api/finance/notifications/stats` (`ADMIN`, `MANAGER`, `ACCOUNTANT`): Thống kê tổng đợt gửi, số cư dân nhận, số đã đọc / chưa đọc, số lỗi.
- `GET /api/resident/notifications` (`RESIDENT`): Danh sách thông báo tài chính của cư dân đang đăng nhập.
- `GET /api/resident/notifications/{id}` (`RESIDENT`): Chi tiết thông báo kèm trạng thái hóa đơn **mới nhất** từ DB (kiểm tra quyền sở hữu căn hộ).

## 4. UML Diagrams

### Use Case
```mermaid
flowchart LR
  ACC["Accountant / Admin"] --> UC1["Phân tích khoản phí bằng AI"]
  ACC --> UC2["Chỉnh sửa & Xem trước thông báo"]
  ACC --> UC3["Lưu nháp / Duyệt / Xác nhận gửi"]
  ACC --> UC4["Xem thống kê đã đọc / chưa đọc"]
  RES["Resident"] --> UC5["Nhận & Xem chi tiết thông báo tài chính"]
  RES --> UC6["Đánh dấu đã đọc"]
  RES --> UC7["Chuyển đến trang thanh toán hóa đơn"]
```

### Activity Diagram (Quy trình gửi an toàn)
```mermaid
flowchart TD
  A["Chọn kỳ thanh toán / căn hộ"] --> B["Bấm 'AI tạo nhận xét'"]
  B --> C{"AI trả JSON hợp lệ?"}
  C -- "Có" --> D["Điền nội dung AI vào form"]
  C -- "Lỗi / Fallback" --> E["Điền mẫu rule-based + cảnh báo"]
  D --> F["Kế toán kiểm tra & chỉnh sửa"]
  E --> F
  F --> G["Xem trước / Lưu nháp (DRAFT)"]
  G --> H["Xác nhận gửi (confirmed=true)"]
  H --> I["Backend chuyển REVIEWED -> tạo Notification từng căn hộ -> SENT"]
```

### Sequence Diagram
```mermaid
sequenceDiagram
  participant A as Accountant UI
  participant C as FinanceNotificationController
  participant AI as FinanceNotificationAiService
  participant LLM as LlmProviderClient (Gemini)
  participant S as FinanceNotificationService
  participant R as Resident UI

  A->>C: POST /api/finance/ai/analyze
  C->>AI: analyzeInvoices(req)
  AI->>LLM: generateStructuredJson(prompt)
  LLM-->>AI: JSON (or fallback on error)
  AI-->>A: AiFinanceAnalysisResponse
  A->>C: POST /api/finance/notifications/send (confirmed=true)
  C->>S: sendNotification(req)
  S->>S: Resolve active residents & deduplicate
  S-->>A: FinanceNotificationResponse (SENT)
  R->>C: GET /api/resident/notifications/{id}
  C-->>R: Chi tiết thông báo + trạng thái hóa đơn mới nhất
```
