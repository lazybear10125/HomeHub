# 10. CẤU TRÚC SOURCE CODE HỆ THỐNG

Tài liệu mô tả cấu trúc cây thư mục thực tế và trách nhiệm của từng gói/tệp quan trọng trong repository `/home/bear/Projects/HomeHub`.

---

## 1. Cấu trúc Tổng thể Repository

```text
/home/bear/Projects/HomeHub/
├── backend/                     # Spring Boot 3.5.15 (Java 21) REST API & WebSocket Server
├── frontend/                    # React 18 + Vite Web App + Capacitor 8 Android Project
├── database/                    # SQL khởi tạo ban đầu (32 bảng cũ) & 4 script migration rời
├── docs/                        # Tài liệu hệ thống cũ & bộ phân tích thiết kế mới (system-analysis-design/)
├── scripts/                     # Script build Android (build-android.sh) & file build iOS cũ ngoài phạm vi
├── docker-compose.yml           # Chạy toàn stack cục bộ (MySQL 8 + Backend + Frontend Nginx)
├── render.yaml                  # Cấu hình triển khai Managed Postgres + Backend trên Render
├── vercel.json                  # Cấu hình build/rewrite SPA Frontend trên Vercel
├── DESIGN.md                    # Đặc tả giao diện Ocean Design System
└── README.md                    # Hướng dẫn cài đặt, chạy dev, test và build Web/Android
```

---

## 2. Cấu trúc Backend (`/home/bear/Projects/HomeHub/backend/`)

```text
backend/
├── pom.xml                      # Khai báo dependency Maven (Java 21, Spring Boot 3.5.15, jjwt, OpenPDF, PDFBox, POI, Google Sheets)
├── Dockerfile                   # Multi-stage build tạo container chạy Spring Boot trên Render/Docker
├── .env.example                 # Mẫu biến môi trường Backend
└── src/
    ├── main/java/com/buildingcare/
    │   ├── BuildingCareApplication.java        # Điểm khởi chạy @SpringBootApplication & @EnableScheduling
    │   ├── config/                             # Cấu hình hạ tầng & khởi tạo dữ liệu
    │   │   ├── SecurityConfig.java             # Stateless JWT, CORS whitelist, @EnableMethodSecurity, 401/403 JSON handlers
    │   │   ├── WebMvcConfig.java               # Ánh xạ static resource /uploads/** -> thư mục local uploads
    │   │   ├── WebSocketConfig.java            # Đăng ký STOMP endpoint /ws-chat, broker /topic & /queue
    │   │   ├── PostgresSchemaHardener.java     # Gia cố partial unique indexes khi khởi động PostgreSQL
    │   │   ├── DataInitializer.java            # Seed danh mục chuẩn, SystemSettings, Bootstrap Admin (bảo vệ profile prod)
    │   │   ├── DemoDataSeeder.java             # Seed dữ liệu demo 60 căn hộ (chỉ profile non-prod)
    │   │   ├── DemoOperationsSeeder.java       # Seed hợp đồng PDF, tài liệu, bảo trì, biểu giá bậc thang, chỉ số mẫu
    │   │   ├── AiProperties.java               # Bind cấu hình app.ai.* (Gemini URL, model, timeout, rate limit)
    │   │   ├── GoogleSheetsProperties.java     # Bind cấu hình Google Sheets API
    │   │   └── OpenApiConfig.java              # Cấu hình Swagger/OpenAPI Bearer Auth
    │   ├── controller/                         # 21 Controller (20 REST + 1 STOMP)
    │   │   ├── AuthController.java             # /api/auth/* (login, register, refresh, logout, forgot/reset/change password, me)
    │   │   ├── UserController.java             # /api/users*, /api/roles, /api/activity-logs, /api/settings*
    │   │   ├── BuildingController.java         # /api/buildings*, /api/floors*, /api/apartments*, /api/residents*
    │   │   ├── ResidencyController.java        # /api/residency-requests*, /invitations*, /manager/residency-requests*, /tenancies*, /ownerships*
    │   │   ├── ContractController.java         # /api/contracts*
    │   │   ├── VehicleController.java          # /api/vehicles*
    │   │   ├── FinanceController.java          # /api/fees*, /api/invoices*, /api/payments*, /api/payment-accounts*
    │   │   ├── UtilityMeterController.java     # /api/utility-readings* (periods, tariffs, ai-scan, confirm, generate-invoices, report, xlsx)
    │   │   ├── DashboardReportController.java  # /api/dashboard/*, /api/reports/*, /api/invoices/{id}/pdf|png, /payments/{id}/receipt/pdf
    │   │   ├── ComplaintController.java        # /api/complaints*, /api/complaint-assignments*, /comments, /ratings
    │   │   ├── AiComplaintController.java      # /api/ai/complaints/* (Resident)
    │   │   ├── HomeHubAiController.java        # /api/ai/assistant/* (Ask đa vai trò & Analyze phản ánh)
    │   │   ├── MaintenanceController.java      # /api/maintenance/* (assets, schedules, logs)
    │   │   ├── CommunicationController.java    # /api/announcements*, /api/notifications*
    │   │   ├── BuildingDocumentController.java # /api/documents*
    │   │   ├── ChatController.java             # /api/chat/* (rooms, members, ban/restrict, block, messages, pin, attachments)
    │   │   ├── ChatWebSocketController.java    # @Controller STOMP (/app/chat/rooms/{id}/send & /read)
    │   │   ├── GoogleSheetsSyncController.java # /api/integrations/google-sheets/*
    │   │   ├── IntegrationHealthController.java# /api/integrations/status & /test-all
    │   │   ├── FileUploadController.java       # /api/files/upload
    │   │   └── HealthController.java           # /api/health
    │   ├── dto/                                # 20 file DTO theo domain (Request Validation + Response builders)
    │   ├── entity/                             # 55 JPA Entities + enums/ (37 Enum)
    │   ├── repository/                         # 54 Spring Data JPA Repositories (JPQL search, @Lock PESSIMISTIC_WRITE)
    │   ├── security/                           # JwtService, JwtAuthenticationFilter, WebSocketAuthChannelInterceptor, CustomUserDetails, SecurityUtils
    │   ├── service/                            # Tầng nghiệp vụ chính
    │   │   ├── AuthService, UserService, SettingService, ActivityLogService, DashboardService
    │   │   ├── BuildingService, ResidencyVerificationService, ContractService, VehicleService
    │   │   ├── FinanceService, UtilityMeterService, UtilityTariffService, PdfDocumentService, ExcelExportService
    │   │   ├── ComplaintService, MaintenanceService, NotificationService, BuildingDocumentService
    │   │   ├── ChatRoomService, ChatMessageService, ChatMembershipSyncService, ChatPresenceService, ChatRateLimiter
    │   │   ├── FileStorageService, PasswordResetRateLimiter, ScheduledOperationsService
    │   │   ├── ai/ (AiComplaintAssistantService, AiComplaintSubmissionService, HomeHubAiService, UtilityMeterAiService, GeminiLlmClient, AiChatRateLimiter)
    │   │   └── integrations/ (GoogleSheetsSyncService, GoogleSheetsMappingService, GoogleSheetsApiClient, GoogleSheetsExportService, GoogleSheetsImportService, GoogleSheetsConflictService, GoogleSheetsPollingService, GoogleSheetsSyncEventListener, SyncChangeEvent)
    │   └── exception/                          # GlobalExceptionHandler, BusinessException, ConflictException, ForbiddenException, UnauthorizedException, ResourceNotFoundException, TooManyRequestsException
    ├── main/resources/
    │   ├── application.yml                     # Cấu hình chung + default local
    │   ├── application-prod.yml                # Override profile production
    │   ├── application-render.yml              # Override profile Render + Managed Postgres
    │   └── db/migration/
    │       ├── postgresql/V1__..V8__.sql       # 8 migration cho PostgreSQL
    │       └── mysql/V1__..V8__.sql            # 8 migration cho MySQL/MariaDB
    └── test/java/com/buildingcare/             # 14 test class (~74 test hiệu lực + 1 live Google Sheets test skipped)
```

---

## 3. Cấu trúc Frontend (`/home/bear/Projects/HomeHub/frontend/`)

```text
frontend/
├── package.json                 # Dependencies React 18, Vite 7, Capacitor 8, Tailwind, Playwright, @stomp/stompjs
├── capacitor.config.json        # appId: com.homehub.buildingcare, appName: HomeHub, webDir: dist, plugins config
├── vite.config.js               # Proxy /api & /uploads -> localhost:8080 khi dev
├── playwright.config.mjs        # Cấu hình E2E Playwright
├── .env.development / .env.production / .env.example
├── index.html & src/index.css   # Ocean Design System CSS tokens, safe-area utilities, keyboard responsive helpers
├── public/                      # favicon.svg, logo-homehub.svg, manifest.webmanifest (PWA), sw.js, img/QR.jpg
├── src/
│   ├── main.jsx                 # Khởi động React + bọc ErrorBoundary
│   ├── app.jsx                  # Định tuyến toàn bộ vai trò, DeepLinkListener, ToastProvider, AuthProvider
│   ├── constants/               # demo-accounts.js
│   ├── contexts/                # auth-context.jsx (JWT RAM, bootstrap refresh, logout sync), toast-context.jsx
│   ├── hooks/                   # use-debounce.js (350ms)
│   ├── layouts/                 # portal-layout.jsx (Sidebar Desktop + Drawer Mobile + NativeBottomNav + FloatingChatWidget)
│   ├── routes/                  # protected-route.jsx, public-only-route.jsx
│   ├── schemas/                 # forms.js (11 schema Zod: login, register, reset, changePassword, floor, apartment, resident, vehicle, complaint, feeType)
│   ├── services/
│   │   ├── api.js               # Axios instance, normalizeApiBaseUrl, 401 refresh queue, buildChatWebSocketUrl
│   │   ├── endpoints.js         # 18 nhóm API client (unwrap ApiResponse, blob downloads)
│   │   └── chat-socket.js       # ChatSocketManager (STOMP client + beforeConnect JWT refresh + auto-reconnect)
│   ├── platform/                # Tầng đa nền tảng Web + Android Capacitor
│   │   ├── index.js, runtime.js
│   │   ├── secure-storage.js    # Keystore (Android) vs Cookie hint (Web)
│   │   ├── file-adapter.js      # HomeHubDocument.openDocument / Share (Android) vs window.open / download (Web)
│   │   ├── media-adapter.js     # Capacitor Camera (Android) vs <input file> (Web)
│   │   ├── notification-adapter.js # LocalNotifications + Push (nếu có google-services.json) vs Browser Notification
│   │   ├── lifecycle-adapter.js # Nút Back Android, Keyboard CSS vars, Network events, StatusBar, Deep Link, SW web
│   │   └── navigation-tabs.js   # 4 tab chính theo vai trò cho thanh điều hướng đáy Mobile
│   ├── components/              # UI primitives (ui.jsx), data-table.jsx, modal.jsx, file-upload.jsx, invoice-print-preview.jsx, qr-code-svg.jsx, error-boundary.jsx, network-status-banner.jsx
│   │   ├── auth/                # AuthLayout, AuthInput, AuthButton, minh họa Login/Register
│   │   ├── ai/                  # ComplaintAiAssistantPanel
│   │   ├── ai-complaint/        # ChatMessageList, ComplaintDraftCard
│   │   ├── chat/                # FloatingChatWidget, chat-attachment-preview.jsx, chat-modals.jsx
│   │   ├── navigation/          # NativeBottomNav
│   │   └── utility/             # utility-constants.js, UtilityAiScanModal, UtilityPeriodModal, UtilityTariffPanel, UtilityReportPanel
│   ├── utils/                   # formatters.js, swal.js, ai-complaint-helpers.js, chat-helpers.js, qr-encoder.js
│   └── pages/
│       ├── auth/                # LoginPage, RegisterPage, ForgotPasswordPage, ResetPasswordPage
│       ├── admin/               # AdminDashboardPage, FloorsPage, ApartmentsPage, ResidentsPage, ResidencyRequestsPage, VehiclesPage, ComplaintsListPage, TechniciansPage, MaintenancePage, FeesPage, InvoicesPage, ContractsPage, PaymentsPage, AnnouncementsPage, UsersPage, SettingsLogsPage, GoogleSheetsPage
│       ├── accountant/          # AccountantDashboardPage
│       ├── technician/          # TechnicianDashboardPage, TechnicianTasksPage, TechnicianUtilityPage
│       ├── resident/            # ResidentDashboardPage, ResidentApartmentPage, ResidentUtilityPage, CreateComplaintPage, AiComplaintAssistantPage, ResidentNotificationsPage
│       └── shared/              # UtilityReadingsPage, ComplaintDetailPage, DocumentsPage, ReportsPage, HomeHubAiAssistantPage, ProfilePage
├── tests/                       # 6 file unit test (24/24 test cases PASS)
└── e2e/                         # 7 Playwright spec + run-e2e.mjs (16/16 test cases PASS)
```

---

## 4. Cấu trúc Android Project (`frontend/android/`) & Scripts

```text
frontend/android/
├── build.gradle & variables.gradle       # AGP 8.13.0, Google Services 4.4.4 (có điều kiện), compileSdk/targetSdk 36, minSdk 24
├── gradle.properties & settings.gradle
├── keystore.properties.example           # Mẫu cấu hình khóa ký Release AAB/APK
└── app/
    ├── build.gradle                      # applicationId "com.homehub.buildingcare", versionCode 1, versionName "1.0.0"
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml       # allowBackup=false, usesCleartextTraffic=false, Deep Link scheme, FileProvider, Permissions
        │   ├── java/com/homehub/buildingcare/
        │   │   ├── MainActivity.java             # Đăng ký HomeHubDocumentPlugin, edge-to-edge WindowInsets, Status/NavBar
        │   │   └── HomeHubDocumentPlugin.java    # Plugin mở file PDF/ảnh qua Intent.ACTION_VIEW & kiểm tra cấu hình Push
        │   └── res/
        │       ├── values/strings.xml & styles.xml & colors.xml
        │       ├── xml/file_paths.xml            # Cho phép FileProvider chia sẻ thư mục cache & files
        │       └── mipmap-*/ & drawable/         # App icons & Splash screen
        └── debug/
            ├── AndroidManifest.xml & res/xml/network_security_config.xml  # Cho phép HTTP dev tới 10.0.2.2, localhost

scripts/
├── build-android.sh             # Script hợp nhất build Vite prod -> cap sync android -> ./gradlew assembleDebug / bundleRelease
└── build-ios-testflight.sh      # (Ngoài phạm vi chính thức Web + Android)
```
