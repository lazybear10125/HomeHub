# UML 02 – SƠ ĐỒ HOẠT ĐỘNG (ACTIVITY DIAGRAMS & HƯỚNG DẪN STARUML)

Tài liệu đặc tả **đầy đủ 13 Activity Diagram** khớp chính xác với luồng điều kiện (`Decision/Merge`), nhánh song song (`Fork/Join` nếu có) và `Swimlane` theo Actor/Hệ thống trong mã nguồn HomeHub.

---

## Danh mục 13 Activity Diagram

1. `AD-01`: Đăng ký tài khoản Cư dân
2. `AD-02`: Đăng nhập & Duy trì phiên đa nền tảng
3. `AD-03`: Quản lý Căn hộ (Tạo / Sửa / Xóa mềm)
4. `AD-04`: Quản lý Cư dân & Gán / Chuyển / Kết thúc cư trú
5. `AD-05`: Tạo & Phát hành Hóa đơn (Đơn lẻ / Hàng loạt / Điện nước)
6. `AD-06`: Thanh toán & Xác nhận Thanh toán Hóa đơn
7. `AD-07`: Tiếp nhận & Thẩm định Phản ánh ban đầu
8. `AD-08`: Phân công & Tiếp nhận / Trả lại Nhiệm vụ Kỹ thuật
9. `AD-09`: Xử lý, Nghiệm thu, Đóng & Mở lại Phản ánh
10. `AD-10`: Đăng Bảng tin & Gửi Thông báo Cá nhân
11. `AD-11`: Chat Thời gian thực (STOMP WebSocket + REST Fallback)
12. `AD-12`: Sử dụng Trợ lý AI Chatbot (Soạn phản ánh & Hỏi đáp HomeHub AI)
13. `AD-13`: Đồng bộ Google Sheets Hai chiều & Xử lý Xung đột

---

## `AD-01`: Đăng ký tài khoản Cư dân

- **Swimlanes:** `Khách (Guest)` | `Frontend (RegisterPage)` | `Backend (AuthController / AuthService)` | `Database`
- **Luồng chi tiết:**
  - `(Initial)` → `[Khách]` Nhập họ tên, email, SĐT, mật khẩu, xác nhận MK, tick điều khoản → `[Frontend]` Validate qua `registerSchema` (Zod).
  - `<Decision: Hợp lệ FE?>`: **No** → Hiện lỗi trường trên form → *(Merge quay lại bước nhập)*; **Yes** → Gọi `POST /api/auth/register`.
  - `[Backend]` Kiểm tra `password == confirmPassword` & trùng `username`/`email`.
  - `<Decision: Trùng tài khoản?>`: **Yes** → Trả HTTP `409 Conflict` → `[Frontend]` Báo lỗi `Swal` → `(Final)`; **No** → Mã hóa mật khẩu `BCrypt`, tạo bản ghi `User` (`ACTIVE`), gán `Role RESIDENT`.
  - `[Backend]` Tìm `Resident` theo SĐT/email chưa gắn `user_id` `<Decision: Đã có Resident?>`: **Yes** → Gắn `user_id` vào hồ sơ cũ; **No** → Tạo `Resident` mới (`ACTIVE`).
  - `[Backend]` Sinh Access JWT + Refresh Token → `<Fork>` nhánh Web: gắn cookie `bc_refresh_token` | nhánh Android: trả `refreshToken` trong body `<Join>` → `[Frontend]` Lưu phiên & chuyển tới `/resident/dashboard` → `(Final)`.

---

## `AD-02`: Đăng nhập & Làm mới Phiên Đa nền tảng

- **Swimlanes:** `Người dùng` | `Frontend (api.js / secureAuthStorage)` | `Backend (AuthService)`
- **Luồng chi tiết:**
  - `(Initial)` → Nhập `username`, `password` → Validate `loginSchema` → Gửi `POST /api/auth/login` kèm `X-Client-Platform`.
  - `[Backend]` Đối chiếu `BCrypt` & kiểm tra `UserStatus`.
  - `<Decision: Đúng thông tin & ACTIVE?>`: **No** → Trả `401 Unauthorized` → Hiển thị thông báo lỗi → `(Final)`; **Yes** → Tạo `RefreshToken` trong DB + Access JWT.
  - `<Decision: Platform == Native Android?>`:
    - **Yes**: Trả `refreshToken` trong JSON → Lưu vào Android Keystore (`SecureStorage`), scrub `localStorage`.
    - **No (Web)**: Gắn `HttpOnly` cookie `bc_refresh_token` → Lưu cờ `bc_has_session = "1"`.
  - `(Merge)` → Nạp `accessToken` vào RAM, gọi `getHomePathForUser(user)` điều hướng Dashboard theo vai trò ưu tiên → Khởi tạo Notification & STOMP Chat → `(Final)`.

---

## `AD-03`: Quản lý Căn hộ

- **Swimlanes:** `Manager / Admin` | `BuildingService` | `Database & SyncQueue`
- **Luồng chi tiết:**
  - `(Initial)` → Chọn hành động (`Tạo mới` | `Cập nhật` | `Xóa mềm`).
  - `<Decision: Loại thao tác>`:
    - **Tạo mới**: Validate `apartmentSchema` → Nếu trống `apartmentCode` thì tự sinh `<BuildingCode><2 chữ số tầng><2 chữ số căn>` → Check trùng `apartmentCode` & `(buildingId, floorNumber, apartmentNumber)` với `deletedAt IS NULL`. `<Decision: Trùng?>` Yes → `409` → `(Final)`; No → Lưu `Apartment` (`EMPTY`).
    - **Cập nhật**: Kiểm tra `Apartment` tồn tại (`deletedAt IS NULL`) → Check trùng vị trí/mã nếu đổi → Lưu cập nhật.
    - **Xóa mềm**: Kiểm tra `ApartmentResident` / `ApartmentOwner` có bản ghi `ACTIVE` không? `<Decision: Còn người ở/sở hữu?>` Yes → Chặn (`400`) → `(Final)`; No → Đặt `deletedAt = now`.
  - `(Merge)` → Ghi `ActivityLog` & phát `SyncChangeEvent("APARTMENTS")` → `(Final)`.

---

## `AD-04`: Quản lý Cư dân & Vòng đời Cư trú

- **Swimlanes:** `Manager / Admin` | `BuildingService / ResidencyService` | `ChatMembershipSyncService`
- **Luồng chi tiết:**
  - `(Initial)` → Chọn nghiệp vụ (`Gán cư dân vào căn hộ` | `Chuyển căn hộ` | `Kết thúc cư trú`).
  - `<Decision: Nghiệp vụ>`:
    - **Gán cư trú (`assign`)**: Check `Apartment` tồn tại & chưa có cư trú `ACTIVE` trùng → Tạo `ApartmentResident` (`ACTIVE`) → Nếu `Apartment.status == EMPTY` thì đổi sang `OCCUPIED`.
    - **Chuyển căn (`move`)**: Kết thúc bản ghi cư trú cũ (`ENDED`) → Tạo bản ghi mới sang `newApartmentId` (`ACTIVE`) → Cập nhật trạng thái cả 2 căn hộ.
    - **Kết thúc (`end`)**: Đặt `status = ENDED, active = false` → Kiểm tra nếu hết cư trú active tại căn hộ → Chuyển xe gắn cư dân sang `INACTIVE` & chuyển căn hộ về `EMPTY` nếu không còn ai.
  - `(Merge)` → `[ChatMembershipSyncService]` Đồng bộ lại thành viên phòng Chat Tòa/Tầng/Căn hộ → Ghi `ResidencyRelationshipLog` & `ActivityLog` → `(Final)`.

---

## `AD-05`: Tạo & Phát hành Hóa đơn

```mermaid
flowchart TD
    Start((Initial)) --> Mode{"Hình thức tạo?"}
    Mode -- "Lẻ thủ công" --> ManualInput["Chọn căn hộ, kỳ & các dòng phí"]
    Mode -- "Hàng loạt (Batch)" --> LoadOccupied["Lấy danh sách Căn hộ OCCUPIED"]
    Mode -- "Từ chỉ số Điện/Nước" --> LoadConfirmed["Lấy UtilityMeterReading = CONFIRMED"]

    ManualInput --> CheckDup{"Đã có hóa đơn kỳ này?"}
    LoadOccupied --> LoopApt["Lặp từng căn hộ chưa có hóa đơn"]
    LoadConfirmed --> LoopReading["Gộp reading CONFIRMED theo căn hộ"]

    LoopApt --> CalcFee["Tính PER_SQM / PER_VEHICLE / FIXED / USAGE"]
    CalcFee --> HasItems{"Có ít nhất 1 khoản phí?"}
    HasItems -- "No" --> SkipApt["Thêm vào skippedApartments"]
    HasItems -- "Yes" --> SaveInv["Lưu Invoice (UNPAID) + InvoiceItems"]

    CheckDup -- "Yes" --> Err409["Trả lỗi 409 Conflict"] --> EndNode((Final))
    CheckDup -- "No" --> SaveInv
    LoopReading --> SaveInv

    SaveInv --> UpdateReadings["Chuyển UtilityMeterReading -> BILLED"]
    UpdateReadings --> ForkNode["Fork: Thông báo & Log"]
    ForkNode --> Notify["Gửi Notification tới Cư dân căn hộ"]
    ForkNode --> SyncGS["Phát SyncChangeEvent(INVOICES) + ActivityLog"]
    Notify --> JoinNode["Join"]
    SyncGS --> JoinNode
    SkipApt --> JoinNode
    JoinNode --> EndNode
```

---

## `AD-06`: Thanh toán & Xác nhận Thanh toán

- **Swimlanes:** `Cư dân` | `Kế toán / Admin` | `FinanceService (Transactional + Pessimistic Lock)`
- **Luồng chi tiết:**
  - `(Initial)` → `<Decision: Ai khởi tạo?>`:
    - **Cư dân**: Xem VietQR trên hóa đơn → Upload ảnh biên lai → Chọn `BANK_TRANSFER`, nhập `amount`, `transactionReference` → Gửi `POST /api/payments`.
    - **Kế toán/Admin**: Chọn `CASH` hoặc `BANK_TRANSFER`, có thể bật `autoConfirm = true`.
  - `[FinanceService]` Khóa bi quan `Invoice` (`findByIdForUpdate`) → Kiểm tra hóa đơn chưa `CANCELLED` & chưa `PAID`.
  - `<Decision: Pass ALLOW_PARTIAL_PAYMENT, >= 1000đ, pendingSum + amount <= remainingAmount, không trùng transactionReference?>`:
    - **No** → Ném `BusinessException`/`ConflictException` (`400`/`409`) → `(Final)`.
    - **Yes** → Lưu `Payment` (`PENDING`).
  - `<Decision: Staff && autoConfirm == true?>`:
    - **No** → Gửi `Notification` tới tất cả `ACCOUNTANT` → Đợi Kế toán mở màn hình kiểm tra → `<Decision: Kế toán duyệt hay từ chối?>`:
      - **Từ chối (`reject`)**: Đổi `Payment = REJECTED`, ghi `rejectionReason`, thông báo Cư dân → `(Final)`.
      - **Xác nhận (`confirm`)**: *(chuyển tiếp sang nhánh confirm)*.
    - **Yes** → *(đi thẳng vào bước confirm)*.
  - `[Confirm Step]` Khóa `Payment` & `Invoice` → Đặt `Payment = CONFIRMED`, cộng `paidAmount`, trừ `remainingAmount` → `<Decision: remainingAmount == 0?>`: **Yes** → `Invoice = PAID`; **No** → `<Decision: Quá dueDate?>`: **Yes** → giữ `OVERDUE`; **No** → `PARTIALLY_PAID`.
  - Ghi `ActivityLog`, gửi `Notification` cư dân, phát `SyncChangeEvent("INVOICES", "PAYMENTS")` → `(Final)`.

---

## `AD-07`, `AD-08`, `AD-09`: Quy trình Xử lý Phản ánh (Tiếp nhận → Phân công → Xử lý & Đóng)

### `AD-07`: Tiếp nhận Phản ánh
- **Swimlanes:** `Cư dân` | `Ban quản lý (Manager/Admin)` | `ComplaintService`
- `(Initial)` → Cư dân nhập form hoặc dùng AI tạo phản ánh kèm ảnh `BEFORE` → Check quyền cư dân trên căn hộ → Tạo `Complaint` (`PENDING`), lưu `ComplaintStatusHistory`, thông báo `MANAGER` → BQL xem xét `<Decision: Phản ánh hợp lệ?>`:
  - **Không**: BQL nhập lý do & `reject` → `REJECTED` → Thông báo Cư dân → `(Final)`.
  - **Có**: BQL chỉnh `priority` (nếu cần) & `confirm` → `CONFIRMED` → Thông báo Cư dân → `(Final)` *(chuyển sang `AD-08`)*.

### `AD-08`: Phân công Kỹ thuật
- **Swimlanes:** `Ban quản lý` | `Kỹ thuật viên` | `ComplaintService`
- `(Initial)` → BQL chọn `Complaint` (`CONFIRMED`/`ASSIGNED`) và `Technician` (`ACTIVE`) → Đóng assignment cũ (`isCurrent=false, REASSIGNED`), tạo assignment mới (`ASSIGNED`), đặt `Complaint = ASSIGNED` → Thông báo KTV & Cư dân.
- KTV mở `/technician/tasks` `<Decision: Tiếp nhận hay Trả lại?>`:
  - **Trả lại (`returnTask`)**: Chỉ hợp lệ khi `ASSIGNED`/`IN_PROGRESS` → Đặt `Assignment = RETURNED, isCurrent=false`, đưa `Complaint` quay lại `CONFIRMED` → Thông báo BQL phân công lại *(vòng về bước chọn KTV)*.
  - **Tiếp nhận (`acceptTask`)**: Đặt `Assignment = ACCEPTED, acceptedAt = now` → `(Final)` *(sang `AD-09`)*.

### `AD-09`: Xử lý, Nghiệm thu & Đóng Phản ánh
- **Swimlanes:** `Kỹ thuật viên` | `Ban quản lý` | `Cư dân` | `ComplaintService`
- `(Initial)` → KTV chuyển trạng thái `ASSIGNED → IN_PROGRESS` → Thực hiện sửa chữa `<Decision: Cần cư dân hỗ trợ/vào nhà?>`:
  - **Yes**: Chuyển `WAITING_RESIDENT` → Trao đổi bình luận với cư dân → Quay lại `IN_PROGRESS`.
  - **No**: Tiếp tục xử lý.
- KTV upload ảnh `AFTER_FIX`, nhập `resolutionSummary` và chuyển `RESOLVED` (`Assignment = COMPLETED`) → Thông báo BQL & Cư dân.
- BQL kiểm tra kết quả `<Decision: Đạt yêu cầu nghiệm thu?>`:
  - **Chưa đạt**: BQL bấm `Reopen` kèm lý do → `Complaint` quay lại `IN_PROGRESS` (xóa `resolvedAt`, mở lại `Assignment = ACCEPTED`), thông báo KTV → *(quay về bước sửa chữa)*.
  - **Đạt**: BQL bấm `Close` → `Complaint = CLOSED`, ghi `closedAt` → Cư dân có thể gửi Đánh giá 1–5 sao (`ComplaintRating`) → `(Final)`.

---

## `AD-10`: Đăng Bảng tin & Gửi Thông báo Cá nhân

- **Swimlanes:** `Manager / Admin` | `NotificationService` | `Người nhận (Web/Android)`
- `(Initial)` → BQL tạo bản tin (`title`, `content`, `announcementType`, `targetType`) → `<Decision: targetType?>`:
  - `ALL_RESIDENTS`: Tìm toàn bộ user có vai trò `RESIDENT` (`ACTIVE`).
  - `ROLE`: Tìm toàn bộ user thuộc `targetRole`.
  - `APARTMENT`: Tìm cư dân `ACTIVE` thuộc `targetApartmentId`.
- `(Merge)` → Lưu `Announcement` → Sinh hàng loạt `Notification` (`isRead = false`) cho danh sách user mục tiêu → Phát `SyncChangeEvent("ANNOUNCEMENTS")`.
- `[Client]` Sau chu kỳ poll 30s hoặc resume App, badge chuông cập nhật → Người dùng mở xem và bấm đánh dấu đã đọc (`PATCH /read` hoặc `/read-all`) → `(Final)`.

---

## `AD-11`: Chat Thời gian thực

- **Swimlanes:** `Người gửi` | `Frontend (FloatingChatWidget + ChatSocketManager)` | `Backend (STOMP / ChatMessageService)` | `Người nhận`
- `(Initial)` → Chọn phòng chat → `<Decision: Tin nhắn có tệp đính kèm?>`:
  - **Yes**: Kiểm tra số file `<= 5`, mỗi file `<= 5MB` → Gửi `POST /api/chat/rooms/{id}/messages/multipart`.
  - **No**: `<Decision: STOMP đang connected?>`: **Yes** → Publish `/app/chat/rooms/{id}/send` (kèm `clientMessageId`); **No** → Fallback REST `POST /api/chat/rooms/{id}/messages`.
- `[Backend]` Kiểm tra membership (`!isBanned`), `!isRestricted`, `ChatUserBlock` (nếu 1-1), `ChatRateLimiter` (20 tin/15s, chống spam lặp 3 lần/12s).
- `<Decision: Hợp lệ?>`: **No** → Đẩy lỗi về `/user/queue/chat.errors` (hoặc `403`/`429`) → Hiện thông báo lỗi → `(Final)`; **Yes** → Lưu `ChatMessage` (+ `ChatMessageAttachment`), cập nhật `ChatRoom.lastMessage*` → `<Fork>` Broadcast `/topic/chat.room.{id}` | Đẩy `/user/queue/chat` `<Join>` → `[Người nhận]` Hiển thị tin nhắn tức thì & gửi `read` receipt → `(Final)`.

---

## `AD-12`: Sử dụng Trợ lý AI Chatbot (2 luồng)

- **Swimlanes:** `Người dùng` | `Frontend` | `Backend (AI Services + AiChatRateLimiter)` | `Google Gemini API`
- `(Initial)` → `<Decision: Dùng AI Soạn phản ánh (Resident) hay Hỏi đáp HomeHub AI (All Roles)?>`:
  - **Nhánh A – AI Complaint Assistant (`RESIDENT`)**: Nhập mô tả + ảnh → Gọi `POST /api/ai/complaints/chat` → Check từ khóa khẩn cấp (`safetyAlert`) → Gọi Gemini bóc tách JSON nháp → Hợp nhất `draft` giữ nguyên trường sửa tay → Cư dân kiểm tra `<Decision: Đủ thông tin & bấm Gửi?>`: No → Nhắn tiếp; Yes → `POST /api/ai/complaints/confirm` (idempotent theo `clientRequestId`) → Tạo `Complaint`.
  - **Nhánh B – HomeHub AI Assistant (`All Roles`)**: Nhập câu hỏi → Gọi `POST /api/ai/assistant/ask` → `AiChatRateLimiter` kiểm tra `< 20 req/60s` → Tổng hợp `knowledgeContext` cô lập đúng theo vai trò → Gọi Gemini trả lời `<Decision: Gemini lỗi/timeout?>`: Yes → Trả fallback an toàn; No → Trả câu trả lời ngữ cảnh DB.
- `(Merge)` → Hiển thị kết quả trên UI & lưu lịch sử phiên vào `sessionStorage` → `(Final)`.

---

## `AD-13`: Đồng bộ Google Sheets Hai chiều

- **Swimlanes:** `Admin / Staff` | `GoogleSheetsSyncService` | `SyncQueue & DB` | `Google Sheets API v4`
- `(Initial)` → `<Decision: Hướng đồng bộ?>`:
  - **Push (App → Sheets)**: Phát sinh từ `SyncChangeEvent` vào `google_sheets_sync_queue` hoặc bấm `POST /sync` → Kiểm tra `GoogleSheetsMappingService` (lọc quyền vai trò trên 20 module) → Đọc dữ liệu + ẩn cột nhạy cảm + mask SĐT → Ghi/Cập nhật dòng qua Google Sheets API theo `stableKey` → Cập nhật `google_sheets_entity_mappings` & `google_sheets_sync_logs`.
  - **Pull (Sheets → App)**: Nhân sự bấm `import/preview` → Đọc dữ liệu tab Sheet, tính hash & so `lastRemoteHash`/`@Version` → `<Decision: Có xung đột hai phía?>`:
    - **Yes**: Ghi vào `google_sheets_conflicts` (`OPEN`) → Chờ `ADMIN` bấm `resolve` (`USE_APP` | `USE_SHEET`) rồi mới áp dụng.
    - **No**: Nhân sự bấm `import/apply` → Cập nhật DB và ghi `GoogleSheetsSyncLog` → `(Final)`.

---

## HƯỚNG DẪN VẼ TRÊN STARUML

1. **Tạo Diagram:** `Add Diagram` → **`Activity Diagram`**.
2. **Tạo Swimlane (Partition):** Kéo **`Swimlane (Vertical)`** từ Toolbox cho từng Actor/Thành phần (ví dụ `Resident`, `Frontend`, `Controller/Service`, `Database`), kéo giãn đủ rộng theo chiều dọc.
3. **Nút Bắt đầu & Kết thúc:** Bắt buộc có 1 **`Initial Node`** (chấm đen đặc) và ít nhất 1 **`Activity Final Node`** (vòng tròn đen có viền).
4. **Action, Decision & Merge:**
   - Dùng **`Action`** cho từng bước xử lý.
   - Dùng **`Decision`** (hình thoi) cho mọi nhánh điều kiện `rẽ nhánh`, gắn `[Điều kiện]` (Guard) ở dạng `[Yes]`/`[No]` trên mỗi **`Control Flow`**.
   - Dùng **`Merge`** (hình thoi hợp nhất) trước khi gộp nhiều nhánh về chung 1 bước sau đó *(tránh nối thẳng nhiều mũi tên vào 1 Action nếu tuân thủ UML chặt chẽ)*.
5. **Fork & Join:** Dùng thanh ngang **`Fork`** / **`Join`** khi có hai tác vụ thực sự chạy song song/độc lập (ví dụ gửi Notification và đẩy SyncQueue, hoặc set Cookie vs SecureStorage).
6. **Lỗi cần tránh:** Thiếu Guard `[điều kiện]` trên đường ra của Decision; để node trôi lơ lửng không kết thúc ở Final Node; quên đặt Action đúng cột Swimlane.
