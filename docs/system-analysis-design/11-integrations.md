# 11. PHÂN TÍCH CÁC LUỒNG TÍCH HỢP (INTEGRATIONS)

Hệ thống HomeHub hiện tích hợp **8 cơ chế giao tiếp & dịch vụ liên thông** giữa client Web/Android, server Spring Boot và các nền tảng bên ngoài.

---

## 1. Tích hợp REST API qua HTTPS (`api.js` ↔ `Controllers`)

- **Kiến trúc & Đường dẫn:**
  - Giao thức HTTPS JSON (kèm `multipart/form-data` cho upload file và `blob` cho PDF/PNG/XLSX).
  - `normalizeApiBaseUrl()` trong `frontend/src/services/api.js` tự động điều hướng URL theo môi trường:
    - Web Dev: `/api` (proxy qua Vite dev server tới `http://localhost:8080`).
    - Android Dev (Debug): `http://10.0.2.2:8080/api` (hoặc cấu hình LAN).
    - Production (Web & Android APK): Bắt buộc đọc `VITE_API_BASE_URL`, tự loại bỏ giá trị `localhost` hoặc `/api` tương đối nếu đóng gói Production (fallback về `https://buildingcare-backend.onrender.com/api`).
- **Xác thực & Timeout:** `Authorization: Bearer <accessToken>`, `withCredentials: true`, `timeout: 60000` ms.
- **Xử lý lỗi & Retry:** Chuẩn hóa lỗi qua `extractApiError()`, tự động phát hiện mất mạng (`isNetworkConnectionError()`) và hết hạn phiên (`isAuthExpiredError()`).

---

## 2. Cơ chế JWT, Cookie & Android Keystore Session (`AuthService` + `secure-storage.js`)

- **Luồng dữ liệu đa nền tảng:**
  - **Access Token:** JWT ký đối xứng (`JwtService`), giữ **duy nhất trong biến RAM** (`accessToken` ở `api.js`), tuyệt đối không ghi xuống `localStorage`.
  - **Refresh Token (Web):** Trả về qua cookie `HttpOnly` tên `bc_refresh_token` (`SameSite=None; Secure=true` trên Render/Prod khi HTTPS cross-site Vercel ↔ Render; `SameSite=Lax` ở local). `localStorage` chỉ giữ cờ boolean vô hại `bc_has_session = "1"`.
  - **Refresh Token (Android Capacitor):** WebView không tin cậy cross-origin `HttpOnly` cookie cho file scheme, nên Client gửi header `X-Client-Platform: android`; `AuthController` trả `refreshToken` trong body `AuthResponse`, Frontend lưu vào Android Keystore thông qua `@aparajita/capacitor-secure-storage` (`homehub_secure_refresh_token`) và tự động dọn sạch token khỏi `localStorage`.
- **Token Rotation & Concurrency:** Mỗi lần `/api/auth/refresh`, token cũ trong DB bị `revoked = true` và cấp cặp token mới. Trên Frontend, biến `refreshPromise` gom mọi request lỗi `401` đồng thời vào `failedQueue` để chỉ gọi `/refresh` đúng 1 lần.
- **Giới hạn:** Nếu Refresh Token hết hạn (7 ngày) hoặc user bị `LOCKED`/đổi mật khẩu, phiên bị xóa sạch và chuyển về `/login`.

---

## 3. Tích hợp Chat Thời gian thực qua WebSocket STOMP (`/ws-chat`)

- **Kiến trúc:** Spring WebSocket STOMP (`WebSocketConfig`) kết hợp `@stomp/stompjs` (`ChatSocketManager`).
- **Kênh trao đổi:**
  - Endpoint kết nối: `/ws-chat` (Production dùng `wss://...`).
  - Client gửi (Application prefix `/app`): `/app/chat/rooms/{roomId}/send`, `/app/chat/rooms/{roomId}/read`.
  - Client lắng nghe: `/user/queue/chat` (cập nhật phòng/tin cá nhân), `/user/queue/chat.errors` (lỗi từ `@MessageExceptionHandler`), `/topic/chat.presence` (trạng thái online), `/topic/chat.room.{roomId}` (tin nhắn/thu hồi/sửa/xóa/ghim của phòng).
- **Xác thực & Chống nghe lén (`WebSocketAuthChannelInterceptor`):**
  - `CONNECT`: Kiểm tra header STOMP `Authorization: Bearer <token>`, gắn `Principal` vào phiên STOMP. `ChatSocketManager` tự refresh JWT trong `beforeConnect` nếu token sắp hết hạn (<45s).
  - `SUBSCRIBE`: Nếu đích là `/topic/chat.room.{roomId}`, interceptor truy vấn DB `ChatMemberRepository` xác nhận user là thành viên `isActive=true && !isBanned`; nếu không → ném `AccessDeniedException`.
- **Xử lý lỗi & Giới hạn:** Khi WebSocket đứt, `ChatSocketManager` thử reconnect mỗi `3000ms` đồng thời UI tự fallback gửi tin qua REST `POST /api/chat/rooms/{roomId}/messages`. `ChatRateLimiter` chặn spam 20 tin/15s & lặp 3 tin/12s. Lưu ý `ChatWebSocketController.sendMessage` không dùng `@Valid` mà kiểm tra độ dài trong Service.

---

## 4. Tích hợp Google Gemini AI (3 luồng nghiệp vụ)

Toàn bộ giao tiếp HTTP tới Google Generative Language API đi qua `GeminiLlmClient` dùng cấu hình `AiProperties` (`app.ai.api-key`, `model = gemini-2.5-flash`, `vision-model = gemini-2.5-flash-lite` trên Render hoặc configurable qua env):

1. **AI Complaint Assistant (`AiComplaintAssistantService`):**
   - Dùng cho `RESIDENT`: Nhận tin nhắn + lịch sử + nháp hiện tại, gắn prompt danh sách `ComplaintCategory` và danh sách căn hộ của cư dân. Trả về JSON cấu trúc (`reply`, `draft`, `missingFields`, `safetyAlert`). Có phát hiện từ khóa khẩn cấp và idempotency qua `clientRequestId`.
2. **Utility Meter Vision OCR (`UtilityMeterAiService`):**
   - Dùng cho `TECHNICIAN` / Staff khi chụp ảnh công tơ: Gửi ảnh dạng Base64 multimodal tới model Vision kèm `previousIndex` và `utilityType`. Trích xuất `aiDetectedIndex`, `aiConfidence`, `aiImageQuality`, `aiRawNote`, tự động đánh dấu nghi ngờ nếu chỉ số < chỉ số cũ.
3. **HomeHub AI Assistant & Staff Analysis (`HomeHubAiService`):**
   - Cho tất cả vai trò (`/ask`, giới hạn 20 req/60s bởi `AiChatRateLimiter`): Tổng hợp `knowledgeContext` trực tiếp từ DB **theo đúng quyền từng vai trò** (cư dân chỉ nhận dữ liệu của mình; nhân sự nhận thống kê chung).
   - Cho nhân viên (`/complaints/{id}/analyze`): Sinh tóm tắt kỹ thuật, đề xuất mức ưu tiên và mẫu câu trả lời cư dân.
- **Fallback & Giới hạn:** Nếu `GEMINI_API_KEY` chưa cấu hình hoặc API lỗi/timeout, cả 3 service đều trả phản hồi fallback an toàn để người dùng vẫn nhập tay bình thường mà không sập hệ thống. *(Lưu ý: Chưa kiểm chứng quota/độ chính xác OCR với Gemini Live trong phiên cục bộ).*

---

## 5. Tích hợp Đồng bộ Google Sheets Hai chiều

- **Kiến trúc (`GoogleSheetsSyncService`, `GoogleSheetsApiClient`, `GoogleSheetsMappingService`):**
  - Sử dụng Google Sheets API v4 + OAuth2 Service Account (`GOOGLE_SHEETS_CREDENTIALS_JSON` / path).
  - Quản lý **20 ModuleSpec** phân quyền nghiêm ngặt theo vai trò (`ADMIN`: 20, `MANAGER`: 13, `ACCOUNTANT`: 7, `TECHNICIAN`: 5, `RESIDENT`: cấm).
- **Luồng Đẩy (App → Sheets):**
  1. Service nghiệp vụ phát `SyncChangeEvent` → `GoogleSheetsSyncEventListener` ghi vào `google_sheets_sync_queue` (`PENDING`).
  2. `GoogleSheetsPollingService` / đồng bộ thủ công đẩy batch qua `GoogleSheetsExportService`, ẩn hoàn toàn trường nhạy cảm (`password`, `idCardNumber`, `documentStoredPath`, `jwt`...) và che số điện thoại cư dân.
  3. Lưu vết ánh xạ `(module_name, entity_id) <-> stable_key` vào `google_sheets_entity_mappings` kèm `lastSyncedVersion` và `lastRemoteHash`.
- **Luồng Kéo & Giải quyết Xung đột (Sheets → App):**
  - `GoogleSheetsImportService` đọc dòng từ tab tương ứng (`import/preview`), so sánh hash & `@Version` (như ở `ApartmentContract`) với bản ghi hiện tại.
  - Nếu có thay đổi đồng thời cả hai phía, tạo bản ghi `google_sheets_conflicts` (`OPEN`) chờ `ADMIN` xử lý (`USE_APP` / `USE_SHEET`).
- **Xử lý lỗi & Giới hạn:** Queue lỗi tự tăng `retryCount` và tính `nextRetryAt`; hỗ trợ `retry-failed`. Khi không có Service Account credentials thật, trạng thái hiển thị rõ chưa cấu hình.

---

## 6. Tích hợp Lưu trữ & Truyền tải Tệp tin (`FileStorageService` + `Cloudinary`)

- **Phân vùng lưu trữ:**
  - **Public (`uploads/` hoặc Cloudinary):** Ảnh sự cố (`complaints`), ảnh đồng hồ (`utility_meter_readings`), ảnh chuyển khoản (`payments`). Truy cập công khai qua `/uploads/**` (`WebMvcConfig`) hoặc URL Cloudinary `https://res.cloudinary.com/...`.
  - **Private (`private-uploads/`):** Hợp đồng (`contracts/`), giấy tờ xác thực cư trú & tài liệu tòa nhà (`residency/`), tệp đính kèm chat (`chat/`). Không cấu hình làm static resource; bắt buộc tải qua API có JWT và kiểm tra quyền sở hữu.
- **Kiểm soát & Giới hạn:** Đọc ngưỡng `MAX_UPLOAD_SIZE_MB` từ `SettingService` (mặc định 5MB), kiểm tra đuôi file/MIME an toàn; tên file được làm sạch và sinh UUID tránh path traversal.

---

## 7. Tích hợp Thông báo (`NotificationService` + Android Local/Push)

- **Backend → Frontend (In-App):** Các service nghiệp vụ & 6 cron job tạo bản ghi `notifications` và gửi tới từng `user_id`. `PortalLayout` gọi `GET /api/notifications/unread-count` mỗi 30 giây (và khi chuyển trang / resume app từ background trên Android).
- **Android Notification Adapter (`notification-adapter.js`):**
  - Gọi `HomeHubDocument.isPushConfigured()` kiểm tra xem `google_app_id` (từ `google-services.json`) có tồn tại trong build không trước khi đăng ký `@capacitor/push-notifications`, tránh crash khi chưa cấu hình Firebase.
  - Sử dụng `@capacitor/local-notifications` cho cảnh báo cục bộ và lắng nghe sự kiện click để phát `homehub:open-chat-room` / điều hướng route.

---

## 8. Tích hợp Android Capacitor Bridge (`frontend/src/platform/*` ↔ `MainActivity.java`)

- **Kiến trúc Bridge:** JS gọi trực tiếp qua `@capacitor/*` plugins và custom plugin `HomeHubDocument` (`HomeHubDocumentPlugin.java`) đăng ký trong `MainActivity.java`.
- **Các điểm tích hợp đặc thù trên Android:**
  1. **Mở tệp PDF/PNG/Tài liệu (`file-adapter.js` + `HomeHubDocumentPlugin`):** Vì WebView Android không tự tải file từ Blob URL như trình duyệt desktop, Frontend ghi Base64 blob xuống `Directory.Cache` / `Directory.Documents/HomeHub` qua `@capacitor/filesystem`, sau đó `HomeHubDocument.openDocument()` dùng `FileProvider` (`com.homehub.buildingcare.fileprovider` khai báo tại `res/xml/file_paths.xml`) mở `Intent.ACTION_VIEW`; nếu máy không có app đọc PDF sẽ nhận lỗi `NO_VIEWER_FOUND` và fallback sang `@capacitor/share`.
  2. **Camera & Thư viện ảnh (`media-adapter.js`):** Xin quyền runtime `CAMERA` / `READ_MEDIA_IMAGES` đúng chuẩn Android 13+ trước khi chụp/chọn nhiều ảnh.
  3. **Hardware Back Button (`lifecycle-adapter.js`):** Bắt sự kiện `@capacitor/app` `backButton` theo thứ tự ưu tiên: Đóng SweetAlert → Đóng Modal (`[data-hh-modal-close]`) → Quay lại danh sách phòng Chat → Đóng Chat Widget → `window.history.back()` → Double-tap để thu nhỏ ứng dụng (`App.minimizeApp()`).
  4. **Safe Area & Bàn phím:** `MainActivity.java` áp dụng `WindowCompat.setDecorFitsSystemWindows(false)` và `WindowInsetsCompat`; `lifecycle-adapter.js` lắng nghe `keyboardWillShow` cập nhật biến CSS `--hh-keyboard-height` để `FloatingChatWidget` và form không bị bàn phím che.
  5. **Deep Link:** Lắng nghe `appUrlOpen` với custom scheme `com.homehub.buildingcare://` và phát sự kiện `homehub:deep-link` để React Router điều hướng đúng trang bên trong app.
