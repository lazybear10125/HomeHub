# AI Inspection & Acceptance Agent — HomeHub / BuildingCare

## 1. Tổng quan
Hệ thống **AI Inspection & Acceptance Agent** hỗ trợ `TECHNICIAN` và `MANAGER`/`ADMIN` kiểm tra, đánh giá và nghiệm thu các công việc bảo trì, sửa chữa và xử lý sự cố tòa nhà:
- **AI đề xuất Checklist** theo loại công việc, thiết bị (`BuildingAsset`), tầng (`Floor`) và lịch sử bảo trì (`MaintenanceLog`).
- **Kỹ thuật viên** thực hiện kiểm tra (`PASS` / `FAIL` / `NOT_APPLICABLE`), nhập ghi chú, đính kèm ảnh minh chứng và lưu tiến độ.
- **AI phân tích kết quả** (Gemini via `LlmProviderClient` + rule-based fallback + backend guardrails) chỉ ra hạng mục chưa đạt, minh chứng còn thiếu, mức độ rủi ro (`LOW` / `MEDIUM` / `HIGH`) và lập **dự thảo biên bản nghiệm thu**.
- **Manager** xem trước/chỉnh sửa biên bản, xuất PDF (`OpenPDF`), và quyết định **Phê duyệt (`APPROVED`)**, **Từ chối (`REJECTED`)**, hoặc **Yêu cầu khắc phục (`NEEDS_REWORK`)** (tăng `reworkRound` và giữ nguyên toàn bộ lịch sử các lần kiểm tra).

## 2. Database Schema
- `inspection_requests`: Yêu cầu nghiệm thu (`request_code`, `work_type`, `asset_id`, `complaint_id`, `maintenance_schedule_id`, `floor_id`, `assigned_technician_id`, `inspector_id`, `status`, `rework_round`, `rework_reason`).
- `inspection_checklist_items`: Danh sách tiêu chí kiểm tra (`item_order`, `criteria_name`, `requirement_description`, `mandatory`, `result`, `note`, `evidence_image_url`, `remediation_suggestion`, `ai_generated`).
- `inspection_ai_analyses`: Kết quả phân tích AI theo từng `round_number` (`overall_assessment`, `completion_percentage`, `passed_items_json`, `failed_items_json`, `missing_evidence_json`, `risk_level`, `issues_json`, `recommendations_json`, `suggested_decision`).
- `acceptance_records`: Biên bản nghiệm thu (`record_code`, `round_number`, `title`, `content`, `decision`, `manager_note`, `prepared_by_user_id`, `approved_by_user_id`, `approved_at`).
- `inspection_histories`: Lịch sử toàn bộ thao tác & chuyển trạng thái qua từng lần kiểm tra.

## 3. REST API (`/api/inspections`)
- `GET /api/inspections`, `GET /api/inspections/statistics`, `GET /api/inspections/{id}`
- `POST /api/inspections`, `PUT /api/inspections/{id}`
- `POST /api/inspections/{id}/checklist`, `PUT /api/inspections/{id}/checklist-results`
- `POST /api/inspections/{id}/ai-analysis`, `GET /api/inspections/{id}/ai-analysis`
- `POST /api/inspections/{id}/submit`
- `GET /api/inspections/{id}/acceptance-records`, `PUT /api/inspections/{id}/acceptance-record`, `GET /api/inspections/{id}/acceptance-record/pdf`
- `POST /api/inspections/{id}/approve`, `POST /api/inspections/{id}/reject`, `POST /api/inspections/{id}/request-rework` (`ADMIN`, `MANAGER` only)
- `GET /api/inspections/{id}/history`

## 4. State Machine & Sequence
```mermaid
flowchart LR
  D["DRAFT"] --> P["INSPECTION_IN_PROGRESS"]
  P --> A["AI_ANALYZING"]
  A --> P
  P --> PA["PENDING_APPROVAL"]
  PA --> AP["APPROVED"]
  PA --> RJ["REJECTED"]
  PA --> RW["NEEDS_REWORK (round+1)"]
  RW --> P
```
