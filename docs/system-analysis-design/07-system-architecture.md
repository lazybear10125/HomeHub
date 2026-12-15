# 07. KIẾN TRÚC TỔNG THỂ HỆ THỐNG (SYSTEM ARCHITECTURE)

## 1. Tổng quan kiến trúc đa tầng & đa nền tảng

Hệ thống HomeHub (BuildingCare) vận hành theo **kiến trúc Client–Server phân lớp (Layered Monolith Backend + SPA/Capacitor Client)** kết hợp **giao tiếp thời gian thực (STOMP WebSocket)** và **tích hợp dịch vụ ngoài theo hướng sự kiện / bất đồng bộ**.

```mermaid
flowchart TB
    subgraph Clients["Tầng Trình Bày (Client / Presentation Tier)"]
        direction LR
        Web["Web Browser / PWA<br/>(React 18 + Vite + Tailwind + sw.js)"]
        Android["Android Native App (Capacitor 8)<br/>com.homehub.buildingcare<br/>(MainActivity + HomeHubDocumentPlugin)"]
        PlatformLayer["Tầng trừu tượng Platform<br/>(src/platform/*: runtime, secure-storage,<br/>file-adapter, media-adapter, lifecycle-adapter)"]
        Web --> PlatformLayer
        Android --> PlatformLayer
    end

    subgraph Network["Tầng Giao Tiếp (Transport)"]
        HTTPS["REST API over HTTPS<br/>Axios + JWT Bearer + HttpOnly Refresh Cookie"]
        WSS["STOMP over WebSocket (/ws-chat)<br/>@stomp/stompjs + JWT CONNECT Header"]
    end

    PlatformLayer --> HTTPS
    PlatformLayer --> WSS

    subgraph Backend["Tầng Ứng Dụng Backend (Spring Boot 3.5.15 / Java 21)"]
        Security["Security & Auth Filters<br/>SecurityConfig + JwtAuthenticationFilter<br/>+ WebSocketAuthChannelInterceptor"]
        Controllers["20 REST Controllers + 1 STOMP Controller"]
        Services["Business Services + Rate Limiters<br/>+ ScheduledOperationsService (6 Crons)"]
        Events["ApplicationEventPublisher<br/>SyncChangeEvent -> GoogleSheetsQueue"]
        Repositories["54 Spring Data JPA Repositories"]
        Security --> Controllers --> Services --> Repositories
        Services --> Events
    end

    HTTPS --> Security
    WSS --> Security

    subgraph DataAndExt["Tầng Dữ liệu & Dịch vụ Ngoài"]
        DB[("PostgreSQL (Prod/Render)<br/>MySQL 8 (Docker) / H2 (Test)<br/>55 Tables")]
        Storage["FileStorageService<br/>uploads/ & private-uploads/<br/>hoặc Cloudinary HTTPS"]
        Gemini["Google Gemini API<br/>(Chat Complaint, HomeHub AI, Meter OCR)"]
        GSheets["Google Sheets API v4<br/>(20 Module Sync 2 chiều)"]
        SMTP["SMTP Mail Server<br/>(Password Reset)"]
    end

    Repositories --> DB
    Services --> Storage
    Services --> Gemini
    Events --> GSheets
    Services --> SMTP
```

---

## 2. Chi tiết kiến trúc từng tầng

### 2.1. Tầng Frontend & Multi-Platform (`frontend/`)
- **SPA Core (`react-router-dom` v6 + React 18):** Điều phối định tuyến theo vai trò qua `ProtectedRoute` và `PublicOnlyRoute`. Không có state store nặng như Redux/Zustand; trạng thái toàn cục quản lý qua React Context (`AuthContext`, `ToastContext`) và lưu trữ phiên làm việc tạm qua `sessionStorage` (lịch sử hội thoại AI, nháp phản ánh, trạng thái cửa sổ chat) hoặc RAM (`accessToken` trong `api.js`).
- **Tầng Dịch vụ HTTP & Socket (`services/`):**
  - `api.js`: Chuẩn hóa URL môi trường (`normalizeApiBaseUrl()`), interceptor gắn `Authorization: Bearer`, cơ chế refresh deduplication (`failedQueue`) chống gọi lặp `/api/auth/refresh`.
  - `endpoints.js`: Chuẩn hóa lớp bọc API chia theo 18 nhóm domain, bóc `res.data.data` tự động (`unwrap`).
  - `chat-socket.js`: Bọc `@stomp/stompjs`, chủ động gọi `refreshAccessTokenBeforeSocketConnect` qua `beforeConnect`, tự động reconnect mỗi 3 giây và quản lý subscription đa phòng.
- **Tầng Adapter Đa Nền tảng (`platform/`):** Tách biệt hoàn toàn logic trình duyệt Web khỏi Android Capacitor:
  - `runtime.js`: Phân biệt Web vs Native (`Capacitor.isNativePlatform()`).
  - `secure-storage.js`: Keystore Android (`@aparajita/capacitor-secure-storage`) vs Cookie/hint Web.
  - `file-adapter.js`: `Intent.ACTION_VIEW` qua custom plugin `HomeHubDocument` + `FileProvider` trên Android vs `window.open` / `<a download>` trên Web.
  - `media-adapter.js`: `@capacitor/camera` + xin quyền runtime trên Android vs `<input type="file">` trên Web.
  - `lifecycle-adapter.js`: Xử lý nút Back Android (`handleAndroidHardwareBack`), bàn phím (`Keyboard`), Safe Area (`WindowInsetsCompat` trong `MainActivity.java`), Deep Link (`com.homehub.buildingcare://`), mạng (`@capacitor/network`), và Service Worker (`/sw.js`) trên Web prod.

### 2.2. Tầng Backend Spring Boot (`backend/`)
- **Filter Chain & Bảo mật (`config/`, `security/`):**
  - `SecurityConfig`: Stateless session, CSRF tắt, `@EnableMethodSecurity`, danh sách CORS origins hợp lệ chặt chẽ (bao gồm cả `capacitor://localhost`, `ionic://localhost`, `https://localhost`).
  - `JwtAuthenticationFilter`: Phân tích Bearer JWT, nạp `CustomUserDetails` vào `SecurityContextHolder`, gắn thuộc tính lỗi `jwt_error` để trả JSON `401` rõ nghĩa.
  - `WebSocketAuthChannelInterceptor`: Chặn từng STOMP frame (`CONNECT` kiểm tra JWT, `SUBSCRIBE /topic/chat.room.{id}` kiểm tra thành viên hợp lệ không bị ban, `SEND` kiểm tra Principal).
- **Lớp Controller & Exception Handling (`controller/`, `exception/`):**
  - 20 `@RestController` + 1 `@Controller` STOMP (`ChatWebSocketController`).
  - Mọi phản hồi JSON chuẩn hóa qua `ApiResponse<T>` (`success`, `message`, `data`, `timestamp`).
  - `GlobalExceptionHandler`: Chuyển mọi ngoại lệ (`ResourceNotFoundException` 404, `BusinessException` 400, `ConflictException` 409, `UnauthorizedException` 401, `ForbiddenException` 403, `TooManyRequestsException` 429, `MethodArgumentNotValidException` 400) về chuẩn JSON thống nhất.
- **Lớp Service, Event & Scheduler (`service/`):**
  - Các giao dịch ghi tiền/công nợ/phân công đều dùng `@Transactional` kèm Pessimistic Lock (`LockModeType.PESSIMISTIC_WRITE`) để chống tranh chấp đồng thời (race condition).
  - Giao tiếp giữa module nghiệp vụ và Google Sheets tách rời bằng Spring Event (`SyncChangeEvent` → `@TransactionalEventListener` đẩy hàng đợi `google_sheets_sync_queue`).
  - `ScheduledOperationsService`: Chạy 6 tiến trình nền theo lịch (`cron`) cho kỳ điện nước, hóa đơn quá hạn, SLA phản ánh, nhắc bảo trì và hết hạn hợp đồng.
- **Lớp Lưu trữ & Ấn phẩm (`FileStorageService`, `PdfDocumentService`, `ExcelExportService`):**
  - Tách vùng lưu trữ công khai (`uploads/`) phục vụ qua `WebMvcConfig` và vùng riêng tư (`private-uploads/`) yêu cầu đi qua API xác thực quyền (hoặc đẩy Cloudinary khi cấu hình).
  - Sinh tài liệu nhị phân tại chỗ bằng **OpenPDF** (Hóa đơn PDF, Biên lai PDF), **PDFBox** (chuyển trang PDF sang PNG độ phân giải cao), **Apache POI** (xuất `.xlsx` cho hóa đơn và báo cáo điện nước).

---

## 3. Luồng dữ liệu tổng quát theo mô hình Request Lifecycle

1. **HTTP REST Flow:** `UI Page/Component` → `endpoints.js` → `Axios (api.js)` *(gắn Bearer JWT)* → `JwtAuthenticationFilter` → `@PreAuthorize` trên `Controller` → `Service` *(kiểm tra IDOR + Business Rule + `@Transactional`)* → `Repository (JPA/Hibernate)` → `Database` → *(tùy chọn)* phát `SyncChangeEvent` / gọi `NotificationService` / ghi `ActivityLogService` → trả `ApiResponse<T>`.
2. **STOMP Realtime Chat Flow:** `FloatingChatWidget` → `ChatSocketManager.sendMessage()` → `/ws-chat` (`CONNECT` đã xác thực JWT) → `@MessageMapping("/chat/rooms/{roomId}/send")` → `ChatMessageService` *(kiểm tra `ChatMember`, `ChatUserBlock`, `ChatRateLimiter`)* → lưu `chat_messages` → `SimpMessagingTemplate.convertAndSend("/topic/chat.room.{roomId}")` & `/user/queue/chat` → mọi client đang subscribe nhận tức thời.
3. **File Protected Flow (PDF/Hợp đồng/Giấy tờ/Chat Attachment):** Client dùng Axios Bearer Token tải dạng `blob` → Backend kiểm tra quyền tại Controller/Service → đọc stream từ `private-uploads/...` → Android ghi xuống `Directory.Cache` / `Directory.Documents/HomeHub` và gọi `HomeHubDocumentPlugin.openDocument()` qua `FileProvider`.
