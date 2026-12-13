# HomeHub – Unified Multi-Platform Architecture (Web · Android · iOS)

HomeHub sử dụng kiến trúc **Unified Multi-Platform** dựa trên **React 18 + Vite + Capacitor 8**, kết nối đồng thời cả 3 nền tảng (**Web Vercel**, **Android APK/AAB**, **iOS IPA/TestFlight**) vào cùng **một hệ thống Backend Spring Boot (Render)** và **một cơ sở dữ liệu PostgreSQL**.

---

## 1. Kiến trúc tổng thể

```text
┌─────────────────────────────────────────────────────────────────────────┐
│                    SHARED REACT + VITE CODEBASE (frontend/)             │
│   Pages · Roles · AuthContext · HomeHub Chat · Gemini AI · Invoices     │
├─────────────────────────────────────────────────────────────────────────┤
│                    UNIFIED PLATFORM ADAPTER (src/platform/)             │
│  runtime.js · secure-storage.js · media-adapter.js · notification · app │
└───────────┬─────────────────────────────┬───────────────────────────────┘
            │                             │
     [Web Browser]                 [Capacitor 8 Bridge]
   - Sidebar Layout              - Native Bottom Navigation + Safe Area
   - HttpOnly Refresh Cookie     - Keychain (iOS) / Keystore (Android)
   - Browser File/Camera API     - @capacitor/camera + Permission Guard
   - Web Notification + SW       - @capacitor/push & local-notifications
            │                             │
            └──────────────┬──────────────┘
                           ▼
        HTTPS REST (/api/*) + Secure STOMP WebSocket (wss://.../ws-chat)
                           ▼
┌─────────────────────────────────────────────────────────────────────────┐
│             SPRING BOOT 3.5 BACKEND (Render) + POSTGRESQL               │
│  JWT Auth · Role RBAC · Realtime Chat · Gemini AI · Google Sheets Sync  │
└─────────────────────────────────────────────────────────────────────────┘
```

---

## 2. Cấu hình môi trường (Development vs Production)

- **Development** (`frontend/.env.development`):
  - Web Dev: `VITE_API_BASE_URL=http://localhost:8080/api`
  - Android Emulator Dev: `VITE_NATIVE_DEV_API_BASE_URL=http://10.0.2.2:8080/api`
- **Production** (`frontend/.env.production`):
  - Cả 3 nền tảng dùng `VITE_API_BASE_URL=https://buildingcare-backend.onrender.com/api` và WebSocket `wss://buildingcare-backend.onrender.com/ws-chat`.
  - `normalizeApiBaseUrl()` tự động chặn mọi cấu hình trỏ nhầm về `localhost` hoặc `/api` trên bản phát hành (kể cả khi WebView của Capacitor chạy ở origin `https://localhost` hoặc `capacitor://localhost`).
- **Bảo mật khóa bí mật**:
  - **Không lưu** `GEMINI_API_KEY`, `GOOGLE_SERVICE_ACCOUNT_JSON` hay bất kỳ khóa bí mật nào ở Frontend. Toàn bộ tính năng Gemini AI và Google Sheets gọi qua Backend Spring Boot đã xác thực JWT.

---

## 3. Xác thực & Bảo mật đa nền tảng

| Cơ chế | Web (Vercel) | Android & iOS (Capacitor Native) |
| :--- | :--- | :--- |
| **Access Token (JWT)** | Lưu trong RAM (`inMemoryAccessToken`) | Lưu trong RAM (`inMemoryAccessToken`) |
| **Refresh Token** | `HttpOnly; Secure; SameSite` Cookie | **Secure Storage** (Android Keystore / iOS Keychain) |
| **Lưu token ở `localStorage`** | **Không** (chỉ lưu cờ `bc_has_session=1`) | **Tuyệt đối không** (tự động xóa sạch khóa nhạy cảm) |
| **CORS & Origin** | `https://frontend-tiktok-ui.vercel.app`, `https://home-hub-tiktok-ui.vercel.app` | `https://localhost` (Android), `capacitor://localhost` (iOS) |
| **Truyền tải** | HTTPS + WSS (`cleartext` bị tắt ở bản Release) | `usesCleartextTraffic="false"` & `NSAllowsArbitraryLoads=false` |

---

## 4. Hướng dẫn Build cho từng nền tảng

### 4.1. Build Web (Vercel)
```bash
cd frontend
npm ci
npm run build:web
```
Cấu hình `vercel.json` ở thư mục gốc được giữ nguyên 100%, không ảnh hưởng bản Web đang chạy.

### 4.2. Build Android (APK Debug & Release APK/AAB)
1. **Build APK Debug để cài thử nghiệm**:
   ```bash
   ./scripts/build-android.sh debug
   # Hoặc từ thư mục frontend/:
   npm run android:debug
   # Kết quả: frontend/android/app/build/outputs/apk/debug/app-debug.apk
   ```
2. **Chuẩn bị & Build Release APK / Google Play AAB**:
   - Sao chép `frontend/android/keystore.properties.example` thành `frontend/android/keystore.properties` (đã được `.gitignore` chặn đẩy lên GitHub) hoặc truyền biến môi trường `ANDROID_KEYSTORE_PATH`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`.
   - Chạy:
     ```bash
     ./scripts/build-android.sh release
     ```
   - Kết quả:
     - APK Release: `frontend/android/app/build/outputs/apk/release/`
     - AAB Google Play: `frontend/android/app/build/outputs/bundle/release/app-release.aab`

### 4.3. Build iOS (IPA & TestFlight trên macOS + Xcode 16+)
Project iOS tại `frontend/ios/App/App.xcodeproj` đã tích hợp sẵn **Swift Package Manager (`Package.swift`)** cho toàn bộ 10 plugin Capacitor và khai báo đầy đủ quyền tiếng Việt trong `Info.plist` (`NSCameraUsageDescription`, `NSPhotoLibraryUsageDescription`, `ITSAppUsesNonExemptEncryption=false`, `UIBackgroundModes=remote-notification`).

1. Mở trong Xcode để cấu hình **Signing Team** (`Bundle Identifier: com.homehub.buildingcare`) và Push Notifications capability:
   ```bash
   cd frontend
   npm run build:mobile
   npx cap open ios
   ```
2. Hoặc xuất trực tiếp file `.ipa` cho TestFlight bằng script:
   ```bash
   ./scripts/build-ios-testflight.sh
   ```
