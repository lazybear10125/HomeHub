# 01. TỔNG QUAN DỰ ÁN HOMEHUB (BUILDINGCARE)

## 1. Thông tin định danh hệ thống

- **Tên thương mại / giao diện:** HomeHub (BuildingCare)
- **Định danh gói Backend:** `com.buildingcare` (`buildingcare-backend`, Java 21, Spring Boot `3.5.15`)
- **Định danh ứng dụng Mobile (Capacitor):** `com.homehub.buildingcare` (`HomeHub`, version `1.0.0`, `versionCode = 1`)
- **Phạm vi phát hành chính thức:**
  - **Web Application** (React 18 + Vite + Tailwind CSS + PWA)
  - **Android Application** (Capacitor 8 đóng gói Web bundle + Native Android Plugin)
  - *Ghi chú phạm vi:* Mã nguồn có chứa dự án khung iOS (`frontend/ios/`) nhưng **không** nằm trong phạm vi build/phát hành chính thức.

---

## 2. Bài toán thực tế & mục tiêu xây dựng

### 2.1. Bài toán thực tế tại khu chung cư
Trong vận hành một tòa nhà/khu chung cư vừa và nhỏ ở Việt Nam, Ban Quản Lý (BQL), Kế toán, Kỹ thuật viên và Cư dân thường gặp các vấn đề:
1. **Phân mảnh dữ liệu cư trú & sở hữu:** Theo dõi căn hộ trống/đang ở/bảo trì, đồng sở hữu nhiều người theo tỷ lệ phần trăm, người thuê gia hạn hợp đồng, khách ở ghép, và lịch sử ra/vào thường rời rạc trên Excel rời.
2. **Minh bạch hóa xác thực cư trú & hợp đồng:** Việc đăng ký cư dân mới thiếu luồng nộp hồ sơ trực tuyến, thiếu kiểm duyệt giấy tờ (CCCD, sổ hồng, hợp đồng thuê), hoặc đăng ký trực tiếp tại quầy không đồng bộ thành tài khoản đăng nhập.
3. **Tính phí, chốt chỉ số điện nước & thu hộ:** Nhập chỉ số công tơ thủ công dễ sai sót/âm chỉ số; tính giá bậc thang phức tạp; xuất hóa đơn hàng loạt chậm; đối soát chứng từ chuyển khoản và phát hành phiếu thu/PDF/PNG thiếu tự động hóa.
4. **Tiếp nhận & giám sát xử lý sự cố (SLA):** Cư dân phản ánh qua Zalo/giấy tờ không theo dõi được tiến độ; kỹ thuật viên nhận việc/trả việc/báo hoàn thành và chụp ảnh trước–sau chưa khép kín; BQL khó thống kê SLA quá hạn.
5. **Giao tiếp nội bộ & tra cứu thông tin:** Thông báo giấy/Zalo dễ trôi tin; thiếu kênh chat nội bộ có phân quyền theo tầng/tòa nhà/căn hộ/nhóm riêng; cư dân và nhân sự tốn thời gian hỏi đáp quy định, công nợ.
6. **Nhu cầu đồng bộ bảng tính cho BQL/Kế toán:** Nhân sự vận hành quen xem/sửa dữ liệu trên Google Sheets song song với hệ thống Web/App.

### 2.2. Mục tiêu xây dựng HomeHub
- Số hóa toàn bộ chu trình quản lý vận hành chung cư trên **một nền tảng thống nhất** dùng được trên trình duyệt (Desktop/Tablet/Mobile) và ứng dụng **Android**.
- Thiết lập cơ chế **phân quyền chặt chẽ theo vai trò (RBAC)** kết hợp **kiểm tra quyền sở hữu dữ liệu (IDOR protection)** ở tầng Service.
- Ứng dụng **AI (Google Gemini)** hỗ trợ thiết thực 3 khâu: (1) trợ lý soạn phản ánh cho cư dân & phân tích gợi ý xử lý cho nhân sự, (2) đọc chỉ số đồng hồ điện/nước bằng AI Vision OCR kèm phát hiện bất thường, và (3) trợ lý hỏi đáp ngữ cảnh theo đúng quyền dữ liệu người dùng.
- Hỗ trợ **đồng bộ hai chiều với Google Sheets** có cơ chế hàng đợi retry và phát hiện xung đột dữ liệu.

---

## 3. Phạm vi hệ thống & quy mô quản lý chung cư

### 3.1. Phạm vi quản lý một cụm chung cư / đa tòa nhà
Mặc dù ngữ cảnh vận hành điển hình hướng tới **một ban quản lý chung cư**, kiến trúc dữ liệu thực tế cho phép quản lý **nhiều tòa nhà (`buildings`) trong cùng một hệ thống** (`Building` có mã duy nhất `code` từ 1–10 ký tự, nối tới `Floor`, `Apartment`, `BuildingAsset`, `ChatRoom`):
- Trong dữ liệu demo (`DemoDataSeeder`), hệ thống khởi tạo 1 tòa (`Tòa A`, mã `A`), 12 tầng (`Tầng 1`..`Tầng 12`), mỗi tầng 5 căn hộ = **60 căn hộ** (`A0101`..`A1205`), 29 tài khoản người dùng (5 nhân sự + 24 tài khoản cư dân + 12 hồ sơ người thân không đăng nhập).
- Quy tắc sinh mã căn hộ chuẩn hóa trong `BuildingService`: ưu tiên `apartmentCode` tùy chỉnh nếu cung cấp; nếu không có sẽ tự sinh `<BuildingCode><FloorNumber 2 chữ số><ApartmentNumber 2 chữ số>` (ví dụ tòa `A`, tầng `5`, căn `1` → `A0501`).
- Hỗ trợ soft-delete cho căn hộ (`deleted_at`) kèm partial unique index trên PostgreSQL (`WHERE deleted_at IS NULL`) để tái sử dụng vị trí căn hộ đã xóa mềm mà không xung đột khóa duy nhất.

### 3.2. Các nhóm nghiệp vụ nằm trong phạm vi code hiện tại
1. Xác thực, phân quyền, quản lý tài khoản & nhật ký hệ thống (`ActivityLog`, `SystemSetting`).
2. Quản lý hạ tầng tòa nhà, tầng, căn hộ, cư dân, lịch sử cư trú, đồng sở hữu & phương tiện (`Vehicle`).
3. Xác thực cư trú trực tuyến/trực tiếp (`ResidencyRequest`, `ResidencyDocument`) & lời mời thành viên (`ResidentInvitation`).
4. Quản lý hợp đồng mua bán / thuê / dịch vụ căn hộ (`ApartmentContract`, `ContractHistory`), cảnh báo hết hạn & khóa cư trú tự động.
5. Quản lý biểu phí (`FeeType`), kỳ ghi chỉ số điện/nước (`UtilityBillingPeriod`), biểu giá bậc thang/đồng giá (`UtilityTariff`, `UtilityTariffTier`), đọc chỉ số công tơ + AI Vision OCR (`UtilityMeterReading`), phát hành hóa đơn hàng loạt (`Invoice`, `InvoiceItem`), thanh toán & chứng từ (`Payment`, `PaymentAccount`), xuất hóa đơn PDF/PNG/CSV/XLSX và phiếu thu PDF.
6. Phản ánh cư dân, phân công kỹ thuật viên, SLA, đánh giá sao, bình luận, ảnh trước/sau (`Complaint*`) + Trợ lý AI tạo phản ánh.
7. Quản lý tài sản tòa nhà, lịch bảo trì định kỳ và nhật ký bảo trì (`BuildingAsset`, `MaintenanceSchedule`, `MaintenanceLog`), kèm mã QR định danh tài sản.
8. Thông báo hệ thống (`Notification`), bảng tin chung cư (`Announcement`) và tài liệu/nội quy (`BuildingDocument`).
9. Chat thời gian thực qua WebSocket STOMP + REST (`ChatRoom` tự động theo tòa/tầng/căn hộ/cư dân, chat 1-1, nhóm tùy biến, chặn người dùng, kiểm duyệt tin nhắn).
10. Trợ lý AI tổng quát HomeHub (`HomeHubAiController`) & Phân tích phản ánh cho nhân viên.
11. Đồng bộ Google Sheets 2 chiều trên **20 module dữ liệu** (`GoogleSheetsMappingService`).

---

## 4. Đối tượng sử dụng (5 vai trò chính thức)

| Vai trò (`RoleCode`) | Mô tả nghiệp vụ | Giao diện & thiết bị chính |
|---|---|---|
| `ADMIN` | Quản trị viên tối cao: toàn quyền cấu hình hệ thống, quản lý tài khoản/vai trò, cài đặt hệ thống, nhật ký hoạt động, kiểm duyệt chat và vận hành mọi phân hệ nghiệp vụ (trừ trang tạo phản ánh riêng của cư dân). | Web Desktop / Android |
| `MANAGER` | Ban quản lý (BQL): quản lý tòa nhà, tầng, căn hộ, cư dân, duyệt yêu cầu cư trú, duyệt hợp đồng, phương tiện, xử lý/phân công phản ánh, tài sản bảo trì, tài liệu, thông báo, xem công nợ/chỉ số điện nước. *(Không được tạo/sửa `FeeType` ở API Backend & Frontend).* | Web Desktop / Android |
| `ACCOUNTANT` | Kế toán tòa nhà: quản lý loại phí (`FeeType`), thiết lập biểu giá/kỳ ghi & duyệt chỉ số điện nước, phát hành hóa đơn đơn lẻ/hàng loạt, xác nhận/từ chối giao dịch thanh toán, quản lý tài khoản ngân hàng nhận tiền, xuất báo cáo CSV/XLSX/PDF/PNG. | Web Desktop |
| `TECHNICIAN` | Nhân viên kỹ thuật: nhận/từ chối/trả lại nhiệm vụ phản ánh được giao, cập nhật trạng thái xử lý & ảnh sau sửa, ghi chỉ số công tơ điện/nước (thủ công hoặc AI OCR) cho kỳ được giao, thực hiện & ghi nhận bảo trì tài sản. | Web Mobile / Android |
| `RESIDENT` | Cư dân (chủ hộ hoặc thành viên/người thuê): gửi hồ sơ xác thực cư trú & giấy tờ, mời thành viên mới, xem hợp đồng của mình, đăng ký/hủy phương tiện, xem chỉ số điện nước cá nhân, xem hóa đơn & gửi chứng từ thanh toán chuyển khoản, gửi phản ánh (thủ công hoặc AI), đánh giá xử lý, đọc thông báo/tài liệu, chat & hỏi Trợ lý AI. | Web Mobile / Android |

---

## 5. Công nghệ sử dụng (Kiểm chứng từ file cấu hình)

### 5.1. Backend (`backend/pom.xml`)
- **Ngôn ngữ & Framework:** Java 21, Spring Boot `3.5.15` (Web, Data JPA, Security, Validation, WebSocket STOMP, Mail, Scheduling)
- **Bảo mật & Token:** `io.jsonwebtoken:jjwt-*` `0.12.6` (HS256/HS384/HS512 tùy độ dài secret), BCryptPasswordEncoder
- **CSDL & Migration:** PostgreSQL Driver (`runtime`), MySQL Connector/J (`runtime`), MariaDB Driver (`runtime`), H2 (`test`), Flyway (`flyway-core`, `flyway-database-postgresql`, `flyway-mysql` — lưu ý cấu hình mặc định `flyway.enabled` phụ thuộc env `FLYWAY_ENABLED`, production/render dùng `ddl-auto: update` kết hợp `PostgresSchemaHardener`)
- **Tài liệu API & Báo cáo:** `springdoc-openapi-starter-webmvc-ui` `2.8.8`, Apache POI `poi-ooxml` `5.4.1`, OpenPDF (`com.github.librepdf:openpdf`) `2.0.3`, Apache PDFBox `3.0.4` (render hóa đơn PDF sang ảnh PNG)
- **Tích hợp ngoài:** Google Sheets API v4 (`google-api-services-sheets:v4-rev20241210-2.0.0`, `google-auth-library-oauth2-http:1.30.1`), Gemini REST API (`RestClient`), Cloudinary HTTPS upload (`RestClient`)

### 5.2. Frontend & Mobile (`frontend/package.json`, `frontend/android/app/build.gradle`)
- **UI & Build:** React `18.3.1`, React Router DOM `6.30.1`, Vite `7.3.8`, Tailwind CSS `3.4.19`, Lucide React `0.577.0`, Recharts `3.8.1`, SweetAlert2 `11.26.24`
- **Form & Validation:** React Hook Form `7.71.2`, `@hookform/resolvers` `5.2.2`, Zod `4.3.6`
- **Giao tiếp mạng & Realtime:** Axios `1.13.6`, `@stomp/stompjs` `7.3.0`
- **Capacitor Android Runtime:** `@capacitor/core` & `@capacitor/android` `8.2.0`, `@capacitor/app` `8.0.1`, `@capacitor/camera` `8.0.2`, `@capacitor/filesystem` `8.1.2`, `@capacitor/keyboard` `8.0.1`, `@capacitor/local-notifications` `8.0.2`, `@capacitor/network` `8.0.1`, `@capacitor/preferences` `8.0.1`, `@capacitor/push-notifications` `8.0.3`, `@capacitor/share` `8.0.1`, `@capacitor/splash-screen` `8.0.1`, `@capacitor/status-bar` `8.0.1`, `@aparajita/capacitor-secure-storage` `8.0.2`
- **Android Native:** Android Gradle Plugin `8.13.0`, `minSdkVersion 24` (Android 7.0), `compileSdkVersion 36`, `targetSdkVersion 36`, custom plugin `HomeHubDocumentPlugin.java`
- **Kiểm thử:** Node Test Runner (`node --test`), Playwright `1.58.2` (`@playwright/test`)

---

## 6. Kiến trúc thực tế vs Kiến trúc dự kiến (Theo tài liệu cũ)

| Khía cạnh | Kiến trúc dự kiến (Tài liệu cũ `ARCHITECTURE.md` / `DATABASE.md`) | Kiến trúc thực tế trong mã nguồn hiện tại |
|---|---|---|
| **Hệ quản trị CSDL** | MySQL 8.0 / MariaDB đơn thuần (`apartment_management.sql` 32 bảng) | Hỗ trợ đa dialect: **PostgreSQL** trên Production (`render.yaml`, `application-render.yml`) + **MySQL 8.0** qua Docker Compose (`docker-compose.yml`) + **H2** khi chạy JUnit test. Số bảng thực tế: **55 bảng**. |
| **Mô hình Schema Migration** | Quản lý tay bằng file SQL rời trong `database/migrations/` | Có đủ bộ Flyway `V1`–`V8` riêng cho `postgresql/` và `mysql/`, đồng thời `render.yaml` chạy `JPA_DDL_AUTO=update` + `FLYWAY_ENABLED` mặc định `false` và lớp `PostgresSchemaHardener` chạy khi khởi động để gia cố partial index / constraint. |
| **Kênh truy cập Client** | Web App SPA trên trình duyệt (Responsive) | **Đa nền tảng (Web + PWA + Android Capacitor)** dùng chung một React codebase thông qua tầng adapter `src/platform/*`. Refresh token lưu `HttpOnly` cookie trên Web, còn trên Android lưu ở Keystore thông qua `SecureStorage` và truyền qua body/header `X-Client-Platform: android`. |
| **Giao tiếp thời gian thực** | Chưa có hoặc chỉ thông báo polling | **STOMP over WebSocket (`/ws-chat`)** cho chat đa phòng theo thời gian thực + fallback REST; thông báo vẫn dùng cơ chế lưu bảng `notifications` và polling 30s (`unread-count`) + Capacitor Local Notifications. |
| **Lưu trữ tệp tin** | Lưu thư mục cục bộ `uploads/` | Hỗ trợ linh hoạt `StorageProvider`: lưu cục bộ hai vùng (`uploads/` công khai cho ảnh sự cố/công tơ và `private-uploads/` có kiểm soát quyền cho hợp đồng, giấy tờ cư trú, tài liệu, file chat) **hoặc** `Cloudinary` khi cấu hình biến môi trường. |
| **Tích hợp AI & Đồng bộ** | Chỉ dự kiến trợ lý phản ánh (và từng định hoãn OCR đồng hồ ở P3) | Đã triển khai **3 cụm AI Gemini** (Soạn phản ánh, Đọc công tơ Vision OCR, Trợ lý Hỏi-Đáp & Phân tích phản ánh) và **Google Sheets 2 chiều** trên 20 module với hàng đợi `google_sheets_sync_queue`. |
