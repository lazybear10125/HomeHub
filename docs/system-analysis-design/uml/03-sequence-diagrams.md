# UML 03 – SƠ ĐỒ TUẦN TỰ (SEQUENCE DIAGRAMS & HƯỚNG DẪN STARUML)

Tài liệu đặc tả chi tiết **11 Sequence Diagram** chuẩn xác theo đúng tên `Controller`, `Service`, `Repository`, `Entity/DB` và `External Service` thực tế trong dự án HomeHub, sẵn sàng để vẽ lại trên StarUML kèm **Combined Fragment** (`alt`, `opt`, `loop`).

---

## 1. `SD-01`: Authentication (Đăng nhập & Làm mới Token Đa nền tảng)

- **Lifelines (từ trái sang phải):**
  1. `user: User` (`Actor`)
  2. `ui: LoginPage / api.js`
  3. `authCtrl: AuthController`
  4. `authSvc: AuthService`
  5. `jwtSvc: JwtService`
  6. `repo: UserRepository / RefreshTokenRepository`
  7. `db: Database`
- **Thứ tự Message chuẩn:**
  1. `user -> ui`: `1: Nhập username, password & bấm Đăng nhập`
  2. `ui -> ui`: `2: validate(loginSchema)`
  3. `ui -> authCtrl`: `3: POST /api/auth/login (LoginRequest, X-Client-Platform)`
  4. `authCtrl -> authSvc`: `4: login(request, platform)`
  5. `authSvc -> repo`: `5: findByUsernameWithRoles(username)`
  6. `repo -> db`: `6: SELECT users JOIN user_roles JOIN roles`
  7. `db --> repo`: `7: User`
  8. `authSvc -> authSvc`: `8: passwordEncoder.matches() & check UserStatus.ACTIVE`
  9. **`alt [Sai thông tin hoặc LOCKED]`**
     - `authSvc --> authCtrl`: `9a: throw UnauthorizedException`
     - `authCtrl --> ui`: `9b: 401 ApiResponse(error)`
     - `ui --> user`: `9c: Hiển thị thông báo lỗi`
  10. **`[Hợp lệ]`**
      - `authSvc -> jwtSvc`: `10: generateAccessToken(user)`
      - `authSvc -> jwtSvc`: `11: generateRefreshToken(user)`
      - `authSvc -> repo`: `12: save(RefreshToken)`
      - `repo -> db`: `13: INSERT INTO refresh_tokens`
      - `authSvc --> authCtrl`: `14: AuthResult(accessToken, refreshToken, userDto)`
      - **`alt [platform == web]`**
        - `authCtrl -> authCtrl`: `15a: Set-Cookie bc_refresh_token (HttpOnly, SameSite)`
        - `authCtrl --> ui`: `15b: 200 ApiResponse(accessToken, user)`
        - `ui -> ui`: `15c: setAccessToken(RAM) & localStorage.set("bc_has_session","1")`
      - **`[platform == android]`**
        - `authCtrl --> ui`: `16a: 200 ApiResponse(accessToken, refreshToken, user)`
        - `ui -> ui`: `16b: setAccessToken(RAM) & SecureStorage.set(refreshToken)`
      - `ui --> user`: `17: Điều hướng getHomePathForUser(user)`

---

## 2. `SD-02`: Quản lý Căn hộ (Tạo Căn hộ Mới)

- **Lifelines:** `staff: Manager/Admin` → `ui: ApartmentsPage` → `ctrl: BuildingController` → `svc: BuildingService` → `aptRepo: ApartmentRepository` → `actRepo: ActivityLogService` → `evt: ApplicationEventPublisher` → `db: Database`
- **Thứ tự Message chuẩn:**
  1. `staff -> ui`: `1: Nhập tòa nhà, tầng, số phòng, diện tích, số phòng ngủ`
  2. `ui -> ctrl`: `2: POST /api/apartments (ApartmentRequest, Bearer JWT)`
  3. `ctrl -> ctrl`: `3: @PreAuthorize(ADMIN, MANAGER) & @Valid`
  4. `ctrl -> svc`: `4: createApartment(request)`
  5. `svc -> aptRepo`: `5: findBuilding & Floor; chuẩn hóa apartmentCode`
  6. `svc -> aptRepo`: `6: existsActiveByCodeOrSlot(...)`
  7. `aptRepo -> db`: `7: SELECT ... WHERE deleted_at IS NULL`
  8. **`alt [Trùng mã hoặc vị trí tầng/phòng]`**
     - `svc --> ctrl`: `8a: throw ConflictException` → `409 Conflict`
  9. **`[Không trùng]`**
     - `svc -> aptRepo`: `9: save(Apartment)`
     - `aptRepo -> db`: `10: INSERT INTO apartments`
     - `svc -> actRepo`: `11: log(CREATE_APARTMENT)`
     - `svc -> evt`: `12: publishEvent(SyncChangeEvent("APARTMENTS", id))`
     - `svc --> ctrl`: `13: ApartmentResponse`
     - `ctrl --> ui`: `14: 201 ApiResponse<ApartmentResponse>`

---

## 3. `SD-03`: Quản lý Cư dân (Phê duyệt Yêu cầu Cư trú Online)

- **Lifelines:** `mgr: Manager` → `ui: ResidencyRequestsPage` → `ctrl: ResidencyController` → `svc: ResidencyVerificationService` → `reqRepo: ResidencyRequestRepository` → `ownerRepo: ApartmentOwnerRepository / ApartmentResidentRepository` → `chatSync: ChatMembershipSyncService` → `notifSvc: NotificationService` → `db: Database`
- **Thứ tự Message chuẩn:**
  1. `mgr -> ui`: `1: Xem chi tiết hồ sơ & bấm Phê duyệt`
  2. `ui -> ctrl`: `2: POST /api/manager/residency-requests/{id}/approve`
  3. `ctrl -> svc`: `3: approveRequest(requestId)`
  4. `svc -> reqRepo`: `4: findByIdForUpdate(requestId)` (`SELECT ... FOR UPDATE`)
  5. **`alt [OWNERSHIP / CO_OWNER]`**
     - `svc -> ownerRepo`: `5a: sumActiveOwnershipPercentage(apartmentId)`
     - **`opt [Tổng % sở hữu > 100%]`**
       - `svc --> ctrl`: `5b: throw BusinessException("Vượt quá 100%")`
     - `svc -> ownerRepo`: `5c: save(ApartmentOwner)`
  6. **`opt [alsoResiding == true hoặc TENANCY/FAMILY_MEMBER]`**
     - `svc -> ownerRepo`: `6: save(ApartmentResident ACTIVE)`
  7. `svc -> db`: `7: UPDATE apartments SET status = 'OCCUPIED' (nếu đang EMPTY)`
  8. `svc -> reqRepo`: `8: save(request.status = APPROVED, activeDedupeKey = null)`
  9. `svc -> chatSync`: `9: syncUserMemberships(resident.userId)`
  10. `svc -> notifSvc`: `10: notifyUser(residentUser, RESIDENCY, requestId)`
  11. `svc --> ctrl`: `11: ResidencyRequestResponse` → `200 OK`

---

## 4. `SD-04`: Tạo và Phát hành Hóa đơn Hàng loạt

- **Lifelines:** `acc: Accountant` → `ui: InvoicesPage` → `ctrl: FinanceController` → `svc: FinanceService` → `aptRepo: ApartmentRepository` → `feeRepo: FeeTypeRepository` → `utilRepo: UtilityMeterReadingRepository` → `invRepo: InvoiceRepository` → `notifSvc: NotificationService` → `evt: ApplicationEventPublisher` → `db: Database`
- **Thứ tự Message chuẩn:**
  1. `acc -> ui`: `1: Chọn tháng, năm, danh sách FeeType & bấm Sinh hóa đơn hàng loạt`
  2. `ui -> ctrl`: `2: POST /api/invoices/generate-batch (GenerateBatchInvoiceRequest)`
  3. `ctrl -> svc`: `3: generateBatchInvoices(req)`
  4. `svc -> aptRepo`: `4: findByStatusAndDeletedAtIsNull(OCCUPIED)`
  5. `svc -> feeRepo`: `5: resolveBatchFees(req)`
  6. **`loop [Mỗi Apartment apt trong danh sách OCCUPIED]`**
     - `svc -> invRepo`: `6.1: existsByApartmentIdAndBillingYearAndBillingMonth(...)`
     - **`alt [Chưa có hóa đơn kỳ này]`**
       - **`loop [Mỗi FeeType fee]`**
         - `svc -> utilRepo`: `6.2: (nếu USAGE) lấy reading CONFIRMED; (nếu PER_VEHICLE) đếm xe ACTIVE; (nếu PER_SQM) nhân area`
       - **`opt [!items.isEmpty()]`**
         - `svc -> invRepo`: `6.3: save(Invoice UNPAID + InvoiceItems)` → `INSERT invoices, invoice_items`
         - `svc -> utilRepo`: `6.4: markReadingsAsBilled(readings, invoiceId)` → `UPDATE utility_meter_readings SET status='BILLED'`
         - `svc -> evt`: `6.5: publishSync("INVOICES", invoiceId)`
         - `svc -> notifSvc`: `6.6: notifyApartmentResidents(aptId, INVOICE)`
  7. `svc -> db`: `7: activityLogService.log(GENERATE_BATCH_INVOICES)`
  8. `svc --> ctrl`: `8: BatchInvoiceResultDto` → `201 Created`

---

## 5. `SD-05`: Xác nhận Thanh toán

```mermaid
sequenceDiagram
    actor Acc as Accountant
    participant UI as PaymentsPage
    participant Ctrl as FinanceController
    participant Svc as FinanceService
    participant PayRepo as PaymentRepository
    participant InvRepo as InvoiceRepository
    participant Notif as NotificationService
    participant DB as Database

    Acc->>UI: Bấm Xác nhận giao dịch
    UI->>Ctrl: POST /api/payments/{id}/confirm (JWT)
    Ctrl->>Svc: confirmPayment(paymentId)
    Svc->>PayRepo: findByIdForUpdate(paymentId)
    PayRepo->>DB: SELECT * FROM payments WHERE id=? FOR UPDATE
    DB-->>PayRepo: Payment (status=PENDING)
    Svc->>InvRepo: findByIdForUpdate(invoiceId)
    InvRepo->>DB: SELECT * FROM invoices WHERE id=? FOR UPDATE
    DB-->>InvRepo: Invoice
    alt Payment không hợp lệ hoặc vượt remainingAmount
        Svc-->>Ctrl: throw ConflictException / BusinessException
        Ctrl-->>UI: 409 / 400
    else Hợp lệ
        Svc->>PayRepo: save(status=CONFIRMED, confirmedBy, confirmedAt)
        PayRepo->>DB: UPDATE payments
        Svc->>Svc: newPaid = paid + amount; newRemaining = max(0, total - newPaid)
        alt newRemaining == 0
            Svc->>Svc: invoice.status = PAID
        else quá dueDate
            Svc->>Svc: invoice.status = OVERDUE
        else
            Svc->>Svc: invoice.status = PARTIALLY_PAID
        end
        Svc->>InvRepo: save(invoice)
        InvRepo->>DB: UPDATE invoices
        Svc->>Notif: notifyApartmentResidents(PAYMENT, invoiceId)
        Svc->>Svc: activityLog & publishSync(INVOICES, PAYMENTS)
        Svc-->>Ctrl: PaymentResponse
        Ctrl-->>UI: 200 ApiResponse<PaymentResponse>
    end
```

---

## 6. `SD-06`: Tiếp nhận & Xử lý Phản ánh (Từ Cư dân đến Đóng hồ sơ)

- **Lifelines:** `res: Resident` → `mgr: Manager` → `tech: Technician` → `ctrl: ComplaintController` → `svc: ComplaintService` → `repo: ComplaintRepository / AssignmentRepository / HistoryRepository` → `notif: NotificationService`
- **Thứ tự Message:**
  1. `res -> ctrl`: `1: POST /api/complaints (CreateComplaintRequest)` → `svc.createComplaint()` → Kiểm tra `requireResidentApartmentAccess`, tạo `Complaint (PENDING)`, `AttachmentStage.BEFORE`, `History`, thông báo `MANAGER`.
  2. `mgr -> ctrl`: `2: POST /api/complaints/{id}/confirm` → `svc.confirmComplaint()` → Chuyển `CONFIRMED`, thông báo `RESIDENT`.
  3. `mgr -> ctrl`: `3: POST /api/complaint-assignments` → *(chi tiết ở `SD-07`)*.
  4. `tech -> ctrl`: `4: PATCH /api/complaints/{id}/status (IN_PROGRESS)` → `svc.updateStatusByTechnician()` → Check `TECHNICIAN_TRANSITIONS` → Lưu `IN_PROGRESS`, thông báo `RESIDENT`.
  5. `tech -> ctrl`: `5: PATCH /api/complaints/{id}/status (RESOLVED, AFTER_FIX attachments, resolutionSummary)` → Chuyển `RESOLVED`, `Assignment = COMPLETED`, thông báo `MANAGER` & `RESIDENT`.
  6. `mgr -> ctrl`: `6: POST /api/complaints/{id}/close` → `svc.closeComplaint()` → Check `status == RESOLVED`, chuyển `CLOSED`, ghi `closedAt`, thông báo `RESIDENT` mời đánh giá.
  7. **`opt [Cư dân gửi đánh giá]`** `res -> ctrl`: `7: POST /api/complaint-ratings (1..5 sao)` → Lưu `ComplaintRating`.

---

## 7. `SD-07`: Phân công Kỹ thuật

- **Lifelines:** `mgr: Manager` → `ui: ComplaintDetailPage` → `ctrl: ComplaintController` → `svc: ComplaintService` → `compRepo: ComplaintRepository` → `userRepo: UserRepository` → `assignRepo: ComplaintAssignmentRepository` → `notif: NotificationService` → `evt: EventPublisher`
- **Thứ tự Message:**
  1. `mgr -> ui`: `1: Chọn Kỹ thuật viên & hạn xử lý, bấm Phân công`
  2. `ui -> ctrl`: `2: POST /api/complaint-assignments (AssignTechnicianRequest)`
  3. `ctrl -> svc`: `3: assignTechnician(req)`
  4. `svc -> compRepo`: `4: findByIdForUpdate(complaintId)` (check `status` là `CONFIRMED` hoặc `ASSIGNED`)
  5. `svc -> userRepo`: `5: findByIdWithRoles(technicianId)` (check có role `TECHNICIAN` & `ACTIVE`)
  6. **`opt [Đã có phân công isCurrent = true trước đó]`**
     - `svc -> assignRepo`: `6a: Đặt prev.current = false, prev.status = REASSIGNED & save`
  7. `svc -> assignRepo`: `7: save(new ComplaintAssignment(current=true, status=ASSIGNED))`
  8. `svc -> evt`: `8: publishEvent(SyncChangeEvent("TECHNICIAN_TASKS", id))`
  9. `svc -> compRepo`: `9: complaint.status = ASSIGNED & save`
  10. `svc -> compRepo`: `10: appendHistory(oldStatus -> ASSIGNED)`
  11. `svc -> notif`: `11: notifyUser(technician) & notifyApartmentResidents(complaint)`
  12. `svc --> ctrl`: `12: AssignmentDto` → `201 Created`

---

## 8. `SD-08`: Gửi Thông báo Tòa nhà

- **Lifelines:** `mgr: Manager` → `ui: AnnouncementsPage` → `ctrl: CommunicationController` → `svc: NotificationService` → `annRepo: AnnouncementRepository` → `userRepo: UserRepository` → `notifRepo: NotificationRepository` → `evt: EventPublisher`
- **Thứ tự Message:**
  1. `mgr -> ui`: `1: Soạn tiêu đề, nội dung, chọn targetType (ALL_RESIDENTS / ROLE / APARTMENT)`
  2. `ui -> ctrl`: `2: POST /api/announcements (CreateAnnouncementRequest)`
  3. `ctrl -> svc`: `3: createAnnouncement(req)`
  4. `svc -> annRepo`: `4: save(Announcement)`
  5. `svc -> userRepo`: `5: resolveTargetUsers(targetType, targetRole, targetApartmentId)`
  6. **`loop [Mỗi User targetUser trong danh sách]`**
     - `svc -> notifRepo`: `6.1: save(Notification(isRead=false, type=ANNOUNCEMENT))`
  7. `svc -> evt`: `7: publishEvent(SyncChangeEvent("ANNOUNCEMENTS", announcementId))`
  8. `svc --> ctrl`: `8: AnnouncementResponse` → `201 Created`
  9. *(Bất đồng bộ)* `PortalLayout` của các client gọi `GET /api/notifications/unread-count` mỗi 30s để hiển thị thông báo mới.

---

## 9. `SD-09`: Chat Thời gian thực (STOMP WebSocket)

- **Lifelines:** `sender: User A` → `wsClient: ChatSocketManager` → `interceptor: WebSocketAuthChannelInterceptor` → `wsCtrl: ChatWebSocketController` → `msgSvc: ChatMessageService` → `limiter: ChatRateLimiter` → `db: Database` → `broker: SimpMessagingTemplate` → `recvClient: User B`
- **Thứ tự Message:**
  1. `wsClient -> interceptor`: `1: STOMP CONNECT (Authorization: Bearer JWT)`
  2. `interceptor -> interceptor`: `2: jwtService.isTokenValid() & setUser(Principal)`
  3. `wsClient -> interceptor`: `3: STOMP SUBSCRIBE (/topic/chat.room.{roomId})`
  4. `interceptor -> db`: `4: Check chat_members (userId, roomId, isActive=true, !isBanned)`
  5. `sender -> wsClient`: `5: Nhập nội dung tin nhắn & nhấn Gửi`
  6. `wsClient -> wsCtrl`: `6: STOMP SEND /app/chat/rooms/{roomId}/send (SendChatMessageRequest)`
  7. `wsCtrl -> msgSvc`: `7: sendMessage(roomId, userId, req)`
  8. `msgSvc -> limiter`: `8: checkAndRecord(userId, content)` (20 tin/15s, chống lặp 3 lần/12s)
  9. `msgSvc -> db`: `9: Check member !restricted, !banned, !ChatUserBlock, !duplicate clientMessageId`
  10. `msgSvc -> db`: `10: INSERT chat_messages & UPDATE chat_rooms.last_message_*`
  11. `msgSvc -> broker`: `11: convertAndSend("/topic/chat.room." + roomId, event)`
  12. `msgSvc -> broker`: `12: convertAndSendToUser(members, "/queue/chat", summaryEvent)`
  13. `broker --> recvClient`: `13: MESSAGE frame (/topic/chat.room.{roomId})`
  14. **`opt [Ngoại lệ BusinessException / TooManyRequestsException]`**
      - `wsCtrl --> broker`: `14a: @MessageExceptionHandler -> convertAndSendToUser("/queue/chat.errors")`

---

## 10. `SD-10`: Sử dụng AI Chatbot (`HomeHubAiService`)

- **Lifelines:** `user: Authenticated User` → `ui: HomeHubAiAssistantPage` → `ctrl: HomeHubAiController` → `svc: HomeHubAiService` → `limiter: AiChatRateLimiter` → `repos: Domain Services/Repos` → `gemini: GeminiLlmClient (Google API)`
- **Thứ tự Message:**
  1. `user -> ui`: `1: Nhập câu hỏi & gửi`
  2. `ui -> ctrl`: `2: POST /api/ai/assistant/ask (AssistantAskRequest)`
  3. `ctrl -> svc`: `3: askAssistant(req)`
  4. `svc -> limiter`: `4: checkAndRecord(actorId)` (20 req/60s)
  5. **`alt [user chỉ có vai trò RESIDENT]`**
     - `svc -> repos`: `5a: Nạp ONLY căn hộ/hóa đơn/chỉ số/xe/hợp đồng/phản ánh của chính user`
  6. **`[user là STAFF (ADMIN/MANAGER/ACCOUNTANT/TECHNICIAN)]`**
     - `svc -> repos`: `5b: Nạp thống kê tổng hợp (không PII) + task riêng nếu TECHNICIAN`
  7. `svc -> gemini`: `6: generateContent(systemPrompt + knowledgeContext + history + question)`
  8. **`alt [Gemini API thành công]`**
     - `gemini --> svc`: `7a: Trả nội dung JSON/Text từ Gemini`
  9. **`[Gemini tắt hoặc lỗi mạng/quota]`**
     - `svc -> svc`: `7b: Sinh câu trả lời fallback từ dữ liệu local DB`
  10. `svc --> ctrl`: `8: AssistantAskResponse` → `200 OK` → `ui` hiển thị câu trả lời.

---

## 11. `SD-11`: Đồng bộ Google Sheets Hai chiều (`GoogleSheetsSyncService`)

- **Lifelines:** `staff: Admin/Staff` → `ui: GoogleSheetsPage` → `ctrl: GoogleSheetsSyncController` → `syncSvc: GoogleSheetsSyncService` → `mapSvc: GoogleSheetsMappingService` → `apiClient: GoogleSheetsApiClient (Google Sheets API)` → `db: Database`
- **Thứ tự Message:**
  1. `staff -> ui`: `1: Bấm Đồng bộ (Export) hoặc Import Preview`
  2. **`alt [Luồng Push/Export]`**
     - `ui -> ctrl`: `2a: POST /api/integrations/google-sheets/sync`
     - `ctrl -> syncSvc`: `2b: triggerManualSync(moduleName)`
     - `syncSvc -> mapSvc`: `2c: requireModuleAccess(moduleName)` (chặn `RESIDENT` & module ngoài vai trò)
     - `syncSvc -> db`: `2d: Đọc records, lọc RESTRICTED_SENSITIVE_FIELDS, mask phone`
     - `syncSvc -> apiClient`: `2e: batchUpdate / values.update lên Spreadsheet`
     - `syncSvc -> db`: `2f: Upsert google_sheets_entity_mappings & INSERT google_sheets_sync_logs`
  3. **`[Luồng Import Preview & Resolve Conflict]`**
     - `ui -> ctrl`: `3a: POST /api/integrations/google-sheets/import/preview`
     - `ctrl -> syncSvc`: `3b: previewImport(moduleName)`
     - `syncSvc -> apiClient`: `3c: values.get(sheetRange)`
     - `syncSvc -> db`: `3d: So khớp stableKey & hash/version với Entity hiện tại`
     - **`opt [Phát hiện thay đổi 2 chiều]`**
       - `syncSvc -> db`: `3e: INSERT google_sheets_conflicts (status = OPEN)`
     - `syncSvc --> ctrl`: `3f: ImportResultDto (preview rows + conflicts)`
     - `staff -> ctrl`: `3g: POST .../conflicts/{id}/resolve (USE_APP / USE_SHEET)` → `ADMIN` phân giải → Áp dụng `import/apply`.

---

## HƯỚNG DẪN VẼ SEQUENCE DIAGRAM TRÊN STARUML

1. **Tạo Diagram:** `Add Diagram` → **`Sequence Diagram`**.
2. **Đặt Lifeline đúng thứ tự:** Tạo Actor ngoài cùng bên trái, tiếp theo là `Frontend UI` → `Controller` → `Service` → `Repository` → `Database` → `External Service` (ngoài cùng bên phải). Đặt tên dạng `tênBiến : TênLớp` (ví dụ `svc : FinanceService`).
3. **Message & Return:**
   - Gọi hàm đồng bộ: dùng **`Message`** (nét liền, đầu mũi tên đặc) — tự động tạo `Activation Bar` (thanh chữ nhật dọc trên Lifeline).
   - Trả kết quả: dùng **`Reply Message`** (nét đứt, đầu mũi tên nhọn mở).
   - Tự gọi nội bộ (validate/hash): dùng **`Self Message`**.
4. **Combined Fragment (`alt`, `opt`, `loop`):**
   - Kéo **`Combined Fragment`** từ Toolbox, đặt `interactionOperator` thành `alt` (rẽ nhánh if/else — dùng `Operand` ngăn cách bằng vạch đứt), `opt` (tùy chọn if không có else), hoặc `loop` (vòng lặp).
   - Đặt Guard chính xác trên mỗi Operand (ví dụ `[newRemaining == 0]`).
5. **Lỗi cần tránh:** Dùng nhầm mũi tên bất đồng bộ cho HTTP request bình thường; vẽ xuyên qua Controller gọi thẳng Repository từ Frontend; quên `Activation` hoặc đặt nhầm thứ tự `alt` operand.
