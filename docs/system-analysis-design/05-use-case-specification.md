# 05. ĐẶC TẢ USE CASE CHI TIẾT (USE CASE SPECIFICATION)

Tài liệu đặc tả các Use Case cốt lõi phản ánh **luồng chạy thực tế** trong code hiện tại để làm đầu vào trực tiếp cho biểu đồ Use Case, Activity và Sequence trên StarUML.

---

## Danh mục các Use Case trọng tâm

| Mã UC | Tên Use Case | Actor chính | Liên kết chức năng |
|---|---|---|---|
| `UC-01` | Đăng nhập & Duy trì phiên đa nền tảng | Guest / All Users | `FR-001`, `FR-003` |
| `UC-02` | Tự đăng ký tài khoản Cư dân | Guest | `FR-002` |
| `UC-03` | Gửi & Thẩm định Hồ sơ Xác thực Cư trú (Online/Offline) | Resident, Manager | `FR-017`, `FR-018` |
| `UC-04` | Lập, Xác minh & Gia hạn/Chấm dứt Hợp đồng Căn hộ | Manager, Resident | `FR-020` |
| `UC-05` | Quét AI OCR & Chốt Chỉ số Điện/Nước theo Kỳ | Technician, Accountant, Manager | `FR-029`, `FR-030` |
| `UC-06` | Phát hành Hóa đơn Hàng loạt & Xuất PDF/PNG | Accountant | `FR-031` |
| `UC-07` | Gửi Chứng từ Chuyển khoản & Duyệt Thanh toán | Resident, Accountant | `FR-032` |
| `UC-08` | Tạo Phản ánh qua Trợ lý AI & Luồng Xử lý Khép kín | Resident, Manager, Technician | `FR-042`–`FR-045` |
| `UC-09` | Bảo trì Phòng ngừa Thiết bị Tòa nhà | Manager, Technician | `FR-046` |
| `UC-10` | Chat Thời gian thực (REST + STOMP WebSocket) | All Authenticated Users | `FR-057` |
| `UC-11` | Hỏi đáp Trợ lý AI HomeHub theo Quyền dữ liệu | All Authenticated Users | `FR-047` |
| `UC-12` | Đồng bộ Google Sheets Hai chiều & Giải quyết Xung đột | Admin, Manager, Accountant, Technician | `FR-058` |

---

## `UC-01`: Đăng nhập & Duy trì phiên đa nền tảng

- **Actor:** Tất cả người dùng (`ADMIN`, `MANAGER`, `ACCOUNTANT`, `TECHNICIAN`, `RESIDENT`).
- **Preconditions:** Có tài khoản `User` ở trạng thái `ACTIVE` trong bảng `users`.
- **Main Flow (Web & Android):**
  1. Người dùng mở `/login`, nhập `username` và `password` (được validate qua `loginSchema`).
  2. Frontend (`api.js` / `AuthContext`) gửi `POST /api/auth/login` kèm header `X-Client-Platform: web | android`.
  3. `AuthController` → `AuthService.login()` đối chiếu BCrypt password và trạng thái tài khoản.
  4. `JwtService` phát hành Access Token (JWT) và Refresh Token; `AuthService` lưu `RefreshToken` xuống DB.
  5. Nếu là **Web**: server gắn `HttpOnly` cookie `bc_refresh_token`; Frontend ghi cờ `localStorage["bc_has_session"] = "1"` và giữ `accessToken` trong RAM (`api.js`). Nếu là **Android**: Backend trả `refreshToken` trong body JSON; Frontend lưu vào `SecureStorage` (Keystore) và xóa mọi dấu vết token ở `localStorage`.
  6. `AuthContext` cập nhật `user` và điều hướng về Dashboard tương ứng (`getHomePathForUser`).
- **Alternative Flow:**
  - *A1 (Khởi động lại App/F5):* `AuthContext` gọi `POST /api/auth/refresh` một lần (`refreshBootstrapOnce()`), cấp lại Access Token và xoay vòng Refresh Token.
  - *A2 (Access Token hết hạn khi gọi API):* Interceptor Axios `401` xếp hàng request vào `failedQueue`, gọi `refreshAuthSession()` 1 lần duy nhất rồi retry các request đang đợi.
- **Exception Flow:**
  - *E1:* Sai mật khẩu hoặc tài khoản không tồn tại → `401 Unauthorized`, hiển thị thông báo tiếng Việt.
  - *E2:* Tài khoản `LOCKED` → từ chối đăng nhập, không cấp token.
  - *E3:* Refresh thất bại (`401`) → xóa phiên cục bộ, xóa `sessionStorage` chat/AI, chuyển về `/login`.
- **Postconditions:** Phiên đăng nhập hợp lệ được thiết lập; thông báo Local/Push được khởi tạo.

---

## `UC-03`: Gửi & Thẩm định Hồ sơ Xác thực Cư trú

- **Actor:** `RESIDENT` (nộp online), `MANAGER` / `ADMIN` (thẩm định hoặc nhập quầy offline).
- **Preconditions:** Cư dân đã đăng nhập và chọn được căn hộ hợp lệ qua `/api/apartments/lookup`.
- **Main Flow:**
  1. Cư dân điền thông tin cư trú (`requestType`: `OWNER_CLAIM`, `CO_OWNER_CLAIM`, `TENANT_REGISTRATION`, `FAMILY_MEMBER_CLAIM`), ngày bắt đầu, tỷ lệ sở hữu (nếu là chủ/đồng sở hữu) và gửi `POST /api/residency-requests`.
  2. Hệ thống tạo `ResidencyRequest` ở trạng thái `PENDING`, `channel = ONLINE`.
  3. Cư dân upload 1 hoặc nhiều tài liệu minh chứng (`CCCD`, `OWNERSHIP_CERTIFICATE`, `RENTAL_CONTRACT`...) qua `POST /api/residency-requests/{id}/documents` → lưu trong `private-uploads/residency`.
  4. BQL mở trang `/admin/residency-requests`, tải xem tài liệu qua `GET /api/residency-documents/{docId}/download`.
  5. BQL bấm Phê duyệt (`POST /api/manager/residency-requests/{id}/approve`).
  6. `ResidencyVerificationService` kiểm tra tổng phần trăm sở hữu `<= 100%`, tạo bản ghi `ApartmentOwner` / `ApartmentResident` (`ACTIVE`), cập nhật `Apartment.status = OCCUPIED`, đồng bộ phòng chat căn hộ/tầng và gửi thông báo cho cư dân.
- **Alternative Flow:**
  - *A1 (Thiếu giấy tờ):* BQL bấm Yêu cầu bổ sung (`request-more-info`) → trạng thái `NEED_MORE_INFO` → cư dân bổ sung tài liệu & gọi `PUT /api/residency-requests/{id}/resubmit` → quay về `PENDING`.
  - *A2 (Hồ sơ tại quầy):* BQL gọi `POST /api/manager/residency-requests/offline` → tạo `Resident` (nếu chưa có), tự động duyệt luôn và có thể gửi link kích hoạt tài khoản (`/residents/{id}/send-activation`).
  - *A3 (Cư dân tự hủy):* Khi đang `PENDING` hoặc `NEED_MORE_INFO`, cư dân gọi `cancel` → `CANCELLED`.
- **Exception Flow:**
  - *E1:* Tổng `ownershipPercentage > 100%` → `400 Bad Request`.
  - *E2:* BQL Từ chối → trạng thái `REJECTED` kèm `rejectionReason`, thông báo cho cư dân.
- **Postconditions:** Trạng thái cư trú/sở hữu căn hộ và thành viên phòng chat được cập nhật đồng bộ.

---

## `UC-05`: Quét AI OCR & Chốt Chỉ số Điện/Nước theo Kỳ

- **Actor:** `TECHNICIAN` (ghi chỉ số thực tế), `ACCOUNTANT` / `MANAGER` / `ADMIN` (lập kỳ, kiểm tra, xác nhận), `Google Gemini Vision API`.
- **Preconditions:** Đã có danh sách căn hộ `OCCUPIED` và (nếu dùng kỳ quản lý) `UtilityBillingPeriod` đang `OPEN`.
- **Main Flow:**
  1. `MANAGER`/`ADMIN` mở `/admin/utility-readings` tạo kỳ ghi (`POST /api/utility-readings/periods`) và phân công `TECHNICIAN`. Hệ thống sinh hàng chờ `UtilityMeterReading` trạng thái `NOT_RECORDED` kèm `previousIndex` của kỳ trước.
  2. `TECHNICIAN` mở `/technician/utility-readings` (`GET /api/utility-readings/my-tasks`), chọn căn hộ cần ghi, chụp ảnh đồng hồ và gọi `POST /api/utility-readings/ai-scan`.
  3. `UtilityMeterAiService` gửi ảnh tới Gemini Vision, trích xuất `aiDetectedIndex`, `aiConfidence`, `aiImageQuality` và phát hiện nghi vấn nếu chỉ số mới < chỉ số cũ.
  4. `TECHNICIAN` kiểm tra/hiệu chỉnh số đọc được và bấm Nộp (`POST /api/utility-readings/technician-submit`) → lưu bản ghi ở `AI_SCANNED` (hoặc `MANUAL_SUBMITTED` nếu nhập tay, `ANOMALY` nếu giảm bất thường).
  5. `ACCOUNTANT`/`ADMIN`/`MANAGER` xem lại số liệu, ảnh đồng hồ và gọi `POST /api/utility-readings/{id}/confirm`.
  6. `UtilityMeterService` giải quyết `UtilityTariff` đang hiệu lực, tính `consumption` và bóc tách từng bậc thang (`tariffBreakdownJson`, VAT, phụ thu) → lưu `CONFIRMED` + phát `SyncChangeEvent("UTILITY_METER_READINGS")`.
- **Alternative Flow:**
  - *A1 (AI không khả dụng):* `ai-scan` trả trạng thái fallback; Kỹ thuật viên nhập số thủ công và nộp `MANUAL_SUBMITTED`.
  - *A2 (Nhập hàng loạt):* `ACCOUNTANT`/`ADMIN`/`MANAGER` nhập thẳng nhiều dòng qua `POST /api/utility-readings/batch`.
- **Exception Flow:**
  - *E1:* Chỉ số mới < chỉ số cũ → bị chặn khi confirm trừ khi bật `resolveDecreaseAnomaly = true` và nhập `anomalyResolutionNote`.
  - *E2:* Kỳ đã `LOCKED` hoặc chỉ số đã `BILLED` → ném `BusinessException` (`400`).
- **Postconditions:** Chỉ số `CONFIRMED` sẵn sàng cho `UC-06` lập hóa đơn.

---

## `UC-06`: Phát hành Hóa đơn Hàng loạt & Xuất PDF/PNG

- **Actor:** `ACCOUNTANT`, `ADMIN`.
- **Preconditions:** Có ít nhất 1 `FeeType` hoạt động và các căn hộ `OCCUPIED`; với phí `USAGE`, chỉ số điện/nước kỳ đó đã ở trạng thái `CONFIRMED`.
- **Main Flow:**
  1. Kế toán chọn tháng/năm và nhóm loại phí, gửi `POST /api/invoices/generate-batch` (hoặc `POST /api/utility-readings/generate-invoices` riêng cho điện nước).
  2. `FinanceService` lặp qua từng căn hộ `OCCUPIED` chưa có hóa đơn kỳ đó:
     - `PER_SQM`: tính `defaultUnitPrice * apartment.area`.
     - `PER_VEHICLE`: đếm xe `ACTIVE` đúng loại của căn hộ.
     - `FIXED`: số lượng `1`.
     - `USAGE`: lấy `UtilityMeterReading` đang `CONFIRMED`, chép thành tiền & `calculationDetailJson`, chuyển trạng thái chỉ số thành `BILLED`.
  3. Tính tổng `totalAmount`, đặt `paidAmount = 0`, `remainingAmount = totalAmount`, `status = UNPAID`, `dueDate` theo `INVOICE_DUE_DAYS`.
  4. Lưu `Invoice` + `InvoiceItem`, gửi thông báo đến cư dân của căn hộ, ghi `ActivityLog`, phát sự kiện đồng bộ Google Sheets (`INVOICES`).
  5. Kế toán hoặc Cư dân có thể xem bản in A4 hoặc tải PDF (`GET /api/invoices/{id}/pdf`) / PNG (`GET /api/invoices/{id}/png`) có gắn QR chuyển khoản.
- **Alternative Flow:** Tạo hóa đơn lẻ thủ công (`POST /api/invoices`); sửa hóa đơn chưa thu tiền (`PUT /api/invoices/{id}`); hủy hóa đơn (`POST /api/invoices/{id}/cancel`).
- **Exception Flow:** Không có loại phí tự động được chọn (`400`); căn hộ đã có hóa đơn kỳ đó được đưa vào danh sách `skippedApartments`.
- **Postconditions:** Hóa đơn chính thức có hiệu lực và chờ thanh toán.

---

## `UC-07`: Gửi Chứng từ Chuyển khoản & Duyệt Thanh toán

- **Actor:** `RESIDENT`, `ACCOUNTANT`, `ADMIN`.
- **Preconditions:** Có hóa đơn ở trạng thái `UNPAID`, `PARTIALLY_PAID` hoặc `OVERDUE` (`remainingAmount > 0`).
- **Main Flow:**
  1. Cư dân mở `/resident/invoices`, xem hóa đơn và mã QR VietQR (lấy từ `PaymentAccount` đang active).
  2. Cư dân chuyển khoản ngoài ngân hàng, chụp ảnh biên lai và gửi lên qua `POST /api/files/upload` rồi gọi `POST /api/payments` (`paymentMethod = BANK_TRANSFER`, `amount`, `transactionReference`, `proofImageUrl`).
  3. `FinanceService.createPayment` khóa bi quan hóa đơn (`findByIdForUpdate`), kiểm tra quy tắc trả một phần (`ALLOW_PARTIAL_PAYMENT`, tối thiểu 1.000đ), kiểm tra tổng các khoản `PENDING + amount <= remainingAmount` và tính duy nhất của `transactionReference`, tạo `Payment` (`PENDING`) và thông báo tất cả `ACCOUNTANT`.
  4. Kế toán mở `/admin/payments` hoặc `/accountant/payments`, đối chiếu ảnh chứng từ và bấm Xác nhận (`POST /api/payments/{id}/confirm`).
  5. Hệ thống chuyển payment sang `CONFIRMED`, cộng `paidAmount`, trừ `remainingAmount`, chuyển hóa đơn sang `PAID` (hoặc `PARTIALLY_PAID` / giữ `OVERDUE`), thông báo cư dân, phát sync Google Sheets và cho phép tải biên lai PDF (`/api/payments/{id}/receipt/pdf`).
- **Alternative Flow:**
  - *A1 (Thu tiền mặt tại quầy):* `ACCOUNTANT`/`ADMIN` tạo thanh toán `CASH` với `autoConfirm = true` → tự động chạy thẳng bước xác nhận.
  - *A2 (Sai số tiền/chứng từ giả):* Kế toán bấm Từ chối (`POST /api/payments/{id}/reject`) kèm lý do → `REJECTED`, không trừ nợ hóa đơn.
- **Exception Flow:** Cư dân gửi `CASH` hoặc trả vượt công nợ còn lại hoặc trùng `transactionReference` → bị từ chối (`403` / `400` / `409`).
- **Postconditions:** Công nợ hóa đơn chính xác tuyệt đối, đảm bảo đồng thời nhờ Pessimistic Lock.

---

## `UC-08`: Tạo Phản ánh qua Trợ lý AI & Luồng Xử lý Khép kín

- **Actor:** `RESIDENT`, `MANAGER`, `TECHNICIAN`, `Google Gemini API`.
- **Preconditions:** Cư dân có căn hộ active; có ít nhất 1 `ComplaintCategory` active và `TECHNICIAN` active.
- **Main Flow:**
  1. Cư dân mở `/resident/complaints/ai-assistant`, mô tả sự cố tự nhiên (`POST /api/ai/complaints/chat`), upload ảnh hiện trường (`AttachmentStage.BEFORE`).
  2. `AiComplaintAssistantService` duy trì nháp phản ánh (`title`, `categoryId`, `priority`, `locationDetail`, `description`) qua `mergeAiDraftResponse` (bảo toàn trường cư dân tự sửa).
  3. Cư dân bấm xác nhận gửi (`POST /api/ai/complaints/confirm` với `clientRequestId`) → tạo `Complaint` (`PENDING`), thông báo `MANAGER`.
  4. `MANAGER` xác nhận (`confirm` → `CONFIRMED`) rồi phân công KTV (`assignTechnician` → `ASSIGNED`, `AssignmentStatus.ASSIGNED`).
  5. `TECHNICIAN` nhận việc (`accept` → `ACCEPTED`), chuyển trạng thái `IN_PROGRESS`, xử lý sự cố và báo `RESOLVED` kèm ảnh `AFTER_FIX` (`AssignmentStatus.COMPLETED`).
  6. `MANAGER` kiểm tra, bấm Đóng phản ánh (`close` → `CLOSED`).
  7. `RESIDENT` gửi đánh giá 1–5 sao (`POST /api/complaint-ratings`).
- **Alternative Flow:**
  - *A1:* Tạo phản ánh trực tiếp không qua AI tại `/resident/complaints/create`.
  - *A2:* KTV cần cư dân phối hợp (`WAITING_RESIDENT`) hoặc bận/sai chuyên môn (`return` → quay lại `CONFIRMED`).
  - *A3:* BQL không hài lòng khi kiểm tra `RESOLVED` → gọi `reopen` đưa về `IN_PROGRESS`.
  - *A4:* BQL từ chối phản ánh không hợp lệ khi `PENDING`/`CONFIRMED` → `REJECTED`.
- **Exception Flow:** Quá hạn SLA (4h/24h/48h/72h) → Cron cảnh báo `MANAGER` & `TECHNICIAN`.
- **Postconditions:** Lịch sử chuyển trạng thái (`ComplaintStatusHistory`) và đánh giá được lưu vết đầy đủ.

---

## `UC-10`: Chat Thời gian thực (REST + STOMP WebSocket)

- **Actor:** Mọi tài khoản đã đăng nhập (`AUTH`).
- **Preconditions:** Tài khoản `ACTIVE`; khi gia nhập hệ thống, `ChatMembershipSyncService` đã đồng bộ các phòng mặc định (`SYSTEM_ALL`, `BUILDING`, `FLOOR`, `APARTMENT`, `RESIDENTS_SUPPORT`, `STAFF_INTERNAL`).
- **Main Flow:**
  1. Người dùng mở Widget Chat nổi ở góc dưới màn hình (`FloatingChatWidget`), tải danh sách phòng `GET /api/chat/rooms`.
  2. `ChatSocketManager` mở kết nối WebSocket tới `/ws-chat` với `Authorization: Bearer <accessToken>` tại STOMP `CONNECT` (`WebSocketAuthChannelInterceptor` xác thực).
  3. Client subscribe `/user/queue/chat`, `/user/queue/chat.errors`, `/topic/chat.presence` và `/topic/chat.room.{roomId}`.
  4. Người dùng chọn phòng, đọc lịch sử `GET /api/chat/rooms/{id}/messages`, nhập tin nhắn và gửi qua `/app/chat/rooms/{id}/send` kèm `clientMessageId`.
  5. `ChatMessageService` kiểm tra thành viên active, `!isBanned`, `!isRestricted`, `ChatUserBlock`, `ChatRateLimiter` (20 tin/15s, chống spam lặp 3 tin/12s), lưu DB và phát broadcast tới `/topic/chat.room.{roomId}`.
  6. Người nhận cập nhật UI tức thời và gửi sự kiện `/app/chat/rooms/{id}/read` cập nhật `lastReadMessageId`.
- **Alternative Flow:**
  - *A1 (Gửi ảnh/PDF):* Gọi REST `POST /api/chat/rooms/{roomId}/messages/multipart` (tối đa 5 file × 5MB).
  - *A2 (Mất WebSocket):* Tự động fallback sang REST `POST /api/chat/rooms/{roomId}/messages` và retry reconnect mỗi 3s.
  - *A3 (Quản trị nhóm/Chặn):* Chủ nhóm/Admin đổi tên, avatar, thêm/xóa/cấm/hạn chế thành viên, ghim tin nhắn; bất kỳ user nào có thể chặn 1-1 (`POST /api/chat/users/{id}/block`).
- **Exception Flow:** Bị cấm hoặc không thuộc phòng → `403` và bị từ chối STOMP `SUBSCRIBE`.
- **Postconditions:** Tin nhắn, trạng thái đọc và đếm chưa đọc (`unreadCount`) đồng nhất giữa DB và các client đang mở.

---

## `UC-12`: Đồng bộ Google Sheets Hai chiều & Giải quyết Xung đột

- **Actor:** `ADMIN` (cấu hình & toàn quyền), `MANAGER` (13 module), `ACCOUNTANT` (7 module), `TECHNICIAN` (5 module).
- **Preconditions:** Đã cấu hình Spreadsheet ID và thông tin xác thực Google Service Account; nhân sự không thuộc vai trò `RESIDENT`.
- **Main Flow:**
  1. `ADMIN` cấu hình `spreadsheetId`, `syncMode` (`MANUAL`/`INTERVAL`/`HYBRID`), `syncIntervalSeconds` và kiểm tra kết nối + khởi tạo tab qua `/ensure-tabs`.
  2. Khi nghiệp vụ phát sinh thay đổi (ví dụ tạo hóa đơn, xác nhận thanh toán, cập nhật căn hộ, chỉ số công tơ...), Service phát `SyncChangeEvent` → đẩy vào `google_sheets_sync_queue` (trạng thái `PENDING`).
  3. Worker hoặc bấm Đồng bộ thủ công (`POST /api/integrations/google-sheets/sync`) xuất dữ liệu qua `GoogleSheetsExportService` lên các tab tương ứng (ẩn cột nhạy cảm, ghi `google_sheets_entity_mappings` theo `stableKey`).
  4. Khi có chỉnh sửa trên Sheet, nhân sự bấm Xem trước (`POST .../import/preview`) để đối chiếu diff và phát hiện xung đột (`GoogleSheetsConflict`).
  5. Nếu không có xung đột (hoặc sau khi `ADMIN` chọn `resolve` theo `USE_APP` / `USE_SHEET`), bấm Áp dụng (`POST .../import/apply`).
- **Alternative Flow:** Thao tác queue lỗi được `ADMIN` kích hoạt lại bằng `POST .../retry-failed` hoặc nền tảng tự backoff theo `retryCount`/`nextRetryAt`.
- **Exception Flow:** Sai quyền module theo vai trò (`403`); mất kết nối Google API (`GoogleSheetsSyncLog` ghi `FAILED`).
- **Postconditions:** Dữ liệu DB và Google Sheets nhất quán và có nhật ký `GoogleSheetsSyncLog` đầy đủ.
