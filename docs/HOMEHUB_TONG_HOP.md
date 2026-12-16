<!-- SOURCE: docs/system-analysis-design/00-README.md -->

# HOMEHUB (BUILDINGCARE) – BỘ TÀI LIỆU PHÂN TÍCH & THIẾT KẾ HỆ THỐNG TOÀN DIỆN

> **Phiên bản tài liệu:** Khớp 100% với mã nguồn hiện tại của dự án HomeHub tại `/home/bear/Projects/HomeHub`  
> **Phạm vi phát hành chính thức:** Web Application (React + Vite) & Android Application (Capacitor) + Backend REST/WebSocket (Spring Boot) + PostgreSQL / MySQL  
> **Bản chất tài liệu:** Tài liệu tổng hợp phân tích & thiết kế hệ thống từ **code thực tế** — phân tách rõ giữa phần *đã triển khai & kiểm chứng*, *đã triển khai nhưng phụ thuộc dịch vụ ngoài*, *đang nối dây một phần*, và *tài liệu cũ bị lệch so với code*.

---

## 1. Mục đích bộ tài liệu

Bộ tài liệu này được biên soạn nhằm phục vụ:

1. **Lưu trữ tri thức kỹ thuật và quyết định thiết kế** của toàn bộ hệ thống quản lý chung cư HomeHub (BuildingCare).
2. **Tài liệu tham khảo chuẩn xác cho bảo trì & phát triển tiếp**, dựa trực tiếp trên 55 JPA Entity, 37 Enum, 21 Controller, 54 Repository, 8 Flyway migration (PostgreSQL & MySQL) và toàn bộ Frontend React/Capacitor Android.
3. **Phục vụ báo cáo đồ án tốt nghiệp & thẩm định hệ thống thông tin**, đầy đủ phân tích yêu cầu (FR/NFR), quy tắc nghiệp vụ (BR), ma trận phân quyền RBAC + IDOR, đặc tả Use Case và thiết kế CSDL.
4. **Cơ sở dựng sơ đồ UML trực tiếp trên StarUML**, cung cấp đầy đủ 9 nhóm sơ đồ UML kèm hướng dẫn từng phần tử, thuộc tính, kiểu dữ liệu, phương thức, quan hệ, cardinality và trình tự vẽ.

---

## 2. Chỉ mục tài liệu

### Phần A – Phân tích nghiệp vụ & yêu cầu hệ thống

| STT | File | Nội dung chính |
|---|---|---|
| 00 | [00-README.md](./00-README.md) | Mục lục tổng, quy ước đọc tài liệu, phân loại mức độ kiểm chứng và đối chiếu sai lệch so với tài liệu cũ |
| 01 | [01-project-overview.md](./01-project-overview.md) | Tổng quan hệ thống, bài toán thực tế, đối tượng sử dụng, phạm vi 1 chung cư, công nghệ & kiến trúc thực tế vs dự kiến |
| 02 | [02-requirements-specification.md](./02-requirements-specification.md) | Yêu cầu chức năng (`FR-001`..`FR-076` theo 5 vai trò) & yêu cầu phi chức năng (bảo mật, hiệu năng, responsive, Android, backup) |
| 03 | [03-business-rules.md](./03-business-rules.md) | Hệ thống quy tắc nghiệp vụ (`BR-001`..`BR-095`) trên 14 nhóm nghiệp vụ cốt lõi |
| 04 | [04-actors-and-permissions.md](./04-actors-and-permissions.md) | Tác nhân, vai trò (`ADMIN`, `MANAGER`, `ACCOUNTANT`, `TECHNICIAN`, `RESIDENT`), ma trận quyền chi tiết & kiểm soát sở hữu dữ liệu (IDOR) |
| 05 | [05-use-case-specification.md](./05-use-case-specification.md) | Đặc tả chi tiết các Use Case trọng tâm (Actor, Precondition, Main Flow, Alternative Flow, Exception Flow, Postcondition) |
| 06 | [06-module-analysis.md](./06-module-analysis.md) | Phân tích sâu **22 module nghiệp vụ & hạ tầng độc lập** (12 mục chuẩn cho mỗi module, không gộp module) |

### Phần B – Thiết kế kiến trúc, CSDL, API & Tích hợp

| STT | File | Nội dung chính |
|---|---|---|
| 07 | [07-system-architecture.md](./07-system-architecture.md) | Kiến trúc tổng thể 3 tầng + lớp nền tảng đa thiết bị (Web/Android Capacitor), WebSocket STOMP, tầng Service/Security/Event |
| 08 | [08-database-design.md](./08-database-design.md) | Thiết kế CSDL vật lý đầy đủ **55 bảng**, cột, kiểu dữ liệu, PK/FK/UK/Index, cascade, đối chiếu JPA Entity vs DB & lịch sử Flyway `V1`–`V8` |
| 09 | [09-api-documentation.md](./09-api-documentation.md) | Đặc tả toàn bộ REST API từ **20 REST Controller** + **STOMP WebSocket (`ChatWebSocketController`)**, DTO, validation `@Valid`/Zod, mã lỗi HTTP |
| 10 | [10-source-code-structure.md](./10-source-code-structure.md) | Sơ đồ cấu trúc & trách nhiệm chi tiết từng thư mục, từng file quan trọng của Backend, Frontend, Android, DB/Migration, Scripts, Config |
| 11 | [11-integrations.md](./11-integrations.md) | Phân tích 8 luồng tích hợp: REST/HTTPS, JWT/Cookie/SecureStorage, STOMP Chat, Gemini AI (3 luồng), Google Sheets 2 chiều, File/Cloudinary, Thông báo, Capacitor Android |
| 12 | [12-deployment-design.md](./12-deployment-design.md) | Kiến trúc & cấu hình triển khai Local Dev, Docker Compose, Vercel (Web), Render + Managed PostgreSQL (Production) và Android APK/AAB |
| 13 | [13-system-limitations.md](./13-system-limitations.md) | Hạn chế kỹ thuật, API/chức năng nối dây một phần, điểm chưa xác minh thực tế ngoài Internet, sai lệch với tài liệu cũ & giả định thiết kế |

### Phần C – Bộ sơ đồ UML & Hướng dẫn vẽ chi tiết trên StarUML (`uml/`)

| STT | File | Loại sơ đồ UML & Phạm vi |
|---|---|---|
| U1 | [uml/01-use-case-diagrams.md](./uml/01-use-case-diagrams.md) | Use Case tổng thể + 5 sơ đồ Use Case riêng theo từng vai trò (`<<include>>`, `<<extend>>`, Generalization) |
| U2 | [uml/02-activity-diagrams.md](./uml/02-activity-diagrams.md) | 13 Activity Diagram kèm Swimlane, nhánh điều kiện Decision/Merge, Fork/Join và Final Node |
| U3 | [uml/03-sequence-diagrams.md](./uml/03-sequence-diagrams.md) | 11 Sequence Diagram chi tiết từ UI → Controller → Service → Repository → DB / External Service |
| U4 | [uml/04-class-diagrams.md](./uml/04-class-diagrams.md) | Class Diagram đầy đủ **55 Entity + 37 Enum** chia theo Domain Package kèm Attributes, Visibility, Methods & Cardinality |
| U5 | [uml/05-component-diagram.md](./uml/05-component-diagram.md) | Component Diagram mô tả các thành phần Frontend, Platform Shell, Spring Boot Modules, External Services & Interface |
| U6 | [uml/06-deployment-diagram.md](./uml/06-deployment-diagram.md) | Deployment Diagram phân biệt môi trường Local Dev/Docker vs Production (Vercel + Render + Postgres + Android + External APIs) |
| U7 | [uml/07-state-machine-diagrams.md](./uml/07-state-machine-diagrams.md) | State Machine Diagram cho 12 đối tượng có vòng đời trạng thái thực tế (`Complaint`, `AssignmentStatus`, `Invoice`, `Payment`, `Contract`, v.v.) |
| U8 | [uml/08-package-diagram.md](./uml/08-package-diagram.md) | Package Diagram cho toàn bộ kiến trúc gói Backend, Frontend, Platform/Android & Integration kèm dependency |
| U9 | [uml/09-er-diagram.md](./uml/09-er-diagram.md) | ER Diagram toàn hệ thống (55 bảng chia theo nhóm miền), PK/FK, bản số `1-1 / 1-N / N-N` & đối chiếu Entity vs DB vật lý |

---

## 3. Quy ước trạng thái xác minh trong tài liệu

Để đảm bảo trung thực tuyệt đối theo nguyên tắc khảo sát mã nguồn:

| Ký hiệu | Trạng thái | Ý nghĩa |
|---|---|---|
| **[Đã triển khai & kiểm chứng]** | Implemented & Verified | Đã có đủ code Backend + Frontend (và/hoặc Android) và đã chạy pass trong bộ test cục bộ (`74/74` Maven test hiệu lực với H2/mock, `24/24` Frontend unit test, `16/16` Playwright E2E, Android debug APK build). |
| **[Đã triển khai – chưa kiểm chứng live]** | Implemented – Unverified Live | Logic, endpoint, config và test mock/stub đã tồn tại đầy đủ trong code nhưng chưa được kiểm chứng trực tiếp với dịch vụ Production thực tế trong phiên kiểm thử cục bộ (Render PostgreSQL live, Gemini API live, Google Sheets API live, Cloudinary live, SMTP live, FCM Firebase thực tế). |
| **[Nối dây một phần / Chưa có UI]** | Partially Wired / Backend-Only | Endpoint hoặc lớp xử lý có trong Backend (hoặc khai báo trong `endpoints.js`) nhưng chưa có trang/nút gọi trên UI, hoặc phụ thuộc tệp cấu hình ngoài chưa nạp (ví dụ `google-services.json`, keystore release). |
| **[Ngoài phạm vi chính thức]** | Out of Official Scope | Tồn tại tàn dư mã nguồn/cấu hình trong repo (ví dụ thư mục `frontend/ios/` và `scripts/build-ios-testflight.sh`), nhưng nằm ngoài phạm vi phát hành chính thức Web + Android. |

---

## 4. Tóm tắt sai lệch chính giữa bộ tài liệu cũ (`docs/*.md`) và code hiện tại

Các tài liệu cũ trong thư mục `docs/` (`DATABASE.md`, `API.md`, `ARCHITECTURE.md`, `PROGRESS.md`, `HOMEHUB_SYSTEM_AUDIT.md`, `HOMEHUB_PRODUCT_BACKLOG.md`) phản ánh trạng thái giai đoạn đầu (khoảng 26–32 bảng, 10 controller, Web-only). Khi đối chiếu trực tiếp với code hiện tại:

1. **CSDL đã tăng từ 32 bảng lên 55 bảng (`+23 bảng`)**: Bổ sung thêm các nhóm bảng:
   - Điện/nước & biểu giá bậc thang (`utility_billing_periods`, `utility_meter_readings`, `utility_tariffs`, `utility_tariff_tiers`, `utility_tariff_histories`)
   - Tài sản & bảo trì phòng ngừa (`building_assets`, `maintenance_schedules`, `maintenance_logs`)
   - Hợp đồng căn hộ (`apartment_contracts`, `contract_histories`)
   - Tài liệu tòa nhà (`building_documents`)
   - Chat thời gian thực (`chat_rooms`, `chat_members`, `chat_messages`, `chat_message_attachments`, `chat_message_reads`, `chat_pinned_messages`, `chat_user_blocks`)
   - Đồng bộ Google Sheets 2 chiều (`google_sheets_config`, `google_sheets_conflicts`, `google_sheets_entity_mappings`, `google_sheets_sync_logs`, `google_sheets_sync_queue`).
2. **Backend đã mở rộng lên 21 Controller (20 REST + 1 STOMP WebSocket)**: Tài liệu `API.md` cũ thiếu toàn bộ API của Utility Meter & Tariff, AI Vision Scan, Maintenance, Contract, Building Document, HomeHub AI Assistant, Chat REST/STOMP, Google Sheets Sync, Integration Health, Invoice PDF/PNG & Receipt PDF, Excel `.xlsx` Export.
3. **Kiến trúc đa nền tảng Web + Android Capacitor**: Đã triển khai tầng trừu tượng `frontend/src/platform/*`, plugin Android nội bộ `HomeHubDocumentPlugin.java`, PWA Service Worker (`sw.js`, `manifest.webmanifest`) và cấu hình CORS/cookie chuyên biệt cho Mobile WebView (`capacitor://localhost`, `https://localhost`).
4. **Hồ sơ cư dân khi tự đăng ký**: Tài liệu `PROGRESS.md` cũ ghi tài khoản `RESIDENT` tự đăng ký có `residentId = null`; code hiện tại trong `AuthService.register()` tự động tạo hoặc liên kết bản ghi `Resident` ngay lúc đăng ký nếu khớp số điện thoại/email hoặc tạo mới.
5. **Các điểm khắc phục bảo mật mới hơn `HOMEHUB_SYSTEM_AUDIT.md`**: `changePasswordSchema` đã áp dụng `STRONG_PASSWORD_REGEX`, `FeesPage` đã chặn nút sửa/tạo đối với `MANAGER`, `render.yaml` & `application-render.yml` mặc định tắt demo accounts & seeding trên production.

Chi tiết đầy đủ về các điểm còn tồn đọng và sai lệch xem tại [13-system-limitations.md](./13-system-limitations.md).

---

<!-- SOURCE: docs/system-analysis-design/01-project-overview.md -->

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

---

<!-- SOURCE: docs/system-analysis-design/02-requirements-specification.md -->

# 02. ĐẶC TẢ YÊU CẦU HỆ THỐNG (REQUIREMENTS SPECIFICATION)

Tất cả yêu cầu chức năng (`FR-XXX`) và phi chức năng dưới đây được trích xuất **trực tiếp từ mã nguồn thực tế** (Controller, Service, Frontend Pages, Capacitor Android Adapters).

---

## I. YÊU CẦU CHỨC NĂNG (FUNCTIONAL REQUIREMENTS)

> Quy ước viết tắt Actor: `GUEST` (chưa đăng nhập), `AUTH` (mọi user đã đăng nhập), `ADMIN`, `MANAGER`, `ACCOUNTANT`, `TECHNICIAN`, `RESIDENT`.

### Nhóm 1: Xác thực, Tài khoản & Hệ thống (`FR-001` – `FR-012`)

#### `FR-001` – Đăng nhập hệ thống
- **Mô tả:** Người dùng xác thực bằng `username` và `password` để nhận Access Token (JWT) và Refresh Token.
- **Actor:** `GUEST`
- **Điều kiện đầu vào:** `username` (không rỗng), `password` (không rỗng), header tùy chọn `X-Client-Platform` (`web` hoặc `android`/`ios`).
- **Luồng xử lý chính:**
  1. Client gửi `POST /api/auth/login` với `LoginRequest`.
  2. `AuthService` xác thực thông tin qua `AuthenticationManager` / `UserRepository` (`BCrypt`), kiểm tra `UserStatus != LOCKED`.
  3. Sinh Access JWT (hạn `jwt.access-expiration-ms`, mặc định 15 phút) và Refresh JWT (hạn `jwt.refresh-expiration-ms`, mặc định 7 ngày), lưu bản ghi `RefreshToken` vào DB.
  4. Trên Web: set `HttpOnly` cookie `bc_refresh_token` và bật cờ `bc_has_session=1` trên Frontend. Trên Android Native: trả `refreshToken` trong payload JSON để lưu vào `SecureStorage`.
- **Luồng thay thế:** Không có.
- **Điều kiện ngoại lệ:** Sai mật khẩu/không tồn tại (`401`); tài khoản `LOCKED` (`401`/`403`); thiếu trường validation (`400`).
- **Kết quả đầu ra:** `AuthResponse` chứa `accessToken`, `expiresIn`, `user` (id, username, fullName, roles, residentId), điều hướng tới trang chủ theo vai trò.
- **Quyền truy cập:** Public (`permitAll`).

#### `FR-002` – Tự đăng ký tài khoản Cư dân
- **Mô tả:** Khách tạo mới tài khoản mang vai trò mặc định `RESIDENT` và tự động liên kết hoặc tạo mới hồ sơ `Resident`.
- **Actor:** `GUEST`
- **Điều kiện đầu vào:** `username` (3–60 ký tự, tùy chọn trong `RegisterRequest`; nếu bỏ trống hệ thống tự xử lý/kiểm tra), `fullName` (2–120), `email` (hợp lệ), `phone` (chuẩn SĐT VN `(0|+84)...` ở FE), `password` (8–100 ký tự gồm chữ hoa, thường, số), `confirmPassword`, `acceptTerms=true` ở FE.
- **Luồng xử lý chính:** `RegisterRequest` → `AuthService.register()` kiểm tra trùng username/email/phone → mã hóa BCrypt → gán vai trò `RESIDENT` → tìm/tạo `Resident` đồng bộ → tạo `RefreshToken` & trả `AuthResponse`.
- **Luồng thay thế:** Nếu đã có `Resident` cùng SĐT/email chưa gắn `user_id`, hệ thống gắn `User` mới vào hồ sơ `Resident` đó.
- **Điều kiện ngoại lệ:** `password != confirmPassword` (`400`); trùng username/email (`409`).
- **Kết quả đầu ra:** Tài khoản `ACTIVE` được đăng nhập ngay và chuyển về `/resident/dashboard`.
- **Quyền truy cập:** Public (`permitAll`).

#### `FR-003` – Làm mới phiên đăng nhập (Refresh Token) & Đăng xuất
- **Mô tả:** Cấp Access Token mới khi hết hạn và thu hồi Refresh Token khi đăng xuất hoặc bị thu hồi toàn cục.
- **Actor:** `AUTH` (hoặc client giữ cookie/token hợp lệ)
- **Điều kiện đầu vào:** Refresh token từ cookie `bc_refresh_token` (Web) hoặc body `RefreshTokenRequest` (Native).
- **Luồng xử lý chính:** `POST /api/auth/refresh` kiểm tra JWT Refresh, đối chiếu DB `RefreshToken` (`!revoked && expiresAt > now`), xoay vòng token (revoke token cũ, tạo token mới), trả `AuthResponse`. Khi `POST /api/auth/logout`, thu hồi token hiện tại và xóa cookie/SecureStorage.
- **Luồng thay thế:** Nếu client Android hết phiên (`401`), xóa `SecureStorage` và chuyển về `/login`.
- **Điều kiện ngoại lệ:** Refresh token thiếu, hết hạn, hoặc đã thu hồi (`401`).
- **Kết quả đầu ra:** Cặp token mới hoặc phiên bị xóa sạch.
- **Quyền truy cập:** Public endpoint có xác thực token.

#### `FR-004` – Quên mật khẩu & Đặt lại mật khẩu qua Email Token
- **Mô tả:** Người dùng yêu cầu gửi link đặt lại mật khẩu và nhập mật khẩu mới qua token một lần.
- **Actor:** `GUEST`
- **Điều kiện đầu vào:** `email` (khi quên mật khẩu); `token`, `newPassword`, `confirmPassword` (khi đặt lại).
- **Luồng xử lý chính:**
  1. `POST /api/auth/forgot-password`: qua `PasswordResetRateLimiter` (tối đa 3 lần/300s theo IP/email) → tạo `PasswordResetToken` (UUID) → gửi email HTML chứa link `/reset-password?token=...` (nếu SMTP bật).
  2. `POST /api/auth/reset-password`: xác thực token chưa hết hạn/chưa dùng → cập nhật mật khẩu BCrypt → đánh dấu token đã dùng → thu hồi tất cả `RefreshToken` cũ.
- **Luồng thay thế:** Admin có thể phát hành token reset trực tiếp qua `POST /api/users/{id}/send-reset`.
- **Điều kiện ngoại lệ:** Vượt rate limit (`429`); token sai/hết hạn (`400`). *(Ghi nhận lỗi giao diện: `ResetPasswordPage` hiện xem mọi lỗi `400` là lỗi token hỏng).*
- **Kết quả đầu ra:** Mật khẩu mới có hiệu lực.
- **Quyền truy cập:** Public (`permitAll`).

#### `FR-005` – Đổi mật khẩu cá nhân
- **Mô tả:** Người dùng đang đăng nhập tự đổi mật khẩu của mình.
- **Actor:** `AUTH`
- **Điều kiện đầu vào:** `currentPassword`, `newPassword` (`STRONG_PASSWORD_REGEX`), `confirmPassword`.
- **Luồng xử lý chính:** `POST /api/auth/change-password` kiểm tra mật khẩu cũ khớp BCrypt → kiểm tra khớp xác nhận → lưu mật khẩu mới → thu hồi toàn bộ `RefreshToken` (yêu cầu đăng nhập lại hoặc cập nhật phiên).
- **Luồng thay thế:** Không.
- **Điều kiện ngoại lệ:** Sai mật khẩu hiện tại hoặc mật khẩu mới yếu (`400`).
- **Kết quả đầu ra:** Thành công (`200`).
- **Quyền truy cập:** `authenticated()`.

#### `FR-006` – Quản lý danh sách & tạo tài khoản người dùng nội bộ
- **Mô tả:** Tìm kiếm, tạo mới, cập nhật thông tin tài khoản cho các vai trò hệ thống.
- **Actor:** `ADMIN`
- **Điều kiện đầu vào:** Từ khóa, bộ lọc `status`/`roleCode`, `CreateUserRequest` (`username`, `password` >=6, `fullName`, `email`, `phone`, `roles`), `UpdateUserRequest`.
- **Luồng xử lý chính:** `GET /api/users`, `POST /api/users`, `PUT /api/users/{id}` thao tác bảng `users`, `user_roles`; nếu gán role `RESIDENT` sẽ tự động `ensureResidentForUser` / đồng bộ `Resident`.
- **Luồng thay thế:** Lọc nhân viên kỹ thuật qua `GET /api/users/technicians` (mở cho cả `ADMIN`, `MANAGER`).
- **Điều kiện ngoại lệ:** Trùng username/email (`409`); thiếu role (`400`).
- **Kết quả đầu ra:** `UserResponse` / `PageResponse<UserResponse>`.
- **Quyền truy cập:** `ADMIN` (riêng `GET /api/users/technicians` cho `ADMIN`, `MANAGER`).

#### `FR-007` – Khóa / Mở khóa tài khoản & Phân quyền vai trò
- **Mô tả:** Khóa hoặc kích hoạt tài khoản; gán lại tập hợp vai trò; cấp link reset mật khẩu cho user khác.
- **Actor:** `ADMIN`
- **Điều kiện đầu vào:** `UserStatus` (`ACTIVE` | `LOCKED`), `Set<RoleCode>` (`AssignRolesRequest`).
- **Luồng xử lý chính:** `PATCH /api/users/{id}/status` cập nhật trạng thái user, nếu `LOCKED` thì thu hồi hết `RefreshToken` và đặt `Resident.status = "INACTIVE"`. `PUT /api/users/{id}/roles` ghi lại `user_roles` và đồng bộ membership phòng chat (`ChatMembershipSyncService`).
- **Luồng thay thế:** Không.
- **Điều kiện ngoại lệ:** Admin tự khóa chính mình bị chặn (`400`). Lưu ý `UpdateStatusRequest` ở Backend chưa gắn `@Valid`.
- **Kết quả đầu ra:** `UserResponse` đã cập nhật.
- **Quyền truy cập:** `ADMIN`.

#### `FR-008` – Quản lý cấu hình hệ thống & Nhật ký hoạt động
- **Mô tả:** Xem thông tin công khai tòa nhà; xem/cập nhật tham số vận hành hệ thống và tra cứu `ActivityLog`.
- **Actor:** `AUTH` (xem public settings), `ADMIN` (chỉnh settings & xem logs)
- **Điều kiện đầu vào:** `settingKey` (`BUILDING_NAME`, `BUILDING_ADDRESS`, `BUILDING_PHONE`, `BUILDING_LOGO_URL`, `ALLOW_PARTIAL_PAYMENT`, `INVOICE_DUE_DAYS`, `MAX_UPLOAD_SIZE_MB`, `CONTRACT_ALERT_DAYS`) và `settingValue`.
- **Luồng xử lý chính:** `GET /api/settings/public` dùng cho Header/Sidebar mọi vai trò; `GET /api/settings`, `PUT /api/settings/{key}` (validate dải giá trị trong `SettingService`) và `GET /api/activity-logs` phục vụ màn hình `SettingsLogsPage`.
- **Luồng thay thế:** Không.
- **Điều kiện ngoại lệ:** Giá trị cấu hình ngoài ngưỡng (`1..365` ngày, `1..50` MB, `true/false`) trả `400`.
- **Kết quả đầu ra:** Danh sách cấu hình hoặc `PageResponse<ActivityLogResponse>`.
- **Quyền truy cập:** `/api/settings/public` cho `authenticated()`, còn lại `ADMIN`.

---

### Nhóm 2: Quản lý Tòa nhà, Căn hộ, Cư dân, Cư trú, Hợp đồng & Xe (`FR-013` – `FR-027`)

#### `FR-013` – Quản lý Tòa nhà & Tầng
- **Mô tả:** Tạo, sửa, xem, xóa mềm/xóa tòa nhà và tầng lầu; xem danh sách căn hộ theo tầng.
- **Actor:** `ADMIN`, `MANAGER` (xem danh sách tòa nhà/tầng mở cho mọi `authenticated()`).
- **Điều kiện đầu vào:** `BuildingRequest` (`code`, `name`, `address`, `description`), `FloorRequest` (`floorNumber >= 1`, `name`).
- **Luồng xử lý chính:** CRUD qua `GET/POST/PUT/DELETE /api/buildings` và `/api/floors`; xóa tòa nhà/tầng kiểm tra ràng buộc dữ liệu con trước khi xóa.
- **Luồng thay thế:** `GET /api/buildings` được `RESIDENT` dùng khi chọn tòa nhà trong tra cứu căn hộ gửi yêu cầu cư trú.
- **Điều kiện ngoại lệ:** Trùng mã tòa nhà hoặc trùng số tầng trong cùng tòa (`409`).
- **Kết quả đầu ra:** `BuildingResponse`, `FloorResponse`.
- **Quyền truy cập:** Đọc danh sách: `authenticated()`; Thêm/Sửa/Xóa: `ADMIN`, `MANAGER`.

#### `FR-014` – Quản lý Căn hộ & Tra cứu vị trí căn hộ
- **Mô tả:** Tạo, sửa, xóa mềm căn hộ; tự sinh mã căn hộ chuẩn; lọc theo tòa/tầng/trạng thái; cho phép cư dân tra cứu căn hộ để xin cư trú.
- **Actor:** `ADMIN`, `MANAGER` (CRUD), `ACCOUNTANT` (xem), `RESIDENT` (xem căn hộ của mình & tra cứu công khai vị trí căn hộ).
- **Điều kiện đầu vào:** `ApartmentRequest` (`floorNumber`, `apartmentNumber`, `area >= 10.0`, `roomCount >= 1`, `status`).
- **Luồng xử lý chính:** `POST /api/apartments` tự sinh `apartmentCode` nếu trống (`<BuildingCode><2 chữ số tầng><2 chữ số căn>`), kiểm tra duy nhất trong vùng chưa xóa mềm (`deletedAt IS NULL`). Khi xóa `DELETE /api/apartments/{id}` kiểm tra không còn cư dân/chủ hộ active.
- **Luồng thay thế:** `RESIDENT` gọi `GET /api/apartments/my` xem các căn hộ đang ở/sở hữu, và `GET /api/apartments/lookup`, `GET /api/apartments/lookup-by-location` khi nộp yêu cầu cư trú.
- **Điều kiện ngoại lệ:** Trùng vị trí tầng/số phòng (`409`); xóa căn hộ đang có người ở (`400`).
- **Kết quả đầu ra:** `ApartmentResponse` (kèm danh sách cư dân/chủ hộ active khi xem chi tiết).
- **Quyền truy cập:** CRUD: `ADMIN`, `MANAGER`; Xem chung: `ADMIN`, `MANAGER`, `ACCOUNTANT`; Chi tiết `/api/apartments/{id}`: kiểm tra IDOR nếu là `RESIDENT`.

#### `FR-015` – Quản lý Hồ sơ Cư dân & Kích hoạt tài khoản
- **Mô tả:** Quản lý danh mục nhân khẩu `Resident`, sửa thông tin, liên kết user và cấp liên kết kích hoạt tài khoản cho cư dân tạo ngoại tuyến.
- **Actor:** `ADMIN`, `MANAGER`, `RESIDENT` (chỉ xem hồ sơ bản thân `GET /api/residents/me`).
- **Điều kiện đầu vào:** `ResidentRequest` (`fullName`, `idCardNumber`, `phone`, `email`, `gender`, `hometown`, `dateOfBirth`).
- **Luồng xử lý chính:** `GET/POST/PUT /api/residents*`; `POST /api/residents/{id}/send-activation` tạo tài khoản `User` (hoặc cấp reset token) nếu cư dân chưa kích hoạt đăng nhập.
- **Luồng thay thế:** Đồng bộ tự động sang Google Sheets (`RESIDENTS` — có ẩn bớt số điện thoại và chặn cột nhạy cảm `idCardNumber`).
- **Điều kiện ngoại lệ:** Trùng CCCD/email (`409`); `RESIDENT` gọi xem hồ sơ người khác (`403`).
- **Kết quả đầu ra:** `ResidentResponse` hoặc thông tin activation link.
- **Quyền truy cập:** Quản lý: `ADMIN`, `MANAGER`; `/me`: `RESIDENT`.

#### `FR-016` – Gán cư trú, Chuyển căn hộ & Kết thúc cư trú / sở hữu
- **Mô tả:** Gán cư dân vào căn hộ (`OWNER`, `TENANT`, `FAMILY_MEMBER`), chuyển căn hộ trực tiếp, kết thúc cư trú, gia hạn thời hạn thuê hoặc kết thúc quyền sở hữu.
- **Actor:** `ADMIN`, `MANAGER`
- **Điều kiện đầu vào:** `AssignResidentRequest`, `MoveApartmentRequest`, `EndResidencyRequest`, `RenewTenancyRequest`, `EndOwnershipRequest`.
- **Luồng xử lý chính:**
  - `POST /api/residents/assign`: tạo `ApartmentResident` (`ACTIVE`), cập nhật `Apartment.status` từ `EMPTY` sang `OCCUPIED`, đồng bộ phòng chat căn hộ/tầng (`ChatMembershipSyncService`).
  - `POST /api/residents/residencies/{id}/end`: đặt `ENDED` + ngừng hoạt động xe liên quan nếu không còn cư trú tại căn hộ + chuyển căn hộ về `EMPTY` nếu hết người ở.
  - `POST /api/residents/residencies/{id}/move`: kết thúc bản ghi cũ và mở bản ghi mới sang căn hộ mới.
  - `POST /api/manager/tenancies/{id}/renew` & `POST /api/manager/ownerships/{id}/end`.
- **Luồng thay thế:** Quét tự động hết hạn hợp đồng/thuê qua `POST /api/manager/tenancies/expire-overdue` hoặc cron hàng ngày.
- **Điều kiện ngoại lệ:** Căn hộ đang `MAINTENANCE` hoặc tỷ lệ sở hữu vượt 100% (`400`).
- **Kết quả đầu ra:** `ResidencyItemDto` / `ApartmentOwnerDto`.
- **Quyền truy cập:** `ADMIN`, `MANAGER`.

#### `FR-017` – Nộp, Bổ sung & Hủy yêu cầu xác thực cư trú (Online)
- **Mô tả:** Cư dân tự gửi yêu cầu xác nhận là chủ sở hữu, đồng sở hữu, người thuê hoặc người thân kèm giấy tờ đính kèm.
- **Actor:** `RESIDENT`
- **Điều kiện đầu vào:** `CreateResidencyRequest` (`apartmentCode`, `requestType`, `startDate`, `ownershipPercentage` nếu mua/đồng sở hữu, `landlordName`/`sponsorName`, `idCardNumber`), file tài liệu `ResidencyDocument` (CCCD, sổ hồng, hợp đồng thuê...).
- **Luồng xử lý chính:**
  1. `POST /api/residency-requests` tạo yêu cầu trạng thái `PENDING`, kênh `ONLINE`.
  2. `POST /api/residency-requests/{id}/documents` upload file vào vùng `private-uploads/residency`.
  3. Nếu BQL yêu cầu bổ sung (`NEED_MORE_INFO`), cư dân sửa & gọi `PUT /api/residency-requests/{id}/resubmit`.
  4. Cư dân có thể hủy khi đang chờ qua `POST /api/residency-requests/{id}/cancel` → `CANCELLED`.
- **Luồng thay thế:** Không.
- **Điều kiện ngoại lệ:** Tổng phần trăm sở hữu vượt 100% hoặc sai loại hồ sơ (`400`); tải file vượt dung lượng `MAX_UPLOAD_SIZE_MB` (`400`).
- **Kết quả đầu ra:** `ResidencyRequestResponse`.
- **Quyền truy cập:** `RESIDENT` (kiểm tra chủ sở hữu request).

#### `FR-018` – Tiếp nhận cư trú tại quầy (Offline) & Thẩm định yêu cầu cư trú
- **Mô tả:** BQL tạo hồ sơ cư trú trực tiếp (tự động duyệt nếu hợp lệ) hoặc phê duyệt/yêu cầu bổ sung/từ chối hồ sơ online.
- **Actor:** `ADMIN`, `MANAGER`
- **Điều kiện đầu vào:** `OfflineResidencyRequest`, hoặc `RequestMoreInfoRequest`/`RejectResidencyRequest`.
- **Luồng xử lý chính:**
  - `POST /api/manager/residency-requests/offline`: tạo hoặc ghép `Resident`, tạo `ResidencyRequest` kênh `OFFLINE` và tự động duyệt.
  - `POST /api/manager/residency-requests/{id}/approve`: tạo `ApartmentOwner` (nếu `OWNER`/`CO_OWNER`) và `ApartmentResident` (`ACTIVE`), cập nhật căn hộ `OCCUPIED`, gửi thông báo & đồng bộ phòng chat.
  - `POST /api/manager/residency-requests/{id}/request-more-info` → `NEED_MORE_INFO`.
  - `POST /api/manager/residency-requests/{id}/reject` → `REJECTED`.
- **Luồng thay thế:** Tải giấy tờ xác minh bảo mật qua `GET /api/residency-documents/{documentId}/download`.
- **Điều kiện ngoại lệ:** Hồ sơ đã xử lý trước đó (`409`/`400`); vượt 100% sở hữu (`400`).
- **Kết quả đầu ra:** `ResidencyRequestResponse`.
- **Quyền truy cập:** `ADMIN`, `MANAGER` (riêng download document cho thêm cư dân sở hữu request).

#### `FR-019` – Lời mời thành viên căn hộ (`ResidentInvitation`)
- **Mô tả:** Chủ hộ hoặc cư dân chính mời người thân/bạn ở cùng tham gia căn hộ qua thông tin SĐT/email; người được mời chấp nhận để hệ thống tự sinh yêu cầu cư trú.
- **Actor:** `RESIDENT` (chủ hộ/cư dân chính gửi mời, người được mời chấp nhận), `ADMIN`, `MANAGER`.
- **Điều kiện đầu vào:** `CreateInvitationRequest` (`apartmentCode`, `inviteeName`, `inviteeEmail`, `inviteePhone`).
- **Luồng xử lý chính:** `POST /api/residents/me/invitations` → tạo `ResidentInvitation` (`PENDING`) → người được mời xem qua `GET /api/residents/me/invitations` → `POST .../accept` chuyển `ACCEPTED` & tạo `ResidencyRequest` hoặc `ApartmentResident` tương ứng; người gửi có thể `POST .../cancel` (`CANCELLED`).
- **Luồng thay thế:** Quá hạn lời mời tự hết hiệu lực (`EXPIRED`).
- **Điều kiện ngoại lệ:** Người gửi không phải chủ hộ/cư dân hợp lệ (`403`); người nhận không khớp email/SĐT (`403`).
- **Kết quả đầu ra:** `InvitationResponse` / `ResidencyRequestResponse`.
- **Quyền truy cập:** `ADMIN`, `MANAGER`, `RESIDENT` (có kiểm tra quyền căn hộ & người được mời).

#### `FR-020` – Quản lý Hợp đồng Căn hộ (`ApartmentContract`)
- **Mô tả:** Khởi tạo, chỉnh sửa, tải lên bản PDF/ảnh hợp đồng, xác minh phê duyệt, yêu cầu bổ sung, từ chối, gia hạn và chấm dứt hợp đồng mua bán/thuê/dịch vụ.
- **Actor:** `ADMIN`, `MANAGER` (toàn quyền), `RESIDENT` (xem hợp đồng của mình `GET /api/contracts/my`, tải file hợp đồng lên và download).
- **Điều kiện đầu vào:** `SaveContractRequest` (`contractCode`, `contractType`: `PURCHASE`/`RENTAL`/`SERVICE`, `apartmentId`, `signerName`, `signerRole`, `startDate`, `endDate`, `contractValue`, `ownershipPercentage`), file scan hợp đồng.
- **Luồng xử lý chính:**
  1. Tạo hợp đồng ở `DRAFT` hoặc `PENDING` (`POST /api/contracts`), ghi `ContractHistory`.
  2. Upload chứng từ (`POST /api/contracts/{id}/document`).
  3. BQL thực hiện `verify` (→ `ACTIVE`, tự động gắn `ApartmentOwner` hoặc `ApartmentResident` + cập nhật căn hộ `OCCUPIED` + đồng bộ chat), `request-more-info` (`NEED_MORE_INFO`), `reject` (`REJECTED`), `extend` (gia hạn ngày kết thúc), hoặc `terminate` (`TERMINATED` & kết thúc cư trú/xe liên kết).
- **Luồng thay thế:** Cron `runContractExpiryAndAlertSweep()` hàng ngày lúc 08:00 tự động chuyển hợp đồng quá `endDate` sang `EXPIRED`, kết thúc cư trú thuê & gửi thông báo theo mốc `CONTRACT_ALERT_DAYS` (`30,15,7`).
- **Điều kiện ngoại lệ:** Không thể sửa hợp đồng đã `ACTIVE`/`TERMINATED`/`EXPIRED`; tỷ lệ sở hữu vượt 100%.
- **Kết quả đầu ra:** `ContractResponse`, bảng tổng hợp cảnh báo `ContractAlertSummaryDto`, file tải về qua `/document/download`.
- **Quyền truy cập:** Quản lý: `ADMIN`, `MANAGER`; Xem & upload bổ sung cá nhân: `RESIDENT` (kiểm tra người ký/chủ hộ).

#### `FR-021` – Quản lý Phương tiện (`Vehicle`)
- **Mô tả:** Đăng ký, cập nhật và hủy thẻ xe (`MOTORBIKE`, `CAR`, `OTHER`) gắn với căn hộ.
- **Actor:** `ADMIN`, `MANAGER`, `RESIDENT` (cho căn hộ của mình).
- **Điều kiện đầu vào:** `VehicleRequest` (`apartmentId`, `vehicleType`, `licensePlate`, `brand`, `model`, `color`).
- **Luồng xử lý chính:** `GET /api/vehicles`, `GET /api/vehicles/my`, `POST /api/vehicles`, `PUT /api/vehicles/{id}`, `DELETE /api/vehicles/{id}` (ngừng kích hoạt `status = INACTIVE`). Biển số xe đang `ACTIVE` không được trùng (case-insensitive).
- **Luồng thay thế:** Dữ liệu xe active được tự động đếm để tính phí gửi xe tháng trong `FinanceService`.
- **Điều kiện ngoại lệ:** Biển số đang hoạt động đã tồn tại (`409`); cư dân thao tác lên căn hộ không thuộc mình (`403`).
- **Kết quả đầu ra:** `VehicleResponse`.
- **Quyền truy cập:** Toàn tòa nhà: `ADMIN`, `MANAGER`; Theo căn hộ sở hữu/cư trú: `RESIDENT`.

---

### Nhóm 3: Điện Nước, Biểu phí, Hóa đơn, Thanh toán & Báo cáo (`FR-028` – `FR-041`)

#### `FR-028` – Quản lý Loại phí (`FeeType`)
- **Mô tả:** Khai báo đơn giá và phương pháp tính (`FIXED`, `PER_SQM`, `PER_VEHICLE`, `USAGE`) cho các loại phí chung cư.
- **Actor:** `ADMIN`, `ACCOUNTANT` (tạo/sửa); `MANAGER`, `RESIDENT` (chỉ đọc qua API nếu cần hiển thị).
- **Điều kiện đầu vào:** `FeeTypeRequest` (`code`, `name`, `unit`, `calculationMethod`, `defaultUnitPrice >= 0`, `category`).
- **Luồng xử lý chính:** `GET /api/fees`, `POST /api/fees`, `PUT /api/fees/{id}`.
- **Luồng thay thế:** Không.
- **Điều kiện ngoại lệ:** `MANAGER` gửi `POST`/`PUT /api/fees` bị chặn `403` từ Security/Method Security và Frontend ẩn nút.
- **Kết quả đầu ra:** `FeeTypeResponse`.
- **Quyền truy cập:** Đọc: `ADMIN`, `MANAGER`, `ACCOUNTANT`, `RESIDENT`; Tạo/Sửa: `ADMIN`, `ACCOUNTANT`.

#### `FR-029` – Quản lý Kỳ ghi chỉ số & Biểu giá bậc thang Điện/Nước
- **Mô tả:** Thiết lập kỳ ghi hàng tháng (`UtilityBillingPeriod`: hạn ghi, nhắc nhở, tự động khóa, nhân sự phụ trách) và cấu hình biểu giá điện/nước (`FLAT` hoặc `TIERED` kèm VAT và phụ thu).
- **Actor:** `ADMIN`, `ACCOUNTANT`, `MANAGER` (chỉ tạo/lịch sử/xem tổng quan tùy endpoint — chi tiết ở file 04).
- **Điều kiện đầu vào:** `BillingPeriodRequest`, `TariffRequest` (danh sách `TariffTierInput` liên tục không đứt quãng/chồng chéo).
- **Luồng xử lý chính:** `POST /api/utility-readings/periods` sinh sẵn dòng `UtilityMeterReading` trạng thái `NOT_RECORDED` cho mọi căn hộ đang hoạt động (`OCCUPIED` / có liên kết); `PATCH .../lock` khóa/mở khóa kỳ (mở khóa kỳ hoặc sửa kỳ `LOCKED` chịu kiểm tra role); CRUD bảng giá `/tariffs` lưu kèm `UtilityTariffHistory`.
- **Luồng thay thế:** Cron ngày 1 hàng tháng lúc 06:00 tự sinh kỳ `ELECTRICITY` & `WATER`; cron 08:00 hàng ngày nhắc nhở và khóa kỳ khi đến `lockAt`.
- **Điều kiện ngoại lệ:** Ngày kết thúc < ngày bắt đầu (`400`); bậc thang không hợp lệ (`400`).
- **Kết quả đầu ra:** `BillingPeriodResponse`, `TariffResponse`.
- **Quyền truy cập:** `ADMIN`, `ACCOUNTANT` (quản lý biểu giá & khóa); `ADMIN`, `MANAGER`, `ACCOUNTANT` (thiết lập kỳ).

#### `FR-030` – Ghi nhận, Quét AI OCR & Xác nhận Chỉ số Công tơ Điện/Nước
- **Mô tả:** Kỹ thuật viên hoặc Kế toán/Admin nhập chỉ số công tơ hàng loạt, từng căn hộ, hoặc chụp ảnh đồng hồ để Gemini Vision nhận diện tự động; Kế toán/Admin xác nhận chốt số tiêu thụ và tính thành tiền theo biểu giá hiệu lực.
- **Actor:** `ADMIN`, `ACCOUNTANT`, `MANAGER`, `TECHNICIAN` (nộp cho kỳ được giao), `RESIDENT` (chỉ xem `/my`).
- **Điều kiện đầu vào:** Ảnh đồng hồ + `apartmentId`, `utilityType`, `billingMonth`, `billingYear` (`POST /api/utility-readings/ai-scan`), `BatchMeterReadingRequest`, `TechnicianReadingRequest`, `ConfirmReadingRequest`.
- **Luồng xử lý chính:**
  1. `ai-scan`: `UtilityMeterAiService` gửi ảnh tới Gemini Vision (có fallback nếu AI unavailable) trả `aiDetectedIndex`, `aiConfidence`, `aiImageQuality`, cảnh báo `anomalyFlag` nếu chỉ số mới < chỉ số cũ.
  2. Kỹ thuật viên nộp `POST /api/utility-readings/technician-submit` → chuyển trạng thái `AI_SCANNED` hoặc `MANUAL_SUBMITTED` hoặc `ANOMALY`.
  3. Kế toán/Admin gọi `POST /api/utility-readings/{id}/confirm` (bắt buộc nhập lý do `anomalyResolutionNote` nếu chỉ số giảm) → tính tiêu thụ, áp bậc thang `UtilityTariff` → chuyển `CONFIRMED`.
- **Luồng thay thế:** Xuất báo cáo tiêu thụ `.xlsx` và xem biểu đồ 6 tháng qua `GET /api/utility-readings/report` và `/export-xlsx`.
- **Điều kiện ngoại lệ:** Kỳ đã `LOCKED` (`400`); chỉ số đã `BILLED` (`400`); Kỹ thuật viên nộp cho căn hộ/kỳ không phải nhiệm vụ của mình (`403`).
- **Kết quả đầu ra:** `MeterReadingRowDto` kèm JSON `tariffBreakdownJson`.
- **Quyền truy cập:** Chi tiết tại [04-actors-and-permissions.md](./04-actors-and-permissions.md).

#### `FR-031` – Lập, Cập nhật, Hủy & Phát hành Hóa đơn Hàng loạt / Hóa đơn Điện Nước
- **Mô tả:** Tạo hóa đơn thủ công, sinh hóa đơn hàng loạt cho toàn bộ căn hộ `OCCUPIED` theo `FeeType` hoặc sinh hóa đơn trực tiếp từ các chỉ số điện nước `CONFIRMED`; sửa hóa đơn chưa thu tiền; hủy hóa đơn và quét quá hạn.
- **Actor:** `ADMIN`, `ACCOUNTANT`; `MANAGER` (xem danh sách/chi tiết/export); `RESIDENT` (xem hóa đơn căn hộ của mình).
- **Điều kiện đầu vào:** `CreateInvoiceRequest`, `GenerateBatchInvoiceRequest`, `GenerateUtilityInvoicesRequest`, `UpdateInvoiceRequest`, `CancelInvoiceRequest`.
- **Luồng xử lý chính:**
  - `POST /api/invoices/generate-batch`: duyệt căn hộ `OCCUPIED` chưa có hóa đơn tháng/năm đó → tính phí quản lý theo `area`, phí xe `ACTIVE`, phí cố định và liên kết chỉ số điện nước đã `CONFIRMED` → sinh `Invoice` (`UNPAID`) + `InvoiceItem`, đánh dấu chỉ số thành `BILLED`, gửi thông báo cư dân.
  - `POST /api/invoices/generate-utility-invoices` (qua `/api/utility-readings/generate-invoices`): lập hóa đơn từ các reading `CONFIRMED`.
  - `POST /api/invoices/{id}/cancel`: chỉ cho phép khi `paidAmount == 0` và chưa `PAID`/`PARTIALLY_PAID`.
  - `POST /api/invoices/mark-overdue` (hoặc cron 00:15 hàng ngày): chuyển `UNPAID`/`PARTIALLY_PAID` quá `dueDate` sang `OVERDUE`.
- **Luồng thay thế:** Tải file hóa đơn dạng **PDF** (`GET /api/invoices/{id}/pdf`) hoặc ảnh **PNG** (`GET /api/invoices/{id}/png`) kèm QR chuyển khoản.
- **Điều kiện ngoại lệ:** Sửa/hủy hóa đơn đã phát sinh thanh toán (`400`); trùng hóa đơn tháng cùng căn hộ (`409`/`skipped`).
- **Kết quả đầu ra:** `InvoiceResponse`, `BatchInvoiceResultDto`, file nhị phân PDF/PNG.
- **Quyền truy cập:** Tạo/Sửa/Hủy/Sinh hàng loạt: `ADMIN`, `ACCOUNTANT`.

#### `FR-032` – Ghi nhận, Xác nhận & Từ chối Thanh toán + Xuất Biên lai PDF
- **Mô tả:** Cư dân gửi chứng từ chuyển khoản (`PENDING`), Kế toán/Admin tạo phiếu thu trực tiếp (tiền mặt/chuyển khoản có thể `autoConfirm`) hoặc duyệt/từ chối giao dịch; quản lý tài khoản ngân hàng nhận tiền của tòa nhà.
- **Actor:** `ADMIN`, `ACCOUNTANT`, `RESIDENT` (chỉ tạo giao dịch `BANK_TRANSFER` cho hóa đơn căn hộ mình & tải biên lai PDF).
- **Điều kiện đầu vào:** `CreatePaymentRequest` (`invoiceId`, `amount >= 0.01`, `paymentMethod`, `transactionReference`, `proofImageUrl`), `RejectPaymentRequest`, `PaymentAccountRequest`.
- **Luồng xử lý chính:**
  1. `POST /api/payments`: kiểm tra `ALLOW_PARTIAL_PAYMENT`, số tiền tối thiểu `1.000đ` (trừ khi trả hết phần còn lại), tổng `PENDING + amount <= remainingAmount`, không trùng `transactionReference`. Cư dân không bao giờ được `autoConfirm`.
  2. `POST /api/payments/{id}/confirm`: dùng lock bi quan (`findByIdForUpdate`) → chuyển payment sang `CONFIRMED`, cộng dồn `paidAmount`, giảm `remainingAmount`, cập nhật hóa đơn sang `PAID` / `PARTIALLY_PAID` / giữ `OVERDUE`, gửi thông báo & log.
  3. `POST /api/payments/{id}/reject`: chuyển `REJECTED` kèm lý do.
  4. `GET /api/payments/{id}/receipt/pdf`: sinh phiếu thu PDF bằng OpenPDF.
- **Luồng thay thế:** Cấu hình tài khoản ngân hàng (`GET/POST/PUT /api/payment-accounts`) để sinh QR VietQR động trên hóa đơn.
- **Điều kiện ngoại lệ:** Thanh toán vượt quá nợ còn lại (`400`); cư dân chọn phương thức `CASH` (`403`); trùng mã giao dịch (`409`).
- **Kết quả đầu ra:** `PaymentResponse`, file biên lai PDF.
- **Quyền truy cập:** Duyệt/từ chối/quản lý bank account: `ADMIN`, `ACCOUNTANT`; Gửi chứng từ & xem biên lai: `ADMIN`, `ACCOUNTANT`, `RESIDENT`.

#### `FR-033` – Báo cáo Tài chính & Xuất dữ liệu CSV / XLSX
- **Mô tả:** Thống kê tổng quan Dashboard theo 4 vai trò (`admin`, `accountant`, `technician`, `resident`) và báo cáo doanh thu, tỷ lệ thu, xuất danh sách hóa đơn ra CSV / Excel `.xlsx`.
- **Actor:** `ADMIN`, `MANAGER`, `ACCOUNTANT`, `TECHNICIAN`, `RESIDENT`.
- **Điều kiện đầu vào:** `year`, `month` (tùy chọn).
- **Luồng xử lý chính:** `GET /api/dashboard/{role}`, `GET /api/reports/financial`, `GET /api/reports/invoices/export` (CSV UTF-8), `GET /api/reports/invoices/export-xlsx` (Apache POI).
- **Luồng thay thế:** Không.
- **Điều kiện ngoại lệ:** Truy cập dashboard của vai trò khác (`403`).
- **Kết quả đầu ra:** Dashboard DTO, FinancialReportDto, file `.csv` / `.xlsx`.
- **Quyền truy cập:** Theo từng endpoint vai trò.

---

### Nhóm 4: Phản ánh Sự cố, Trợ lý AI & Bảo trì Kỹ thuật (`FR-042` – `FR-054`)

#### `FR-042` – Tạo Phản ánh Sự cố (Thủ công & Trợ lý AI hội thoại)
- **Mô tả:** Cư dân gửi phản ánh sự cố kèm danh mục, mức độ ưu tiên, vị trí và ảnh hiện trường (tối đa 5 ảnh); hỗ trợ giao diện chat AI từng bước trích xuất nháp phản ánh trước khi xác nhận gửi.
- **Actor:** `RESIDENT`
- **Điều kiện đầu vào:** `CreateComplaintRequest` hoặc hội thoại `AiComplaintDtos.ChatRequest` → `ConfirmAiComplaintRequest` (`clientRequestId` chống gửi trùng).
- **Luồng xử lý chính:**
  - Thủ công: `POST /api/complaints` → kiểm tra quyền cư dân trên căn hộ → lưu `Complaint` (`PENDING`), lưu `AttachmentStage.BEFORE`, ghi `ComplaintStatusHistory`, thông báo `MANAGER`.
  - AI Assistant: `POST /api/ai/complaints/chat` gọi Gemini có context danh mục & căn hộ → trả lời + cập nhật `draft` + phát hiện khẩn cấp (cháy nổ/chập điện/mắc kẹt thang máy) → `POST /api/ai/complaints/confirm` (idempotent theo `clientRequestId`) tạo `Complaint` gắn thêm cờ `aiGenerated=true`, `aiSummary`, `aiSuggestedCategoryCode`.
- **Luồng thay thế:** Cư dân có thể chuyển từ chế độ AI sang form truyền thống mà giữ nguyên dữ liệu đã điền.
- **Điều kiện ngoại lệ:** Căn hộ không thuộc cư dân (`403`); vượt giới hạn hoặc AI lỗi kết nối (trả fallback an toàn, không làm crash luồng).
- **Kết quả đầu ra:** `ComplaintResponse` với mã `PA-YYYY-NNN`.
- **Quyền truy cập:** `RESIDENT`.

#### `FR-043` – Xác nhận, Từ chối, Phân công & Nghiệm thu/Đóng/Mở lại Phản ánh
- **Mô tả:** BQL tiếp nhận xử lý phản ánh theo vòng đời chuẩn, điều phối kỹ thuật viên, nghiệm thu kết quả hoặc yêu cầu làm lại.
- **Actor:** `ADMIN`, `MANAGER`
- **Điều kiện đầu vào:** `ConfirmComplaintRequest`, `RejectComplaintRequest`, `AssignTechnicianRequest`, `ReopenComplaintRequest`.
- **Luồng xử lý chính:**
  1. `PENDING` → `confirmComplaint` (`CONFIRMED`, cho phép chỉnh `priority`) hoặc `rejectComplaint` (`REJECTED`).
  2. `CONFIRMED` / `ASSIGNED` → `assignTechnician`: chuyển các assignment `isCurrent=true` cũ sang `REASSIGNED`, tạo assignment mới `ASSIGNED` (lưu `dueDate`), cập nhật complaint sang `ASSIGNED`.
  3. Sau khi KTV báo `RESOLVED`: BQL gọi `closeComplaint` (`CLOSED`) hoặc `reopenComplaint` (`IN_PROGRESS`, xóa `resolvedAt`, thông báo lại KTV).
- **Luồng thay thế:** Cron SLA hàng giờ cảnh báo khi phản ánh mở quá `dueDate` (hoặc ngưỡng mặc định URGENT 4h, HIGH 24h, MEDIUM 48h, LOW 72h).
- **Điều kiện ngoại lệ:** Phân công cho user không có vai trò `TECHNICIAN` active (`400`); đóng phản ánh chưa `RESOLVED` (`400`).
- **Kết quả đầu ra:** `ComplaintResponse`, `AssignmentDto`.
- **Quyền truy cập:** `ADMIN`, `MANAGER`.

#### `FR-044` – Thực hiện Nhiệm vụ Kỹ thuật viên
- **Mô tả:** Kỹ thuật viên xem công việc được giao, bấm tiếp nhận (`ACCEPTED`) hoặc trả lại BQL (`RETURNED`), cập nhật tiến độ xử lý kèm ảnh sau sửa chữa (`AFTER_FIX`).
- **Actor:** `TECHNICIAN`
- **Điều kiện đầu vào:** `assignmentId`, `UpdateComplaintStatusRequest` (`IN_PROGRESS`, `WAITING_RESIDENT`, `RESOLVED`), `note`, ảnh đính kèm.
- **Luồng xử lý chính:**
  - `GET /api/complaint-assignments/my-tasks`
  - `POST /api/complaint-assignments/{id}/accept` → `ACCEPTED`
  - `POST /api/complaint-assignments/{id}/return` → `RETURNED`, đưa phản ánh về `CONFIRMED` để BQL phân công người khác.
  - `PATCH /api/complaints/{id}/status`: kiểm tra nghiêm ngặt bảng `TECHNICIAN_TRANSITIONS`; khi chuyển `RESOLVED` đặt `AssignmentStatus.COMPLETED` và ghi `resolvedAt`.
- **Luồng thay thế:** Bình luận trao đổi công việc qua `POST /api/complaint-comments`.
- **Điều kiện ngoại lệ:** KTV cập nhật nhiệm vụ không phải của mình (`403`); bước chuyển trạng thái không hợp lệ (`400`).
- **Kết quả đầu ra:** `AssignmentDto`, `ComplaintResponse`.
- **Quyền truy cập:** `TECHNICIAN` (riêng `PATCH /status` cho phép thêm `ADMIN`, `MANAGER`).

#### `FR-045` – Bình luận, Đính kèm & Đánh giá Phản ánh
- **Mô tả:** Các bên liên quan trao đổi bình luận trên hồ sơ phản ánh; cư dân chấm điểm 1–5 sao và nhận xét sau khi phản ánh đạt `RESOLVED` hoặc `CLOSED`.
- **Actor:** `ADMIN`, `MANAGER`, `TECHNICIAN` (bình luận), `RESIDENT` (bình luận & đánh giá).
- **Điều kiện đầu vào:** `CreateCommentRequest`, `CreateRatingRequest` (`rating` 1–5).
- **Luồng xử lý chính:** `POST /api/complaint-comments`, `POST /api/complaint-ratings` (mỗi phản ánh tối đa 1 `ComplaintRating` do cư dân tạo phản ánh gửi).
- **Luồng thay thế:** Không.
- **Điều kiện ngoại lệ:** Đánh giá khi phản ánh chưa xong hoặc gửi trùng (`400`/`409`).
- **Kết quả đầu ra:** `CommentDto`, `RatingDto`.
- **Quyền truy cập:** Kiểm tra theo `enforceReadAccess` & người tạo phản ánh.

#### `FR-046` – Quản lý Tài sản Tòa nhà & Bảo trì Phòng ngừa (`Maintenance`)
- **Mô tả:** Quản lý danh mục thiết bị tòa nhà (thang máy, PCCC, máy bơm...), sinh mã QR định danh thiết bị, lập lịch bảo trì định kỳ theo chu kỳ `frequencyDays`, và ghi nhận nhật ký bảo trì.
- **Actor:** `ADMIN`, `MANAGER` (tài sản, lịch & nhật ký), `TECHNICIAN` (xem lịch/tài sản và ghi nhật ký bảo trì).
- **Điều kiện đầu vào:** `AssetRequest`, `ScheduleRequest` (`frequencyDays` 1–3650), `LogRequest` (`result`, `cost`, `summary`).
- **Luồng xử lý chính:**
  - CRUD `/api/maintenance/assets`, `/api/maintenance/schedules`, `/api/maintenance/logs`.
  - Khi KTV/BQL ghi nhật ký gắn `scheduleId`, hệ thống cập nhật `lastCompletedAt` và tự tính `nextDueDate = performedDate + frequencyDays`.
  - Cron 07:30 hàng ngày nhắc các lịch sắp đến hạn trong 3 ngày tới.
- **Luồng thay thế:** `QrCodeSvg` hiển thị mã QR trên UI cho từng thiết bị.
- **Điều kiện ngoại lệ:** Trùng mã tài sản `code` (`409`).
- **Kết quả đầu ra:** `AssetResponse`, `ScheduleResponse`, `LogResponse`.
- **Quyền truy cập:** Tạo/sửa tài sản & lịch: `ADMIN`, `MANAGER`; Xem & ghi nhật ký: `ADMIN`, `MANAGER`, `TECHNICIAN`.

#### `FR-047` – Trợ lý AI Tổng quát & Phân tích Phản ánh cho Nhân viên (`HomeHubAi`)
- **Mô tả:** Mọi người dùng hỏi đáp trực tiếp với Trợ lý AI HomeHub dựa trên dữ liệu được phân quyền thực tế của chính mình; nhân viên kỹ thuật/BQL bấm phân tích nhanh hồ sơ phản ánh để nhận tóm tắt, gợi ý mức ưu tiên và mẫu phản hồi cư dân.
- **Actor:** `AUTH` (Ask Assistant), `ADMIN`/`MANAGER`/`TECHNICIAN` (Analyze Complaint).
- **Điều kiện đầu vào:** `AssistantAskRequest` (`question` tối đa 2000 ký tự, `history`), `complaintId`.
- **Luồng xử lý chính:** `POST /api/ai/assistant/ask` đi qua `AiChatRateLimiter` (20 req/60s/user) → `HomeHubAiService` nạp context đúng phạm vi vai trò (cư dân chỉ thấy căn hộ/hóa đơn/phản ánh/chỉ số/hợp đồng của mình; nhân sự chỉ thấy số liệu tổng hợp và task được giao) → gọi Gemini và trả câu trả lời.
- **Luồng thay thế:** Kiểm tra trạng thái bật/tắt AI qua `GET /api/ai/assistant/status`.
- **Điều kiện ngoại lệ:** Vượt rate limit (`429`); KTV phân tích phản ánh không được phân công (`403`).
- **Kết quả đầu ra:** `AssistantAskResponse`, `ComplaintAnalysisResponse`.
- **Quyền truy cập:** `/status`, `/ask`: `authenticated()`; `/complaints/{id}/analyze`: `ADMIN`, `MANAGER`, `TECHNICIAN`.

---

### Nhóm 5: Giao tiếp, Thông báo, Tài liệu, Chat Realtime & Đồng bộ Google Sheets (`FR-055` – `FR-076`)

#### `FR-055` – Đăng Bảng tin Thông báo Tòa nhà & Thông báo Cá nhân
- **Mô tả:** BQL đăng thông báo chung (`ALL_RESIDENTS`), theo vai trò (`ROLE`), hoặc theo nhóm căn hộ (`APARTMENT`); hệ thống gửi thông báo tự động (`Notification`) đến chuông của từng user liên quan.
- **Actor:** `ADMIN`, `MANAGER` (đăng bảng tin); `AUTH` (xem thông báo & đánh dấu đã đọc).
- **Điều kiện đầu vào:** `CreateAnnouncementRequest` (`title`, `content`, `targetType`, `targetRole`, `targetApartmentId`).
- **Luồng xử lý chính:** `POST /api/announcements` tạo `Announcement` và phân phối `Notification` hàng loạt; người dùng nhận qua `GET /api/notifications`, `GET /api/notifications/unread-count` (FE poll mỗi 30s) và đánh dấu đã đọc.
- **Luồng thay thế:** Trên Android Native, nhận Local Notification (và Push FCM nếu đã cấu hình `google-services.json`).
- **Điều kiện ngoại lệ:** Đọc/sửa thông báo của user khác (`403`).
- **Kết quả đầu ra:** `AnnouncementResponse`, `NotificationResponse`.
- **Quyền truy cập:** Đăng tin: `ADMIN`, `MANAGER`; Đọc/Đánh dấu đã đọc: `authenticated()` có lọc quyền hiển thị.

#### `FR-056` – Kho Tài liệu & Nội quy Tòa nhà (`BuildingDocument`)
- **Mô tả:** BQL tải lên, phân loại, xuất bản/ẩn và xóa tài liệu nội quy, PCCC, hướng dẫn; mọi thành viên tải xuống các tài liệu đã xuất bản.
- **Actor:** `ADMIN`, `MANAGER` (Upload/Delete/Xem cả nháp); `ACCOUNTANT`, `TECHNICIAN`, `RESIDENT` (Xem & Tải tài liệu `published = true`).
- **Điều kiện đầu vào:** Multipart `file` + `title`, `category`, `description`, `published`.
- **Luồng xử lý chính:** `POST /api/documents` lưu file vào `private-uploads/residency` (hoặc storage provider) → `GET /api/documents` lọc theo quyền → `GET /api/documents/{id}/download`.
- **Luồng thay thế:** Trên Android Native, file tải về được mở trực tiếp bằng `HomeHubDocument.openDocument` (hoặc Share sheet nếu chưa cài app đọc PDF).
- **Điều kiện ngoại lệ:** User thường tải tài liệu `published=false` (`403`).
- **Kết quả đầu ra:** `BuildingDocumentDto` / `Resource` tải về.
- **Quyền truy cập:** Quản lý: `ADMIN`, `MANAGER`; Đọc bản công khai: `authenticated()`.

#### `FR-057` – Chat Thời gian thực (Hệ thống, Nhóm tùy biến, 1-1 & Kiểm duyệt)
- **Mô tả:** Hệ thống chat nổi (Floating Chat Widget) đồng bộ phòng chat tự động (Toàn chung cư, Theo tầng, Theo căn hộ, Cư dân–BQL, BQL nội bộ) + chat 1-1 + tạo nhóm riêng, hỗ trợ STOMP WebSocket realtime, ảnh/PDF đính kèm, trích dẫn trả lời, chỉnh sửa, thu hồi, xóa mềm, ghim tin nhắn, trạng thái đã xem, chặn 1-1 và hạn chế/cấm thành viên.
- **Actor:** `AUTH` (tất cả vai trò đã đăng nhập, phân quyền phòng theo `ChatMembershipSyncService` và `memberRole`).
- **Điều kiện đầu vào:** `SendChatMessageRequest` (`content <= 4000`, `clientMessageId` chống lặp), file đính kèm (tối đa 5 file × 5MB).
- **Luồng xử lý chính:**
  1. Kết nối STOMP tới `/ws-chat` kèm JWT ở STOMP header `CONNECT`, xác thực qua `WebSocketAuthChannelInterceptor`.
  2. Gửi tin nhắn qua `/app/chat/rooms/{roomId}/send` (hoặc REST fallback `POST /api/chat/rooms/{id}/messages`), qua `ChatRateLimiter` (20 tin/15s và chặn spam lặp 3 lần/12s).
  3. Server lưu DB `chat_messages` + `chat_message_attachments`, phát sự kiện realtime tới `/topic/chat.room.{roomId}` và `/user/queue/chat`.
  4. Hỗ trợ chỉnh sửa (`PUT`), thu hồi (`POST .../recall`), xóa (`DELETE`), ghim/bỏ ghim (`POST/DELETE .../pin`), đánh dấu đã đọc (`POST .../read`), tìm kiếm danh bạ (`GET /api/chat/contacts`), chặn user (`POST /api/chat/users/{id}/block`), hạn chế/ban thành viên (`restrict`, `ban`, `unban`).
- **Luồng thay thế:** Nếu mất kết nối WebSocket tạm thời, Frontend tự fallback sang REST `POST` và tự động kết nối lại sau mỗi `3000ms`.
- **Điều kiện ngoại lệ:** Gửi vào phòng không phải thành viên hoặc bị `isBanned` / `isRestricted` (`403`); bị chặn 1-1 (`403`/`400`); vượt giới hạn gửi tin (`429`).
- **Kết quả đầu ra:** `ChatRoomDto`, `ChatMessageDto`, sự kiện realtime `ChatSocketEvent`.
- **Quyền truy cập:** `authenticated()` + kiểm tra membership & moderation theo từng phòng.

#### `FR-058` – Đồng bộ Google Sheets Hai chiều & Giải quyết Xung đột
- **Mô tả:** Kết nối tới Google Spreadsheet cấu hình, xuất dữ liệu 20 module ra các tab sheet (Export/Push), xem trước và nhập thay đổi từ Sheet về DB (Import Preview & Apply), chạy hàng đợi retry tự động và xử lý xung đột phiên bản/dữ liệu.
- **Actor:** `ADMIN` (cấu hình kết nối & đồng bộ 20 module), `MANAGER` (13 module), `ACCOUNTANT` (7 module), `TECHNICIAN` (5 module). `RESIDENT` bị cấm hoàn toàn.
- **Điều kiện đầu vào:** `UpdateConfigRequest` (`spreadsheetId`, `syncMode`, `syncIntervalSeconds` 30–86400), `ImportPreviewRequest`, `ResolveConflictRequest`.
- **Luồng xử lý chính:**
  - `GET /api/integrations/google-sheets/overview`, `PUT .../config`, `POST .../test-connection`, `GET .../inspect`, `POST .../ensure-tabs`.
  - Khi các Service nghiệp vụ phát `SyncChangeEvent`, bản ghi được xếp vào `google_sheets_sync_queue`; người dùng cũng có thể chủ động bấm `POST .../sync`, `POST .../retry-failed`.
  - Nhập ngược: `POST .../import/preview` → phát hiện khác biệt/xung đột ghi `GoogleSheetsConflict` → `POST .../import/apply` và `POST .../conflicts/{id}/resolve`.
- **Luồng thay thế:** `IntegrationHealthController` (`/api/integrations/status`, `/test-all`) phục vụ kiểm tra sức khỏe DB, AI, Cloudinary, Google Sheets (chưa có trang UI riêng gọi trực tiếp).
- **Điều kiện ngoại lệ:** Cư dân hoặc nhân sự truy cập module ngoài phạm vi vai trò (`403`); thiếu credentials Google Service Account (`503`/trạng thái lỗi cấu hình).
- **Kết quả đầu ra:** `OverviewResponse`, `SyncResultResponse`, `ImportPreviewResponse`, danh sách log/conflict.
- **Quyền truy cập:** `ADMIN`, `MANAGER`, `ACCOUNTANT`, `TECHNICIAN` (lọc chi tiết theo `GoogleSheetsMappingService`).

#### `FR-059` – Trải nghiệm Native Android Capacitor (Nút Back, Camera, FileProvider, Deep Link, Offline Banner)
- **Mô tả:** Tối ưu ứng dụng khi chạy trong WebView Android Capacitor: giữ phiên an toàn trong Android Keystore, thanh điều hướng đáy + sheet tiện ích, chụp ảnh/chọn ảnh có xin quyền runtime, mở PDF qua `Intent.ACTION_VIEW`, nhận deep link `com.homehub.buildingcare://`, xử lý nút Back vật lý theo tầng UI và banner cảnh báo mất mạng.
- **Actor:** Mọi vai trò khi sử dụng Android App.
- **Điều kiện đầu vào:** Thiết bị Android API >= 24 (`minSdkVersion 24`).
- **Luồng xử lý chính:** `initializePlatformShell()` khởi tạo StatusBar (`#007d9c`), SplashScreen, Keyboard inset (`--hh-keyboard-height`), Network listener, Deep Link listener và Hardware Back stack (Swal → Modal → Chat back → Chat close → Router back → double-tap minimizeApp).
- **Luồng thay thế:** Khi chạy trên Web, tự động kích hoạt Service Worker `/sw.js` (ở mode prod) và Sidebar truyền thống.
- **Điều kiện ngoại lệ:** Thiết bị không cài ứng dụng đọc PDF sẽ tự chuyển qua `@capacitor/share` nhờ bắt mã lỗi `NO_VIEWER_FOUND` từ `HomeHubDocumentPlugin`.
- **Kết quả đầu ra:** Trải nghiệm native mượt mà và an toàn trên Android.
- **Quyền truy cập:** Mọi người dùng Android App.

---

## II. YÊU CẦU PHI CHỨC NĂNG (NON-FUNCTIONAL REQUIREMENTS)

| Mã | Nhóm | Yêu cầu thực tế quan sát được từ mã nguồn |
|---|---|---|
| `NFR-01` | **Bảo mật & Xác thực** | Stateless JWT (Access + Refresh rotation), mật khẩu băm `BCrypt`, `Register`/`Reset`/`ChangePassword` bắt buộc >=8 ký tự gồm chữ hoa, chữ thường, chữ số (`STRONG_PASSWORD_REGEX`). Web dùng `HttpOnly` Refresh Cookie (`SameSite=Lax/None`), Android lưu Refresh Token trong Keystore (`SecureStorage`), scrub sạch token khỏi `localStorage`. CORS whitelist nghiêm ngặt trong `SecurityConfig`, không chấp nhận `*` hoặc `https://*.vercel.app`. |
| `NFR-02` | **Phân quyền & Chống IDOR** | Kết hợp URL filter (`SecurityConfig`) + `@PreAuthorize` trên Controller + kiểm tra quyền sở hữu tài nguyên trong từng Service (`requireResidentApartmentAccess`, `enforceReadAccess`, `requireActiveMembership`). Tài liệu nhạy cảm (hợp đồng, giấy tờ CCCD, tài liệu nội quy, file chat) lưu ở `private-uploads/` và trả về qua API có xác thực. |
| `NFR-03` | **Chống spam & Brute-force** | 3 Rate Limiter sliding-window trong bộ nhớ (`PasswordResetRateLimiter`: 3 req/5 phút; `AiChatRateLimiter`: 20 req/60s; `ChatRateLimiter`: 20 tin/15s + chặn gửi lặp 3 lần/12s). Có cơ chế tự dọn dẹp bộ nhớ theo ngưỡng kích thước. |
| `NFR-04` | **Toàn vẹn dữ liệu & Giao dịch** | Sử dụng `@Transactional` ở tầng Service, pessimistic lock (`findByIdForUpdate` / `PESSIMISTIC_WRITE`) tại `createPayment`, `confirmPayment`, `assignTechnician`, `returnTask`, `createInvoice`...; partial unique index trên PostgreSQL cho `apartments` (soft delete), `vehicles` (ACTIVE), `complaint_assignments` (`is_current`). |
| `NFR-05` | **Hiệu năng & Tối ưu mạng** | Frontend React chia trang, debounce tìm kiếm (`useDebounce` 350ms), timeout Axios 60s, deduplicate `refreshAuthSession()` tránh bão gọi `/refresh`, `beforeConnect` STOMP làm mới JWT trước khi mở socket. Index tổng hợp trên các cột lọc thường xuyên (`status`, `due_date`, `billing_year`, `billing_month`, `(room_id, id DESC)`). |
| `NFR-06` | **Khả năng mở rộng & Bảo trì** | Kiến trúc phân lớp rõ ràng (`Controller → Service → Repository → Entity`), event-driven decoupling cho đồng bộ Google Sheets (`SyncChangeEvent`), trừu tượng hóa `StorageProvider` (Local vs Cloudinary) và `frontend/src/platform/*` (tách riêng Web vs Native). |
| `NFR-07` | **Khả năng sẵn sàng & Xử lý lỗi** | Endpoint `GET /api/health` phục vụ health check Render/Docker; `ErrorBoundary` bọc toàn ứng dụng React; `NetworkStatusBanner` cảnh báo mất mạng real-time; cơ chế fallback khi Gemini AI hoặc WebSocket STOMP gián đoạn tạm thời. |
| `NFR-08` | **Khả năng sử dụng & Responsive** | Thiết kế Ocean Design System thống nhất (`#007d9c`), hỗ trợ đủ Loading/Empty/Error state, Desktop Sidebar + Tablet Drawer + Mobile Bottom Navigation (`NativeBottomNav`) kèm safe-area & biến bàn phím `--hh-keyboard-height`. |
| `NFR-09` | **Tương thích trình duyệt & Android** | Web build target chuẩn ES/Vite cho trình duyệt hiện đại (Chrome, Edge, Safari, Firefox) + PWA (`manifest.webmanifest`). Android hỗ trợ từ Android 7.0 (`minSdkVersion 24`) đến Android 16 (`targetSdkVersion 36`), `allowBackup=false`, `usesCleartextTraffic=false` ở bản release. |
| `NFR-10` | **Sao lưu & Phục hồi dữ liệu** | Hỗ trợ quy trình vận hành & backup tài liệu hóa tại `docs/HOMEHUB_OPERATIONS_AND_BACKUP_RUNBOOK.md`, đồng bộ dự phòng bảng tính ra Google Sheets 20 module, tách biệt seed demo khỏi profile `prod`/`production`/`render`. |

---

<!-- SOURCE: docs/system-analysis-design/03-business-rules.md -->

# 03. QUY TẮC NGHIỆP VỤ (BUSINESS RULES)

Các quy tắc nghiệp vụ dưới đây (`BR-001` – `BR-095`) được trích xuất trực tiếp từ điều kiện kiểm tra (`if`, `throw`, `@PreAuthorize`, `@Scheduled`, validation) trong mã nguồn Backend & Frontend của HomeHub.

---

## 1. Quản lý Chung cư & Tầng (`BR-001` – `BR-006`)

| Mã | Quy tắc nghiệp vụ | Nơi thực thi |
|---|---|---|
| `BR-001` | Mã tòa nhà (`Building.code`) dài 1–10 ký tự chỉ gồm chữ cái, số, `_`, `-` và phải duy nhất toàn hệ thống (không phân biệt hoa/thường khi chuẩn hóa uppercase). | `BuildingDtos.BuildingRequest`, `BuildingService` |
| `BR-002` | Mỗi tòa nhà có số tầng (`Floor.floorNumber >= 1`) duy nhất trong phạm vi `building_id` (`uk_floors_building_number`). | `Floor`, `BuildingService` |
| `BR-003` | Không thể xóa tòa nhà nếu vẫn còn tầng hoặc căn hộ/tài sản/phòng chat ràng buộc dữ liệu. | `BuildingService.deleteBuilding` |
| `BR-004` | Không thể xóa tầng nếu trong tầng đó vẫn còn căn hộ chưa xóa mềm. | `BuildingService.deleteFloor` |

---

## 2. Quản lý Căn hộ (`BR-007` – `BR-014`)

| Mã | Quy tắc nghiệp vụ | Nơi thực thi |
|---|---|---|
| `BR-007` | Nếu không nhập `apartmentCode`, hệ thống tự sinh mã theo công thức `<BuildingCode><FloorNumber 2 chữ số><ApartmentNumber 2 chữ số>` (ví dụ `A0501`). | `BuildingService` |
| `BR-008` | Hai căn hộ **đang hoạt động** (`deleted_at IS NULL`) không được trùng `apartment_code`, và không được trùng bộ 3 `(building_id, floor_number, apartment_number)` (trên PostgreSQL đảm bảo bởi partial unique index `uk_apartments_code_active` và `uk_apartments_slot_active`, trên MySQL kiểm tra ở `BuildingService`). | `V1__constraints_and_indexes.sql`, `BuildingService` |
| `BR-009` | Diện tích căn hộ (`area`) tối thiểu `10.0 m²` và số phòng (`roomCount`) tối thiểu `1`. | `ApartmentRequest`, `forms.js` |
| `BR-010` | Xóa căn hộ là **xóa mềm** (`deleted_at = now`). Không được xóa căn hộ đang có bản ghi `ApartmentResident` hoặc `ApartmentOwner` ở trạng thái `ACTIVE`. | `BuildingService.deleteApartment` |
| `BR-011` | Khi gán cư dân hoặc duyệt hợp đồng/yêu cầu cư trú đầu tiên cho căn hộ đang `EMPTY`, trạng thái căn hộ tự động chuyển sang `OCCUPIED`. Ngược lại, khi kết thúc cư trú cuối cùng (và không còn chủ sở hữu/cư dân active tùy ngữ cảnh), căn hộ chuyển về `EMPTY`. | `BuildingService`, `ContractService`, `ResidencyVerificationService` |

---

## 3. Quản lý Cư dân, Xác thực Cư trú & Lời mời (`BR-015` – `BR-028`)

| Mã | Quy tắc nghiệp vụ | Nơi thực thi |
|---|---|---|
| `BR-015` | Một hồ sơ `Resident` có thể gắn tối đa 1 `User` (`user_id UNIQUE`) và có thể tồn tại độc lập không cần tài khoản đăng nhập (trẻ em, người lớn tuổi, người thân). | `Resident`, `DemoDataSeeder` |
| `BR-016` | CCCD (`id_card_number`) khi có giá trị phải duy nhất (`residents.id_card_number` có thể null sau migration V5 đối với tài khoản tạo nhanh/ngoại tuyến nhưng nếu nhập phải không trùng). | `Resident`, `V5__nullable_resident_phone.sql`, `BuildingService` |
| `BR-017` | Tổng tỷ lệ sở hữu (`ownershipPercentage`) của tất cả bản ghi `ApartmentOwner` đang `ACTIVE` trên một căn hộ **không được vượt quá `100.00%`**. | `ResidencyVerificationService`, `ContractService` |
| `BR-018` | Một người chỉ có 1 bản ghi cư trú `ACTIVE` trong cùng một thời điểm tại 1 căn hộ (hoặc kiểm soát trùng quan hệ khi gán). | `BuildingService`, `ResidencyVerificationService` |
| `BR-019` | Yêu cầu cư trú (`ResidencyRequest`) chỉ có thể hủy (`CANCELLED`) khi còn ở `PENDING` hoặc `NEED_MORE_INFO` bởi chính người tạo yêu cầu; chỉ có thể nộp lại (`resubmit`) khi đang `NEED_MORE_INFO`. | `ResidencyVerificationService` |
| `BR-020` | Chỉ BQL (`ADMIN`, `MANAGER`) mới có quyền duyệt (`APPROVED`), yêu cầu bổ sung (`NEED_MORE_INFO`), từ chối (`REJECTED`) hoặc tiếp nhận hồ sơ tại quầy (`OFFLINE`). | `ResidencyController`, `@PreAuthorize` |
| `BR-021` | Chỉ chủ sở hữu hợp pháp hoặc cư dân chính của căn hộ (hoặc `ADMIN`/`MANAGER`) mới có quyền tạo lời mời (`ResidentInvitation`) cho căn hộ đó; chỉ người nhận khớp SĐT/Email mới có quyền bấm `accept`. | `ResidencyVerificationService` |
| `BR-022` | Khi hợp đồng thuê hoặc thời hạn cư trú (`TENANT`) quá `end_date`, hệ thống (thủ công hoặc cron) tự chuyển `ResidencyStatus` sang `EXPIRED` và tự động hủy kích hoạt phương tiện (`VehicleStatus.INACTIVE`) gắn với cư dân đó tại căn hộ nếu hết cư trú active. | `ContractService`, `ResidencyVerificationService` |
| `BR-023` | Một phương tiện đang `ACTIVE` không được trùng biển số xe (so sánh không phân biệt chữ hoa/thường `uk_vehicles_plate_active`). Cư dân chỉ được thêm/sửa/hủy xe của căn hộ mà mình đang cư trú hoặc sở hữu active. | `V1`, `VehicleService` |

---

## 4. Quản lý Hợp đồng Căn hộ (`BR-029` – `BR-036`)

| Mã | Quy tắc nghiệp vụ | Nơi thực thi |
|---|---|---|
| `BR-029` | Mỗi hợp đồng có mã `contractCode` duy nhất và thuộc 1 trong 3 loại: `PURCHASE` (Mua bán), `RENTAL` (Thuê), `SERVICE` (Dịch vụ). | `ApartmentContract`, `ContractType` |
| `BR-030` | Chỉ được chỉnh sửa thông tin hợp đồng khi ở trạng thái `DRAFT`, `PENDING`, `NEED_MORE_INFO` hoặc `REJECTED`; hợp đồng đã `ACTIVE`, `TERMINATED` hoặc `EXPIRED` bị khóa chỉnh sửa trực tiếp (muốn kéo dài phải dùng `extend`). | `ContractService.updateContract` |
| `BR-031` | Khi BQL xác minh (`verify`) hợp đồng `PURCHASE`, hệ thống tự động tạo/cập nhật `ApartmentOwner` + `ApartmentResident` (`ACTIVE`) và kiểm tra tổng sở hữu `<= 100%`. Với `RENTAL`, tự động tạo/cập nhật `ApartmentResident` (`TENANT`, `ACTIVE`) theo `startDate`–`endDate`. | `ContractService.linkOwnershipOnVerify`, `linkTenancyOnVerify` |
| `BR-032` | Gia hạn (`extendContract`) chỉ áp dụng cho hợp đồng `ACTIVE` hoặc `EXPIRED` với `newEndDate` hợp lệ, khôi phục trạng thái `ACTIVE` và kích hoạt lại cư trú/căn hộ tương ứng. | `ContractService.extendContract` |
| `BR-033` | Chấm dứt hợp đồng (`terminateContract`) chỉ áp dụng với `ACTIVE` hoặc `EXPIRED`, bắt buộc nhập lý do, chuyển trạng thái `TERMINATED`, kết thúc cư trú liên kết sang `ENDED` và ngừng thẻ xe liên quan. | `ContractService.terminateContract` |
| `BR-034` | Cron 08:00 hàng ngày tự chuyển hợp đồng quá `end_date` sang `EXPIRED` (kết thúc cư trú thuê → `EXPIRED`), đồng thời gửi thông báo nhắc trước hạn theo danh sách ngày trong cấu hình `CONTRACT_ALERT_DAYS` (mặc định `30,15,7`). | `ScheduledOperationsService`, `ContractService`, `SettingService` |

---

## 5. Quản lý Tài khoản & Bảo mật (`BR-037` – `BR-043`)

| Mã | Quy tắc nghiệp vụ | Nơi thực thi |
|---|---|---|
| `BR-037` | Mật khẩu đăng ký, đặt lại và đổi mật khẩu phải dài 8–100 ký tự và chứa ít nhất 1 chữ hoa, 1 chữ thường và 1 chữ số. Tài khoản Admin tạo qua `POST /api/users` yêu cầu tối thiểu 6 ký tự; tài khoản bootstrap Admin trên môi trường `prod`/`production`/`render` bắt buộc >=12 ký tự đủ hoa/thường/số. | `RegisterRequest`, `ResetPasswordRequest`, `ChangePasswordRequest`, `DataInitializer` |
| `BR-038` | `ADMIN` không được phép tự khóa tài khoản của chính mình (`status == LOCKED`). | `UserService.updateStatus` |
| `BR-039` | Khi tài khoản bị khóa (`LOCKED`), toàn bộ `RefreshToken` của user bị thu hồi và `Resident.status` liên kết chuyển thành `"INACTIVE"`. | `UserService.updateStatus` |
| `BR-040` | Khi đổi mật khẩu hoặc đặt lại mật khẩu thành công, toàn bộ `RefreshToken` đang lưu của user bị thu hồi để buộc đăng nhập lại trên các thiết bị khác. | `AuthService` |
| `BR-041` | Tài khoản demo (`admin`, `manager`, `accountant`, `tech1`, `tech2`, `resident1..24`) và dữ liệu seeding bị cấm khởi tạo trên các Spring profile `prod`, `production`, `render`. | `DataInitializer`, `DemoDataSeeder` |
| `BR-042` | Yêu cầu quên mật khẩu bị giới hạn tối đa **3 lần / 300 giây** cho mỗi cặp IP/email. | `PasswordResetRateLimiter` |

---

## 6. Quản lý Biểu phí, Điện Nước, Hóa đơn & Thanh toán (`BR-044` – `BR-063`)

| Mã | Quy tắc nghiệp vụ | Nơi thực thi |
|---|---|---|
| `BR-044` | Chỉ vai trò `ADMIN` và `ACCOUNTANT` mới được tạo/sửa `FeeType`, khóa/mở khóa kỳ ghi điện nước, sửa biểu giá bậc thang, phát hành/sửa/hủy hóa đơn và xác nhận/từ chối giao dịch thanh toán. `MANAGER` chỉ được xem (trừ việc thiết lập kỳ ghi có tên trong `@PreAuthorize`). | `FinanceController`, `UtilityMeterController`, `FeesPage` |
| `BR-045` | Mỗi căn hộ chỉ được có tối đa 1 bản ghi `UtilityMeterReading` cho mỗi loại (`ELECTRICITY`/`WATER`) trong cùng kỳ `(billing_year, billing_month)` (`uk_utility_readings_apt_type_period`). | `UtilityMeterReading`, `V2` |
| `BR-046` | Khi nhập hoặc xác nhận chỉ số mới nhỏ hơn chỉ số cũ (`consumption < 0`), hệ thống chặn lại dưới trạng thái bất thường (`ANOMALY`) và chỉ cho phép xác nhận khi tích cờ `resolveDecreaseAnomaly=true` kèm biên bản/lý do `anomalyResolutionNote` (khi đó `consumption = 0`). | `UtilityMeterService.confirmReading` |
| `BR-047` | Chỉ số đã ở trạng thái `BILLED` hoặc kỳ đã `LOCKED` không được sửa/xác nhận lại (trừ quyền mở khóa kỳ bởi `ADMIN`/`ACCOUNTANT`). | `UtilityMeterService` |
| `BR-048` | Công thức tính hóa đơn tự động (`generateBatchInvoices`): duyệt các căn hộ `OCCUPIED` chưa có hóa đơn kỳ đó: `PER_SQM` nhân `apartment.area`, `PER_VEHICLE` đếm xe `ACTIVE` cùng loại (`MOTORBIKE_PARKING` / `CAR_PARKING`), `FIXED` lấy số lượng `1`, `USAGE` lấy từ `UtilityMeterReading` ở trạng thái `CONFIRMED` và cập nhật thành `BILLED`. | `FinanceService.generateBatchInvoices` |
| `BR-049` | Chỉ có thể chỉnh sửa (`updateInvoice`) hoặc hủy (`cancelInvoice`) hóa đơn khi `paidAmount == 0` và chưa ở trạng thái `PAID` / `PARTIALLY_PAID`. | `FinanceService.updateInvoice`, `cancelInvoice` |
| `BR-050` | Hạn thanh toán mặc định lấy từ cấu hình `INVOICE_DUE_DAYS` (mặc định `15` ngày). Hóa đơn `UNPAID` hoặc `PARTIALLY_PAID` có `dueDate < today` sẽ bị chuyển sang `OVERDUE` (thủ công hoặc cron `00:15` hàng ngày). | `SettingService`, `FinanceService.markOverdueInvoices` |
| `BR-051` | Khi `RESIDENT` gửi thanh toán (`POST /api/payments`): chỉ được phép dùng phương thức `BANK_TRANSFER`, bị cấm `autoConfirm`, và chỉ được gửi cho hóa đơn thuộc căn hộ mình đang cư trú/sở hữu active. | `FinanceService.createPayment` |
| `BR-052` | Nếu `ALLOW_PARTIAL_PAYMENT = false`, số tiền thanh toán bắt buộc phải bằng chính xác `invoice.remainingAmount`. Nếu cho phép trả một phần, giao dịch một phần tối thiểu là **`1.000đ`** (trừ trường hợp trả hết phần còn lại nhỏ hơn 1.000đ). | `FinanceService.createPayment` |
| `BR-053` | Tổng số tiền của các giao dịch đang `PENDING` + giao dịch mới tạo không được vượt quá `invoice.remainingAmount`. Mã tham chiếu ngân hàng (`transactionReference`, không phân biệt hoa/thường) không được trùng lặp trên toàn hệ thống. | `FinanceService.createPayment` |
| `BR-054` | Không thể xác nhận thanh toán cho giao dịch đã `CONFIRMED`, đã `REJECTED`, hoặc hóa đơn đã `CANCELLED`. Khi xác nhận đủ (`remainingAmount == 0`) hóa đơn chuyển `PAID`; nếu còn nợ và quá hạn giữ `OVERDUE`, ngược lại `PARTIALLY_PAID`. | `FinanceService.confirmPayment` |

---

## 7. Phản ánh Sự cố, Bảo trì & Trợ lý AI (`BR-064` – `BR-077`)

| Mã | Quy tắc nghiệp vụ | Nơi thực thi |
|---|---|---|
| `BR-064` | Cư dân chỉ được tạo và đánh giá phản ánh thuộc căn hộ mình đang cư trú/sở hữu active; khi tra cứu danh sách, cư dân chỉ thấy phản ánh do mình tạo hoặc thuộc căn hộ của mình. | `ComplaintService` |
| `BR-065` | BQL chỉ có thể `confirm` phản ánh `PENDING`, `reject` khi `PENDING`/`CONFIRMED`, `assignTechnician` khi `CONFIRMED`/`ASSIGNED`, `close` hoặc `reopen` khi `RESOLVED`. | `ComplaintService` |
| `BR-066` | Tại một thời điểm, mỗi phản ánh chỉ có tối đa **1 phân công hiện hành** (`is_current = true`, đảm bảo bởi partial unique index `uk_complaint_assignments_current`). Phân công người mới tự chuyển phân công cũ sang `REASSIGNED`. | `V1`, `ComplaintService.assignTechnician` |
| `BR-067` | Kỹ thuật viên chỉ được chuyển trạng thái theo đồ thị cho phép `TECHNICIAN_TRANSITIONS`: `ASSIGNED → IN_PROGRESS`; `IN_PROGRESS → {WAITING_RESIDENT, RESOLVED}`; `WAITING_RESIDENT → {IN_PROGRESS, RESOLVED}`. Kỹ thuật viên có thể trả việc (`returnTask`) khi đang `ASSIGNED` hoặc `IN_PROGRESS`, đưa phản ánh về `CONFIRMED`. | `ComplaintService` |
| `BR-068` | Ngưỡng SLA mặc định khi không đặt `dueDate` riêng cho phản ánh: `URGENT = 4 giờ`, `HIGH = 24 giờ`, `MEDIUM = 48 giờ`, `LOW = 72 giờ` tính từ lúc tạo. Cron mỗi giờ tự cảnh báo Manager & KTV phụ trách nếu quá hạn. | `ScheduledOperationsService.scanOverdueComplaintSla` |
| `BR-069` | Gửi phản ánh bằng AI yêu cầu `clientRequestId` để đảm bảo idempotency (tránh bấm xác nhận 2 lần tạo 2 phản ánh). | `AiComplaintSubmissionService` |
| `BR-070` | Mỗi tài khoản chỉ được gọi Trợ lý AI (`/api/ai/assistant/*`) tối đa **`20` yêu cầu / `60` giây**; context dữ liệu cấp cho AI của `RESIDENT` bị cô lập tuyệt đối chỉ gồm dữ liệu của chính cư dân đó. | `AiChatRateLimiter`, `HomeHubAiService` |
| `BR-071` | Khi ghi nhận nhật ký bảo trì tài sản (`MaintenanceLog`) gắn với `scheduleId`, hệ thống tự động tính lại kỳ kế tiếp: `nextDueDate = performedDate + schedule.frequencyDays`. | `MaintenanceService.recordLog` |

---

## 8. Thông báo, Tài liệu, Chat Realtime & Google Sheets (`BR-078` – `BR-095`)

| Mã | Quy tắc nghiệp vụ | Nơi thực thi |
|---|---|---|
| `BR-078` | Người dùng không thuộc `ADMIN`/`MANAGER` chỉ nhìn thấy `Announcement` có `targetType = ALL_RESIDENTS`, hoặc `ROLE` trùng vai trò của mình, hoặc `APARTMENT` thuộc căn hộ active của mình. | `NotificationService.canViewAnnouncement` |
| `BR-079` | Tài liệu tòa nhà (`BuildingDocument`) chưa xuất bản (`published = false`) chỉ hiển thị và tải được bởi `ADMIN` hoặc `MANAGER`. | `BuildingDocumentService` |
| `BR-080` | Phòng chat mặc định (`SYSTEM_ALL`, `BUILDING`, `FLOOR`, `APARTMENT`, `RESIDENTS_SUPPORT`, `STAFF_INTERNAL`) được đồng bộ thành viên tự động qua `ChatMembershipSyncService` khi gán/kết thúc cư trú hoặc đổi role user; thành viên phòng không được xem phòng mình không thuộc hoặc đang `isBanned`. | `ChatMembershipSyncService`, `ChatRoomService`, `WebSocketAuthChannelInterceptor` |
| `BR-081` | Thành viên bị hạn chế gửi tin (`isRestricted = true`) chỉ bị chặn gửi/sửa tin nhắn nhưng vẫn đọc được phòng; thành viên bị cấm (`isBanned = true`) bị chặn hoàn toàn khỏi phòng chat cả REST và WebSocket `SUBSCRIBE`. | `ChatRoomService`, `ChatMessageService` |
| `BR-082` | Trong chat 1-1 (`DIRECT`), nếu tồn tại bản ghi chặn hai chiều (`ChatUserBlock`), cả hai bên không thể gửi tin nhắn cho nhau và không tìm thấy nhau để tạo phòng mới cho tới khi bỏ chặn. | `ChatMessageService`, `ChatRoomService` |
| `BR-083` | Tốc độ gửi tin nhắn chat bị giới hạn tối đa **`20` tin / `15` giây** mỗi user và cấm lặp cùng một nội dung từ **`3` lần trở lên trong `12` giây**. Mỗi tin tối đa 4.000 ký tự và tối đa 5 file đính kèm (tối đa 5MB/file). | `ChatRateLimiter`, `ChatDtos`, `chat-helpers.js` |
| `BR-084` | Đồng bộ Google Sheets bị cấm hoàn toàn với `RESIDENT`; chỉ các trường hợp không thuộc danh sách nhạy cảm `RESTRICTED_SENSITIVE_FIELDS` mới được phép xuất ra Sheet, và SĐT cư dân được che bớt (`maskPhone`). | `GoogleSheetsMappingService` |
| `BR-085` | Dung lượng file upload mặc định tối đa lấy theo cấu hình `MAX_UPLOAD_SIZE_MB` (mặc định `5 MB`, phạm vi hợp lệ `1..50 MB`). File nhạy cảm (hợp đồng, giấy tờ cư trú, nội quy, đính kèm chat) bắt buộc lưu ở vùng riêng tư `private-uploads` không public qua static resource `/uploads/**`. | `SettingService`, `FileStorageService`, `WebMvcConfig` |

---

<!-- SOURCE: docs/system-analysis-design/04-actors-and-permissions.md -->

# 04. PHÂN TÍCH TÁC NHÂN VÀ PHÂN QUYỀN (ACTORS & PERMISSIONS)

Tài liệu này đối chiếu chính xác quyền truy cập ở **3 tầng kiểm soát thực tế**:
1. **Tầng Security Filter (`SecurityConfig.java`)**: `permitAll()` vs `.authenticated()`.
2. **Tầng Method Security (`@PreAuthorize`)**: chú thích tại từng Controller.
3. **Tầng Service Logic (IDOR / Data Ownership / Moderation)**: kiểm tra bản ghi có thuộc người dùng/căn hộ/nhiệm vụ hiện tại hay không.

---

## 1. Danh sách Tác nhân Hệ thống (`RoleCode` & Tác nhân ngoài)

### 1.1. Tác nhân người dùng (User Roles trong bảng `roles`)
- **`ADMIN`** (*Quản trị viên hệ thống*): Quản lý người dùng, gán vai trò, cấu hình hệ thống, xem nhật ký, kiểm tra sức khỏe tích hợp, cấu hình & xử lý xung đột Google Sheets, đồng thời có quyền thao tác ở tất cả các phân hệ quản trị/nghiệp vụ (trừ các endpoint gắn cứng `hasRole('RESIDENT')` hoặc `hasRole('TECHNICIAN')` như tạo phản ánh cư dân, cập nhật tiến độ KTV).
- **`MANAGER`** (*Ban quản lý tòa nhà*): Vận hành tòa nhà/tầng/căn hộ/cư dân, duyệt yêu cầu cư trú & hợp đồng, quản lý phương tiện, tiếp nhận/phân công/nghiệm thu phản ánh, quản lý tài sản & lịch bảo trì, lập kỳ ghi chỉ số điện nước, phát hành thông báo & tài liệu, xem báo cáo tài chính/hóa đơn/thanh toán.
- **`ACCOUNTANT`** (*Kế toán*): Quản lý danh mục loại phí (`FeeType`), biểu giá điện nước (`UtilityTariff`), xác nhận chỉ số tiêu thụ, lập/sửa/hủy hóa đơn, phát hành hóa đơn hàng loạt, duyệt/từ chối giao dịch thanh toán, quản lý tài khoản ngân hàng, xuất báo cáo CSV/XLSX/PDF/PNG, xem công nợ & đồng bộ Google Sheets khối tài chính.
- **`TECHNICIAN`** (*Nhân viên kỹ thuật*): Xem dashboard công việc, tiếp nhận/trả lại nhiệm vụ phản ánh, cập nhật trạng thái xử lý & ảnh hoàn tất, thực hiện bảo trì & ghi nhật ký thiết bị, quét AI OCR & nộp chỉ số điện/nước cho kỳ được giao, dùng AI phân tích phản ánh được giao, đồng bộ 5 module kỹ thuật trên Google Sheets.
- **`RESIDENT`** (*Cư dân*): Tự đăng ký tài khoản, xem căn hộ của mình & tra cứu căn hộ để gửi/bổ sung/hủy yêu cầu cư trú, mời thành viên/chấp nhận lời mời, xem hợp đồng, quản lý phương tiện căn hộ, xem chỉ số điện nước, xem hóa đơn & gửi chứng từ chuyển khoản, tạo phản ánh (thủ công/AI) & đánh giá 1–5 sao, đọc thông báo/tài liệu, chat & hỏi AI cá nhân.

### 1.2. Tác nhân hệ thống ngoài (External Actors)
- **Google Gemini API**: Dịch vụ LLM hội thoại phản ánh, Hỏi-Đáp tổng quát, Phân tích phản ánh và Gemini Vision OCR công tơ.
- **Google Sheets API v4**: Bảng tính đồng bộ hai chiều.
- **Cloudinary Storage API** *(tùy chọn production)*: Kho lưu ảnh công khai.
- **SMTP Mail Server**: Gửi email đặt lại mật khẩu (`PasswordResetToken`).
- **Scheduler (`ScheduledOperationsService`)**: Tác nhân thời gian thực thi 6 cron job tự động.

---

## 2. Ma trận Phân quyền Chi tiết theo Chức năng & API thực tế

> **Ký hiệu:**
> - `✓` : Toàn quyền trên tài nguyên theo API `@PreAuthorize`.
> - `✓ (Sở hữu/Giao)` : Được phép gọi endpoint nhưng Service kiểm tra quyền sở hữu dữ liệu (căn hộ đang cư trú/sở hữu active, phản ánh tự tạo, nhiệm vụ được phân công, thành viên phòng chat, v.v.).
> - `R` : Chỉ xem / đọc (`GET` / tải xuống).
> - `R (Công khai)` : Chỉ xem các bản ghi đã xuất bản (`published = true`) hoặc thông số công khai.
> - `✗` : Bị từ chối (`403 Forbidden` từ Spring Security / Service).

| Phân hệ / Chức năng | ADMIN | MANAGER | ACCOUNTANT | TECHNICIAN | RESIDENT | Ghi chú đối chiếu Backend thực tế |
|---|---|---|---|---|---|---|
| **Xác thực & Tài khoản cá nhân** | | | | | | |
| Đăng nhập / Làm mới token / Đăng xuất | `✓` | `✓` | `✓` | `✓` | `✓` | `permitAll()` trong `SecurityConfig` |
| Tự đăng ký tài khoản Cư dân | Guest | Guest | Guest | Guest | Guest | Public tạo user mang vai trò `RESIDENT` |
| Quên / Đặt lại mật khẩu (`forgot`/`reset`) | Guest | Guest | Guest | Guest | Guest | Rate-limit 3 req/300s |
| Đổi mật khẩu & xem `/api/auth/me` | `✓` | `✓` | `✓` | `✓` | `✓` | `authenticated()` |
| **Quản trị Hệ thống & Người dùng** | | | | | | |
| CRUD User, Khóa/Mở, Gán Role, Reset PW | `✓` | `✗` | `✗` | `✗` | `✗` | `@PreAuthorize("hasRole('ADMIN')")` |
| Xem danh sách Kỹ thuật viên | `✓` | `✓` | `✗` | `✗` | `✗` | `GET /api/users/technicians` |
| Xem danh sách Role (`GET /api/roles`) | `✓` | `✗` | `✗` | `✗` | `✗` | Hiện chưa gọi ở UI (`UsersPage` hardcode list) |
| Xem `GET /api/activity-logs` | `✓` | `✗` | `✗` | `✗` | `✗` | Audit hệ thống chỉ dành cho `ADMIN` |
| Xem cài đặt công khai (`/settings/public`) | `✓` | `✓` | `✓` | `✓` | `✓` | Trả tên/địa chỉ/logo tòa nhà |
| Xem tất cả cấu hình (`/api/settings`) | `✓` | `R` | `R` | `✗` | `✗` | Đọc `ADMIN`, `MANAGER`, `ACCOUNTANT` |
| Sửa cấu hình (`PUT /api/settings/{key}`) | `✓` | `✗` | `✗` | `✗` | `✗` | Chỉ `ADMIN` |
| **Dashboard & Báo cáo** | | | | | | |
| `GET /api/dashboard/admin` | `✓` | `✓` | `✗` | `✗` | `✗` | |
| `GET /api/dashboard/accountant` | `✓` | `✗` | `✓` | `✗` | `✗` | |
| `GET /api/dashboard/technician` | `✗` | `✗` | `✗` | `✓` | `✗` | `@PreAuthorize("hasRole('TECHNICIAN')")` |
| `GET /api/dashboard/resident` | `✗` | `✗` | `✗` | `✗` | `✓` | `@PreAuthorize("hasRole('RESIDENT')")` |
| Báo cáo tài chính & Xuất CSV/XLSX | `✓` | `R` | `✓` | `✗` | `✗` | `GET /api/reports/*` |
| **Tòa nhà, Tầng, Căn hộ, Cư dân & Xe** | | | | | | |
| Xem danh sách tòa nhà (`GET /api/buildings`) | `R` | `R` | `R` | `R` | `R` | `isAuthenticated()` |
| Thêm / Sửa / Xóa Tòa nhà & Tầng | `✓` | `✓` | `✗` | `✗` | `✗` | `GET /floors` mở thêm `ACCOUNTANT` |
| Xem DS Căn hộ & Chi tiết căn hộ | `R` | `R` | `R` | `✗` | `✓ (Sở hữu)` | `RESIDENT` dùng `/my` hoặc `/{id}` bị kiểm IDOR |
| Thêm / Sửa / Xóa mềm Căn hộ | `✓` | `✓` | `✗` | `✗` | `✗` | |
| Tra cứu vị trí căn hộ (`lookup*`, `directory`) | `R` | `R` | `✗` | `✗` | `R` | Phục vụ cư dân gửi yêu cầu cư trú |
| Xem & CRUD Cư dân, Gán/Chuyển/Kết thúc | `✓` | `✓` | `✗` | `✗` | `✓ (Sở hữu)` | `RESIDENT` chỉ xem `/residents/me` hoặc `/{id}` của mình |
| Gửi kích hoạt tài khoản cho cư dân offline | `✓` | `✓` | `✗` | `✗` | `✗` | `POST /api/residents/{id}/send-activation` |
| Xem & CRUD Phương tiện (`vehicles`) | `✓` | `✓` | `R` | `✗` | `✓ (Sở hữu)` | `RESIDENT` xem `/my` và CRUD xe căn hộ mình |
| **Xác thực Cư trú, Lời mời & Hợp đồng** | | | | | | |
| Gửi/Sửa lại/Hủy yêu cầu cư trú online | `✗` | `✗` | `✗` | `✗` | `✓ (Sở hữu)` | `POST /residency-requests`, `PUT .../resubmit`, `POST .../cancel` |
| Xem DS & Duyệt/Yêu cầu thêm/Từ chối/Offline | `✓` | `✓` | `✗` | `✗` | `✗` | `/api/manager/residency-requests*` |
| Upload/Tải tài liệu hồ sơ cư trú | `✓` | `✓` | `✗` | `✗` | `✓ (Sở hữu)` | Check chủ sở hữu request |
| Gia hạn thuê / Kết thúc sở hữu / Quét quá hạn | `✓` | `✓` | `✗` | `✗` | `✗` | `/api/manager/tenancies*`, `/ownerships*` |
| Tạo / Hủy lời mời thành viên | `✓` | `✓` | `✗` | `✗` | `✓ (Sở hữu)` | Chủ hộ/cư dân chính căn hộ |
| Chấp nhận lời mời (`accept`) | `✗` | `✗` | `✗` | `✗` | `✓ (Được mời)` | Kiểm tra `matchesInvitee` |
| Xem, Tạo, Sửa, Verify, Reject, Extend, Terminate Hợp đồng | `✓` | `✓` | `✗` | `✗` | `✓ (Xem/Tải)` | `RESIDENT` chỉ gọi `/my`, `/{id}`, `/document/download` của mình |
| **Loại phí, Điện Nước, Hóa đơn & Thanh toán** | | | | | | |
| Xem danh mục Loại phí (`GET /api/fees`) | `R` | `R` | `R` | `✗` | `R` | |
| Tạo / Sửa Loại phí (`POST/PUT /api/fees`) | `✓` | `✗` | `✓` | `✗` | `✗` | `MANAGER` bị chặn `403` |
| Xem chỉ số, tổng quan, báo cáo, `.xlsx` điện nước | `R` | `R` | `R` | `✗` | `✓ (Xem /my)` | KTV dùng `/my-tasks` |
| Thiết lập kỳ ghi & Khóa/Mở khóa kỳ | `✓` | `✓` | `✗` | `✗` | `✗` | `@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")` — chú ý `ACCOUNTANT` bị chặn ở Controller! |
| Quản lý Biểu giá bậc thang (CRUD `/tariffs`) | `✓` | `R` | `✓` | `✗` | `✗` | `MANAGER` chỉ xem danh sách & lịch sử |
| Quét AI công tơ (`POST .../ai-scan`) | `✓` | `✓` | `✓` | `✓ (Giao)` | `✗` | KTV kiểm tra task được giao |
| Nộp chỉ số công tơ (`technician-submit`) | `✗` | `✗` | `✗` | `✓ (Giao)` | `✗` | `hasRole('TECHNICIAN')` |
| Lưu nháp hàng loạt & Xác nhận chốt chỉ số | `✓` | `✓` | `✓` | `✗` | `✗` | `batch` & `/{id}/confirm` |
| Phát hành hóa đơn từ chỉ số điện nước | `✓` | `✗` | `✓` | `✗` | `✗` | `generate-invoices` |
| Xem hóa đơn toàn tòa / hóa đơn căn hộ | `R` | `R` | `R` | `✗` | `✓ (Sở hữu)` | `RESIDENT` dùng `/my` và `/{id}` |
| Lập/Sửa/Hủy hóa đơn, Sinh hàng loạt, Quét quá hạn | `✓` | `✗` | `✓` | `✗` | `✗` | |
| Tải Hóa đơn PDF/PNG & Phiếu thu PDF | `✓` | `✓` | `✓` | `✗` | `✓ (Sở hữu)` | IDOR check trong `FinanceService` |
| Xem danh sách Giao dịch thanh toán | `R` | `R` | `R` | `✗` | `✗` | Cư dân xem thanh toán lồng trong chi tiết hóa đơn |
| Gửi chứng từ thanh toán (`POST /api/payments`) | `✓` | `✗` | `✓` | `✗` | `✓ (Chuyển khoản)` | `RESIDENT` bị khóa `BANK_TRANSFER` & không `autoConfirm` |
| Xác nhận / Từ chối thanh toán & CRUD TK Ngân hàng | `✓` | `✗` | `✓` | `✗` | `✗` | |
| **Phản ánh, Bảo trì & Trợ lý AI** | | | | | | |
| Tạo phản ánh (Thủ công & AI Assistant) + Đánh giá | `✗` | `✗` | `✗` | `✗` | `✓ (Sở hữu)` | `@PreAuthorize("hasRole('RESIDENT')")` |
| Xem danh sách phản ánh (`GET /api/complaints`) | `✓` | `✓` | `✗` | `✗` | `✓ (Sở hữu)` | KTV xem qua `/complaint-assignments/my-tasks` |
| Xem chi tiết, Bình luận, Thêm ảnh phản ánh | `✓` | `✓` | `✗` | `✓ (Giao)` | `✓ (Sở hữu)` | `enforceReadAccess` trong `ComplaintService` |
| Xác nhận, Từ chối, Phân công, Đóng, Mở lại | `✓` | `✓` | `✗` | `✗` | `✗` | |
| Tiếp nhận, Trả lại việc & Cập nhật trạng thái xử lý | `✗` | `✗` | `✗` | `✓ (Giao)` | `✗` | `PATCH /status` gắn cứng `hasRole('TECHNICIAN')` |
| Xem Tài sản, Lịch & Ghi nhật ký bảo trì | `✓` | `✓` | `✗` | `✓` | `✗` | Chỉ `ADMIN`/`MANAGER` tạo/sửa Asset & Schedule |
| Hỏi Trợ lý AI HomeHub (`/api/ai/assistant/ask`) | `✓` | `✓` | `✓` | `✓` | `✓` | Dữ liệu context cô lập chặt theo vai trò |
| AI Phân tích phản ánh (`/complaints/{id}/analyze`) | `✓` | `✓` | `✗` | `✓ (Giao)` | `✗` | Check KTV được phân công trên phản ánh |
| **Thông báo, Tài liệu, Chat & Google Sheets** | | | | | | |
| Tạo Bảng tin (`POST /api/announcements`) | `✓` | `✓` | `✗` | `✗` | `✗` | |
| Xem Bảng tin & Quản lý Thông báo cá nhân | `✓` | `✓` | `✓` | `✓` | `✓` | Lọc theo `targetType`/`userId` |
| Xem & Tải Tài liệu tòa nhà (`GET /api/documents*`) | `✓` | `✓` | `R (Công khai)` | `R (Công khai)` | `R (Công khai)` | Nháp chỉ hiện cho `ADMIN`, `MANAGER` |
| Upload / Xóa Tài liệu tòa nhà | `✓` | `✓` | `✗` | `✗` | `✗` | |
| Chat REST & WebSocket STOMP (`/api/chat/*`, `/ws-chat`) | `✓` | `✓` | `✓` | `✓` | `✓` | Kiểm tra thành viên phòng, `isBanned`, `isRestricted`, `memberRole`, `ChatUserBlock` |
| Google Sheets: Config, Test, Ensure tabs, Retry, Resolve | `✓` | `✗` | `✗` | `✗` | `✗` | Chỉ `ADMIN` |
| Google Sheets: Inspect, Sync, Import Preview/Apply, Logs | `✓` (20) | `✓` (13) | `✓` (7) | `✓` (5) | `✗` | Lọc module theo `GoogleSheetsMappingService` |
| Google Sheets: Xem xung đột (`conflicts`) | `✓` | `✓` | `✗` | `✗` | `✗` | Chỉ `ADMIN` được resolve |
| Kiểm tra sức khỏe Tích hợp (`/api/integrations/*`) | `✓` | `✗` | `✗` | `✗` | `✗` | Chỉ `ADMIN` (chưa nối UI Frontend) |
| Upload ảnh chung (`POST /api/files/upload`) | `✓` | `✓` | `✓` | `✓` | `✓` | `isAuthenticated()` |

---

## 3. Cơ chế Kiểm soát Sở hữu Dữ liệu (IDOR Prevention) tại Service

HomeHub không chỉ kiểm tra vai trò (RBAC) ở Controller mà thực thi **chống truy cập trái phép theo ID đối tượng (IDOR)** trong từng Service:

1. **Căn hộ & Cư dân (`BuildingService`)**:
   - `requireResidentApartmentAccess(userId, apartmentId)`: Kiểm tra User có hồ sơ `Resident` liên kết và tồn tại bản ghi `ACTIVE` trong `apartment_residents` hoặc `apartment_owners` cho đúng `apartmentId`.
   - `getResidentById(id)`: Nếu caller là `RESIDENT` (không phải `ADMIN`/`MANAGER`), bắt buộc `resident.getUser().getId().equals(currentUserId)`.
2. **Tài chính (`FinanceService`)**:
   - `getInvoiceById`, `createPayment`, `exportInvoicePdf`, `exportInvoicePng`, `exportPaymentReceiptPdf`: Khi `isResidentOnly()` = true (`RESIDENT` không kiêm staff role), đều gọi `buildingService.requireResidentApartmentAccess(userId, invoice.getApartment().getId())`.
   - `createPayment`: ép buộc `PaymentMethod.BANK_TRANSFER` và bỏ qua mọi cờ `autoConfirm` nếu người gọi là cư dân.
3. **Phản ánh (`ComplaintService`)**:
   - `searchComplaints`: Nếu `isResidentOnly()`, cưỡng bức lọc theo `residentId` hoặc căn hộ active của cư dân.
   - `enforceReadAccess(complaint)`: Chỉ cho qua nếu là `ADMIN`/`MANAGER`, `TECHNICIAN` có bản ghi trong `complaint_assignments`, hoặc `RESIDENT` là người tạo hoặc thuộc căn hộ của phản ánh.
   - `acceptTask`, `returnTask`, `updateStatusByTechnician`: Khớp `assignment.getTechnician().getId().equals(currentUserId)` và `assignment.isCurrent() == true`.
   - `submitRating`: Khớp `complaint.getResident().getId().equals(currentResidentId)`.
4. **Hợp đồng & Cư trú (`ContractService`, `ResidencyVerificationService`)**:
   - `ContractService.enforceReadAccess`: `RESIDENT` chỉ xem/tải được hợp đồng nếu là `signerResident` hoặc `ApartmentOwner` active của căn hộ đó.
   - `ResidencyVerificationService`: `ResidencyRequest` chỉ cho người tạo (cư dân `resident.id` hoặc `submittedByUser.id`) xem chi tiết, upload tài liệu, resubmit, cancel hoặc tải document của chính request đó; lời mời `acceptInvitation` kiểm tra `matchesInvitee` (SĐT/email/user).
5. **Chat & WebSocket (`ChatRoomService`, `ChatMessageService`, `WebSocketAuthChannelInterceptor`)**:
   - STOMP `SUBSCRIBE /topic/chat.room.{roomId}` xác thực tại tầng Channel Interceptor rằng user là thành viên `isActive = true` và `isBanned = false` trước khi cho phép nghe kênh phòng chat.
   - REST tải file đính kèm `GET /api/chat/attachments/{attachmentId}/download` kiểm tra membership trên `att.getRoomId()`, trạng thái thu hồi/xóa mềm và quyền moderator/sender trên sửa/xóa/thu hồi/ghim.
6. **Trợ lý AI (`HomeHubAiService`)**:
   - Context dữ liệu nạp vào prompt cho `RESIDENT` chỉ truy vấn `myApartments`, `myInvoices`, `myReadings`, `myVehicles`, `myComplaints`, `myContracts` và `searchVisibleAnnouncements`. Không bao giờ nạp danh sách cư dân/hóa đơn căn hộ khác hay PII hệ thống.

---

<!-- SOURCE: docs/system-analysis-design/05-use-case-specification.md -->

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

---

<!-- SOURCE: docs/system-analysis-design/06-module-analysis.md -->

# 06. PHÂN TÍCH NGHIỆP VỤ CHI TIẾT TỪNG MODULE (22 MODULE ĐỘC LẬP)

Tài liệu phân tích riêng rẽ toàn bộ **22 module thực tế** đang tồn tại trong mã nguồn HomeHub theo đúng chuẩn 12 mục, **không gộp các module có nghiệp vụ khác nhau**.

---

## Module 1: Xác thực & Quản lý Phiên (`Authentication & Session`)
1. **Mục đích:** Đăng nhập, tự đăng ký tài khoản cư dân, quên/đặt lại/đổi mật khẩu, phát hành và xoay vòng JWT Access/Refresh Token đa nền tảng (Web Cookie & Android SecureStorage).
2. **Actor:** Guest, Mọi User đã đăng nhập (`AUTH`).
3. **Chức năng:** Login, Register, Forgot Password, Reset Password, Refresh Token, Logout, Change Password, Get Current Profile (`/me`).
4. **Dữ liệu đầu vào:** `LoginRequest`, `RegisterRequest`, `ForgotPasswordRequest`, `ResetPasswordRequest`, `ChangePasswordRequest`, `RefreshTokenRequest` / cookie `bc_refresh_token`, header `X-Client-Platform`.
5. **Dữ liệu đầu ra:** `AuthResponse` (`accessToken`, `expiresIn`, `refreshToken` cho native, `user`), HTTP `Set-Cookie`.
6. **Quy trình nghiệp vụ:** Xác thực BCrypt → kiểm tra `UserStatus != LOCKED` → tạo `RefreshToken` DB + JWT Access/Refresh → lưu cookie hoặc trả body (native) → xoay vòng mỗi lần `/refresh` → thu hồi toàn bộ khi đổi/reset mật khẩu.
7. **Quy tắc nghiệp vụ:** `BR-037`, `BR-039`, `BR-040`, `BR-042`.
8. **Quan hệ module khác:** Liên kết `Resident` khi tự đăng ký; cập nhật thành viên chat qua `User`; cung cấp `CustomUserDetails` cho mọi module và WebSocket.
9. **API liên quan:** `AuthController` (`/api/auth/login`, `/register`, `/forgot-password`, `/reset-password`, `/refresh`, `/logout`, `/change-password`, `/me`).
10. **Entity & Bảng DB:** `users`, `roles`, `user_roles`, `refresh_tokens`, `password_reset_tokens`, `residents`.
11. **Quyền truy cập:** Public cho login/register/forgot/reset/refresh/logout; Authenticated cho change-password và `/me`.
12. **Trạng thái hoàn thiện:** **[Đã triển khai & kiểm chứng]** trên test cục bộ (`AuthIntegrationTest`, Playwright E2E). Gửi email SMTP thực tế phụ thuộc biến `MAIL_*` nên thuộc nhóm **[Đã triển khai – chưa kiểm chứng live]**; `authApi.me()` chưa được trang FE nào chủ động gọi ngoài `AuthContext`.

---

## Module 2: Quản lý Người dùng, Vai trò & Cấu hình Hệ thống (`User, Role, Settings & Audit`)
1. **Mục đích:** Quản trị danh sách tài khoản nhân sự/cư dân, khóa/mở khóa, phân vai trò, cấp reset password, cấu hình tham số tòa nhà và tra cứu nhật ký hoạt động.
2. **Actor:** `ADMIN` (chủ yếu), `MANAGER`/`ACCOUNTANT` (xem kỹ thuật viên / xem settings), `AUTH` (xem `/settings/public`).
3. **Chức năng:** Tìm kiếm/tạo/sửa user, đổi status, gán role, phát hành reset link, liệt kê kỹ thuật viên, xem/sửa `SystemSetting`, tra cứu `ActivityLog`.
4. **Dữ liệu đầu vào:** `CreateUserRequest`, `UpdateUserRequest`, `UpdateStatusRequest`, `AssignRolesRequest`, `UpdateSettingRequest`, filter `ActivityLog`.
5. **Dữ liệu đầu ra:** `UserResponse`, `RoleResponse`, `SystemSettingDto`, `ActivityLogResponse`.
6. **Quy trình nghiệp vụ:** Tạo user → gán `UserRole` → đồng bộ `Resident` (nếu có `RESIDENT`) và đồng bộ `ChatMember`; ghi `ActivityLog` ở mọi thao tác trọng yếu.
7. **Quy tắc nghiệp vụ:** `BR-037`–`BR-041`, `BR-085`.
8. **Quan hệ module khác:** Tất cả module nghiệp vụ đều gọi `ActivityLogService.log(...)`; `FinanceService`, `ContractService`, `FileStorageService` đọc `SettingService`.
9. **API liên quan:** `UserController` (`/api/users*`, `/api/roles`, `/api/activity-logs`, `/api/settings*`).
10. **Entity & Bảng DB:** `users`, `roles`, `user_roles`, `system_settings`, `activity_logs`, `residents`.
11. **Quyền truy cập:** Toàn quyền quản trị `ADMIN`; `/users/technicians` mở thêm `MANAGER`; `/settings` đọc mở thêm `MANAGER`/`ACCOUNTANT`; `/settings/public` mở cho mọi user.
12. **Trạng thái hoàn thiện:** **[Đã triển khai & kiểm chứng]**. Lưu ý nhỏ: `GET /api/roles` chưa gọi ở UI và `PATCH /api/users/{id}/status` thiếu `@Valid`.

---

## Module 3: Dashboard & Báo cáo Tài chính (`Dashboard & Financial Reports`)
1. **Mục đích:** Tổng hợp KPI vận hành theo đúng vai trò (`ADMIN`/`MANAGER`, `ACCOUNTANT`, `TECHNICIAN`, `RESIDENT`) và báo cáo tài chính/xuất CSV/Excel.
2. **Actor:** Tất cả 5 vai trò.
3. **Chức năng:** Dashboard theo 4 nhóm vai trò, báo cáo tài chính theo tháng/năm, xuất danh sách hóa đơn `.csv` và `.xlsx`.
4. **Dữ liệu đầu vào:** `year`, `month` (tùy chọn).
5. **Dữ liệu đầu ra:** `AdminDashboardDto`, `AccountantDashboardDto`, `TechnicianDashboardDto`, `ResidentDashboardDto`, binary CSV/XLSX.
6. **Quy trình nghiệp vụ:** Tổng hợp count & sum từ `ApartmentRepository`, `InvoiceRepository`, `PaymentRepository`, `ComplaintRepository`, `ResidencyRequestRepository`, `UtilityMeterReadingRepository`, `MaintenanceScheduleRepository`.
7. **Quy tắc nghiệp vụ:** Chỉ thống kê số liệu thuộc phạm vi vai trò; cư dân chỉ tổng hợp từ căn hộ của mình.
8. **Quan hệ module khác:** Phụ thuộc dữ liệu từ Building, Finance, Complaint, Maintenance, Residency, Utility.
9. **API liên quan:** `DashboardReportController` (`/api/dashboard/*`, `/api/reports/financial`, `/api/reports/invoices/export`, `/api/reports/invoices/export-xlsx`).
10. **Entity & Bảng DB:** Đọc tổng hợp từ `apartments`, `residents`, `invoices`, `payments`, `complaints`, `complaint_assignments`, `residency_requests`, `utility_meter_readings`, `maintenance_schedules`.
11. **Quyền truy cập:** `/dashboard/admin` (`ADMIN`,`MANAGER`), `/dashboard/accountant` (`ADMIN`,`ACCOUNTANT`), `/dashboard/technician` (`TECHNICIAN`), `/dashboard/resident` (`RESIDENT`), `/reports/*` (`ADMIN`,`MANAGER`,`ACCOUNTANT`).
12. **Trạng thái hoàn thiện:** **[Đã triển khai & kiểm chứng]**.

---

## Module 4: Quản lý Tòa nhà & Tầng (`Building & Floor Management`)
1. **Mục đích:** Thiết lập cấu trúc vật lý chung cư gồm các tòa nhà và các tầng lầu.
2. **Actor:** `ADMIN`, `MANAGER` (CRUD), `ACCOUNTANT` (xem tầng), `ALL AUTH` (xem tòa nhà).
3. **Chức năng:** Danh sách tòa nhà, tạo/sửa/xóa tòa nhà, danh sách tầng theo tòa, tạo/sửa/xóa tầng, xem căn hộ thuộc tầng.
4. **Dữ liệu đầu vào:** `BuildingRequest`, `FloorRequest`.
5. **Dữ liệu đầu ra:** `BuildingResponse`, `FloorResponse`, `ApartmentResponse`.
6. **Quy trình nghiệp vụ:** Tạo tòa → tạo tầng (`floorNumber >= 1`) → xóa chỉ khi không còn dữ liệu con ràng buộc → đồng bộ phòng chat tòa/tầng.
7. **Quy tắc nghiệp vụ:** `BR-001`–`BR-004`.
8. **Quan hệ module khác:** Cha của `Apartment`, `BuildingAsset`, `ChatRoom`; đồng bộ Google Sheets `BUILDINGS`, `FLOORS`.
9. **API liên quan:** `BuildingController` (`/api/buildings*`, `/api/floors*`).
10. **Entity & Bảng DB:** `buildings`, `floors`.
11. **Quyền truy cập:** Tạo/Sửa/Xóa: `ADMIN`, `MANAGER`; Xem tầng: `ADMIN`, `MANAGER`, `ACCOUNTANT`; Xem tòa: `authenticated()`.
12. **Trạng thái hoàn thiện:** **[Đã triển khai & kiểm chứng]**.

---

## Module 5: Quản lý Căn hộ (`Apartment Management`)
1. **Mục đích:** Quản lý thông tin đơn vị căn hộ, diện tích, số phòng, trạng thái sử dụng và tra cứu vị trí.
2. **Actor:** `ADMIN`, `MANAGER` (CRUD), `ACCOUNTANT` (xem), `RESIDENT` (xem căn hộ mình & tra cứu khi đăng ký cư trú).
3. **Chức năng:** Phân trang/lọc căn hộ, tạo/sửa/xóa mềm căn hộ, xem chi tiết kèm cư dân/chủ hộ, `/my`, `/directory`, `/lookup`, `/lookup-by-location`.
4. **Dữ liệu đầu vào:** `ApartmentRequest` (`floorNumber`, `apartmentNumber`, `apartmentCode`, `area`, `roomCount`, `status`).
5. **Dữ liệu đầu ra:** `ApartmentResponse`, `ApartmentLookupDto`, `ApartmentDirectoryItemDto`.
6. **Quy trình nghiệp vụ:** Tự sinh `apartmentCode` nếu trống → kiểm tra duy nhất slot chưa xóa mềm → cho phép xóa mềm nếu không có cư trú/sở hữu active.
7. **Quy tắc nghiệp vụ:** `BR-007`–`BR-011`.
8. **Quan hệ module khác:** Liên kết trung tâm với hầu hết các module (Cư trú, Hợp đồng, Xe, Hóa đơn, Điện nước, Phản ánh, Chat).
9. **API liên quan:** `BuildingController` (`/api/apartments*`), `ResidencyController` (`/api/apartments/directory`, `/lookup*`).
10. **Entity & Bảng DB:** `apartments` (kế thừa/có `deleted_at`).
11. **Quyền truy cập:** CRUD `ADMIN`/`MANAGER`; Đọc `ADMIN`/`MANAGER`/`ACCOUNTANT`; Cư dân kiểm tra IDOR qua `requireResidentApartmentAccess`.
12. **Trạng thái hoàn thiện:** **[Đã triển khai & kiểm chứng]**.

---

## Module 6: Quản lý Cư dân & Quan hệ Cư trú / Sở hữu (`Resident & Residency Operations`)
1. **Mục đích:** Quản lý danh mục nhân khẩu `Resident` và vòng đời ở/sở hữu trực tiếp tại căn hộ (gán, chuyển căn, kết thúc cư trú, gia hạn thuê, kết thúc sở hữu, kích hoạt tài khoản).
2. **Actor:** `ADMIN`, `MANAGER`, `RESIDENT` (xem `/me` và căn hộ của mình `/me/apartments`).
3. **Chức năng:** CRUD Resident, Assign vào căn hộ, End Residency, Move Apartment, Renew Tenancy, End Ownership, Expire Overdue Tenancies, Send Activation.
4. **Dữ liệu đầu vào:** `ResidentRequest`, `AssignResidentRequest`, `EndResidencyRequest`, `MoveApartmentRequest`, `RenewTenancyRequest`, `EndOwnershipRequest`.
5. **Dữ liệu đầu ra:** `ResidentResponse`, `ResidencyItemDto`, `ApartmentOwnerDto`, `MyApartmentOverviewDto`.
6. **Quy trình nghiệp vụ:** Gán cư trú → chuyển căn hộ sang `OCCUPIED` → đồng bộ chat căn hộ/tầng → khi kết thúc hoặc chuyển đi thì đóng bản ghi cũ, tắt xe liên quan nếu hết cư trú, trả căn hộ về `EMPTY` nếu không còn ai.
7. **Quy tắc nghiệp vụ:** `BR-015`–`BR-018`, `BR-022`.
8. **Quan hệ module khác:** Kết nối `User`, `Apartment`, `Vehicle`, `ChatRoom`, `Contract`, `GoogleSheets` (`RESIDENTS`, `APARTMENT_RELATIONSHIPS`).
9. **API liên quan:** `BuildingController` (`/api/residents*`), `ResidencyController` (`/api/residents/me/apartments`, `/residents/{id}/send-activation`, `/manager/tenancies/*`, `/manager/ownerships/*`).
10. **Entity & Bảng DB:** `residents`, `apartment_residents`, `apartment_owners`.
11. **Quyền truy cập:** Quản trị `ADMIN`, `MANAGER`; Cá nhân `RESIDENT` (chặn IDOR xem hồ sơ người khác).
12. **Trạng thái hoàn thiện:** **[Đã triển khai & kiểm chứng]**.

---

## Module 7: Xác thực Cư trú & Lời mời Thành viên (`Residency Verification & Invitations`)
1. **Mục đích:** Tiếp nhận, thẩm định hồ sơ đăng ký cư trú online kèm giấy tờ chứng minh; tiếp nhận hồ sơ tại quầy offline; và mời thành viên/người ở ghép vào căn hộ.
2. **Actor:** `RESIDENT`, `ADMIN`, `MANAGER`.
3. **Chức năng:** Nộp yêu cầu online, upload/download giấy tờ (`ResidencyDocument`), yêu cầu bổ sung, nộp lại, hủy, phê duyệt/từ chối, nhập hồ sơ offline, tạo/chấp nhận/hủy lời mời (`ResidentInvitation`).
4. **Dữ liệu đầu vào:** `CreateResidencyRequest`, `ResubmitResidencyRequest`, `OfflineResidencyRequest`, `RequestMoreInfoRequest`, `RejectResidencyRequest`, `CreateInvitationRequest`, `MultipartFile`.
5. **Dữ liệu đầu ra:** `ResidencyRequestResponse`, `ResidencyDocumentDto`, `InvitationResponse`.
6. **Quy trình nghiệp vụ:** Resident nộp yêu cầu + upload file → BQL thẩm định (`approve` / `request-more-info` / `reject`) → nếu `approve` tự sinh `ApartmentOwner`/`ApartmentResident` và đồng bộ chat; hoặc chủ hộ mời thành viên → người được mời bấm `accept`.
7. **Quy tắc nghiệp vụ:** `BR-017`, `BR-019`–`BR-021`.
8. **Quan hệ module khác:** Tạo/cập nhật dữ liệu cho Module 6 (`ApartmentOwner`, `ApartmentResident`), sử dụng `FileStorageService` (private storage), `NotificationService`.
9. **API liên quan:** `ResidencyController` (`/api/residency-requests*`, `/api/residency-documents/*`, `/api/residents/me/invitations*`, `/api/manager/residency-requests*`).
10. **Entity & Bảng DB:** `residency_requests`, `residency_documents`, `resident_invitations`.
11. **Quyền truy cập:** Thẩm định & Offline: `ADMIN`/`MANAGER`; Gửi/Bổ sung/Hủy yêu cầu & Accept mời: `RESIDENT`; Tạo/Hủy mời & Tải tài liệu: `ADMIN`/`MANAGER`/`RESIDENT` (kèm IDOR check).
12. **Trạng thái hoàn thiện:** **[Đã triển khai & kiểm chứng]**.

---

## Module 8: Quản lý Hợp đồng Căn hộ (`Apartment Contract Management`)
1. **Mục đích:** Quản lý vòng đời hợp đồng mua bán, cho thuê và dịch vụ căn hộ, lưu bản scan/PDF bảo mật, xác minh tạo quyền sở hữu/cư trú và cảnh báo hết hạn.
2. **Actor:** `ADMIN`, `MANAGER`, `RESIDENT` (xem hợp đồng liên quan & upload/tải tài liệu của mình — lưu ý Controller `/document` POST giới hạn `ADMIN`/`MANAGER`, `RESIDENT` tải về qua `/document/download`).
3. **Chức năng:** CRUD hợp đồng (`DRAFT`/`PENDING`), upload/download file hợp đồng, xác minh (`verify`), yêu cầu bổ sung, từ chối, gia hạn (`extend`), chấm dứt (`terminate`), bảng tổng hợp cảnh báo (`alerts-summary`).
4. **Dữ liệu đầu vào:** `SaveContractRequest`, `VerifyContractRequest`, `ExtendContractRequest`, `ReasonRequest`, file PDF/ảnh.
5. **Dữ liệu đầu ra:** `ContractResponse` (kèm `ContractHistoryDto`), `ContractAlertSummaryDto`, binary file.
6. **Quy trình nghiệp vụ:** Soạn/nhập hợp đồng → đính kèm file → BQL xác minh (`ACTIVE`) tự liên kết `ApartmentOwner`/`ApartmentResident` → theo dõi hết hạn tự động qua cron `runContractExpiryAndAlertSweep` → gia hạn hoặc chấm dứt (đóng cư trú & tắt xe).
7. **Quy tắc nghiệp vụ:** `BR-029`–`BR-034`.
8. **Quan hệ module khác:** Tự động cập nhật `ApartmentOwner`, `ApartmentResident`, `Apartment`, `Vehicle`, `Notification`, `GoogleSheets` (`CONTRACTS`).
9. **API liên quan:** `ContractController` (`/api/contracts*`).
10. **Entity & Bảng DB:** `apartment_contracts`, `contract_histories`.
11. **Quyền truy cập:** Toàn quyền quản lý `ADMIN`, `MANAGER`; `RESIDENT` chỉ gọi `/my`, `/{id}`, `/{id}/document/download` nếu là `signerResident` hoặc `ApartmentOwner` active.
12. **Trạng thái hoàn thiện:** **[Đã triển khai & kiểm chứng]** (`contracts-invoices-sheets.spec.mjs`, `ContractServiceTest`). *Lưu ý nhỏ:* Frontend `ContractsPage residentMode` có nút gọi upload document nhưng Backend `POST /api/contracts/{id}/document` chỉ mở `@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")`.

---

## Module 9: Quản lý Phương tiện (`Vehicle Management`)
1. **Mục đích:** Quản lý xe máy, ô tô và phương tiện khác đăng ký tại các căn hộ để kiểm soát ra vào và tính phí gửi xe hàng tháng.
2. **Actor:** `ADMIN`, `MANAGER`, `ACCOUNTANT` (xem danh sách), `RESIDENT` (quản lý xe căn hộ mình).
3. **Chức năng:** Lọc/tìm kiếm xe, xem `/my`, đăng ký xe mới, sửa thông tin, ngừng hoạt động xe (`DELETE`).
4. **Dữ liệu đầu vào:** `VehicleRequest` (`apartmentId`, `vehicleType`, `licensePlate`, `brand`, `model`, `color`).
5. **Dữ liệu đầu ra:** `VehicleResponse`.
6. **Quy trình nghiệp vụ:** Kiểm tra quyền căn hộ (nếu `RESIDENT`) + kiểm tra trùng biển số active → lưu `Vehicle` (`ACTIVE`) → phát sự kiện đồng bộ Sheets → khi xóa chuyển `VehicleStatus.INACTIVE`.
7. **Quy tắc nghiệp vụ:** `BR-023`.
8. **Quan hệ module khác:** Đầu vào tính phí `PER_VEHICLE` trong `FinanceService`; bị tự động vô hiệu hóa khi `ContractService`/`ResidencyVerificationService` chấm dứt cư trú; đồng bộ `VEHICLES`.
9. **API liên quan:** `VehicleController` (`/api/vehicles*`).
10. **Entity & Bảng DB:** `vehicles`.
11. **Quyền truy cập:** Xem toàn bộ: `ADMIN`, `MANAGER`, `ACCOUNTANT`; Thêm/Sửa/Xóa: `ADMIN`, `MANAGER`, `RESIDENT` (IDOR check căn hộ).
12. **Trạng thái hoàn thiện:** **[Đã triển khai & kiểm chứng]**.

---

## Module 10: Quản lý Loại phí (`Fee Type Management`)
1. **Mục đích:** Định nghĩa các đầu mục phí, đơn vị tính, đơn giá mặc định và phương pháp tính (`FIXED`, `PER_SQM`, `PER_VEHICLE`, `USAGE`).
2. **Actor:** `ADMIN`, `ACCOUNTANT` (tạo/sửa); `MANAGER`, `RESIDENT` (chỉ đọc).
3. **Chức năng:** Liệt kê danh mục phí (tất cả hoặc `onlyActive`), tạo mới, cập nhật đơn giá/trạng thái active.
4. **Dữ liệu đầu vào:** `FeeTypeRequest`.
5. **Dữ liệu đầu ra:** `FeeTypeResponse`.
6. **Quy trình nghiệp vụ:** Khai báo loại phí chuẩn cho toàn tòa nhà (Service/Parking/Utility/Other) → đồng bộ Google Sheets (`FEE_TYPES`) → làm mẫu khi sinh hóa đơn hàng loạt.
7. **Quy tắc nghiệp vụ:** `BR-044`.
8. **Quan hệ module khác:** Được tham chiếu bởi `InvoiceItem`; đồng bộ Google Sheets `FEE_TYPES`.
9. **API liên quan:** `FinanceController` (`/api/fees`, `/api/fees/{id}`).
10. **Entity & Bảng DB:** `fee_types`.
11. **Quyền truy cập:** Đọc `ADMIN`, `MANAGER`, `ACCOUNTANT`, `RESIDENT`; Tạo/Sửa chỉ `ADMIN`, `ACCOUNTANT`.
12. **Trạng thái hoàn thiện:** **[Đã triển khai & kiểm chứng]**.

---

## Module 11: Quản lý Kỳ ghi, Biểu giá & Chỉ số Công tơ Điện/Nước + AI OCR (`Utility Metering & Tariffs`)
1. **Mục đích:** Quản lý kỳ ghi chỉ số hàng tháng (`UtilityBillingPeriod`), biểu giá cố định/bậc thang (`UtilityTariff`, `UtilityTariffTier`, `UtilityTariffHistory`), nhập/quét ảnh AI OCR và xác nhận chỉ số công tơ điện/nước (`UtilityMeterReading`).
2. **Actor:** `ADMIN`, `ACCOUNTANT`, `MANAGER`, `TECHNICIAN`, `RESIDENT`.
3. **Chức năng:** Tổng quan kỳ ghi, lập/khóa kỳ, CRUD biểu giá & xem lịch sử sửa giá, nhập chỉ số hàng loạt, AI Vision quét ảnh đồng hồ (`ai-scan`), kỹ thuật viên xem task & nộp số, kế toán xác nhận & tính tiền bậc thang, xuất báo cáo 6 tháng & Excel `.xlsx`, cư dân xem chỉ số của mình.
4. **Dữ liệu đầu vào:** `BillingPeriodRequest`, `TariffRequest`, `BatchMeterReadingRequest`, `TechnicianReadingRequest`, `ConfirmReadingRequest`, ảnh đồng hồ (`MultipartFile`).
5. **Dữ liệu đầu ra:** `UtilityOverviewDto`, `BillingPeriodResponse`, `TariffResponse`, `MeterReadingRowDto`, `AiMeterScanResponse`, `UtilityReportDto`, file `.xlsx`.
6. **Quy trình nghiệp vụ:** Tự sinh/thiết lập kỳ `OPEN` → tạo hàng chờ `NOT_RECORDED` → KTV chụp ảnh (`ai-scan`) & nộp (`technician-submit`) → Kế toán kiểm tra & `confirm` (tính bậc thang + VAT + phụ thu) → chờ xuất hóa đơn (`BILLED`). Cron tự tạo kỳ ngày 1, nhắc hạn & khóa khi tới `lockAt`.
7. **Quy tắc nghiệp vụ:** `BR-045`–`BR-047`.
8. **Quan hệ module khác:** Gọi `UtilityMeterAiService` (Gemini Vision); cấp dữ liệu `CONFIRMED` cho `FinanceService` xuất hóa đơn; đồng bộ `UTILITY_TARIFFS` và `UTILITY_METER_READINGS`.
9. **API liên quan:** `UtilityMeterController` (`/api/utility-readings/*`).
10. **Entity & Bảng DB:** `utility_billing_periods`, `utility_meter_readings`, `utility_tariffs`, `utility_tariff_tiers`, `utility_tariff_histories`.
11. **Quyền truy cập:** Chi tiết phân tầng Controller + Service theo từng vai trò (lưu ý `POST /periods` & `PATCH .../lock` hiện giới hạn `ADMIN`/`MANAGER` ở `@PreAuthorize`).
12. **Trạng thái hoàn thiện:** **[Đã triển khai & kiểm chứng]** (`utility-ai-billing.spec.mjs`). Kết nối Gemini Vision thật thuộc **[Đã triển khai – chưa kiểm chứng live]** (dùng mock/fallback trong test).

---

## Module 12: Quản lý Hóa đơn & Xuất Ấn phẩm (`Invoice Management & Document Export`)
1. **Mục đích:** Tạo, phát hành hàng loạt (theo `FeeType` hoặc từ chỉ số điện nước), cập nhật, hủy, đánh dấu quá hạn và xuất bản in PDF/PNG cho hóa đơn chung cư.
2. **Actor:** `ADMIN`, `ACCOUNTANT`, `MANAGER` (xem & tải), `RESIDENT` (xem & tải hóa đơn căn hộ mình).
3. **Chức năng:** Tìm kiếm/lọc hóa đơn, xem `/my`, xem chi tiết kèm `InvoiceItem` & `Payment`, tạo đơn lẻ, sinh hàng loạt (`generate-batch`), sinh từ điện nước (`generate-invoices`), sửa hóa đơn chưa thu tiền, hủy hóa đơn, quét quá hạn (`mark-overdue`), tải PDF (`OpenPDF`) & PNG (`PDFBox`).
4. **Dữ liệu đầu vào:** `CreateInvoiceRequest`, `UpdateInvoiceRequest`, `CancelInvoiceRequest`, `GenerateBatchInvoiceRequest`, `GenerateUtilityInvoicesRequest`.
5. **Dữ liệu đầu ra:** `InvoiceResponse`, `BatchInvoiceResultDto`, `byte[]` PDF/PNG.
6. **Quy trình nghiệp vụ:** Tổng hợp các dòng phí → lưu hóa đơn `UNPAID` + đánh dấu `UtilityMeterReading = BILLED` → thông báo cư dân → theo dõi `dueDate` chuyển `OVERDUE` lúc 00:15 hàng ngày.
7. **Quy tắc nghiệp vụ:** `BR-044`, `BR-048`–`BR-050`.
8. **Quan hệ module khác:** Nhận dữ liệu từ `Apartment`, `FeeType`, `Vehicle`, `UtilityMeterReading`; cung cấp công nợ cho `Payment`; đồng bộ `INVOICES`, `INVOICE_ITEMS`.
9. **API liên quan:** `FinanceController` (`/api/invoices*`), `DashboardReportController` (`/api/invoices/{id}/pdf`, `/api/invoices/{id}/png`), `UtilityMeterController` (`/api/utility-readings/generate-invoices`).
10. **Entity & Bảng DB:** `invoices`, `invoice_items`.
11. **Quyền truy cập:** Tạo/Sửa/Hủy/Sinh hàng loạt/Mark-overdue: `ADMIN`, `ACCOUNTANT`; Đọc/Tải PDF-PNG: `ADMIN`, `MANAGER`, `ACCOUNTANT`, `RESIDENT` (IDOR check).
12. **Trạng thái hoàn thiện:** **[Đã triển khai & kiểm chứng]**.

---

## Module 13: Quản lý Thanh toán & Tài khoản Thu hộ (`Payment & Bank Accounts`)
1. **Mục đích:** Ghi nhận giao dịch thanh toán tiền mặt/chuyển khoản, xác thực chứng từ chuyển khoản của cư dân, cập nhật công nợ hóa đơn, xuất biên lai PDF và cấu hình tài khoản ngân hàng tạo VietQR.
2. **Actor:** `ADMIN`, `ACCOUNTANT`, `MANAGER` (xem giao dịch & tài khoản ngân hàng), `RESIDENT` (gửi chứng từ chuyển khoản, xem TK ngân hàng, tải biên lai PDF).
3. **Chức năng:** Danh sách giao dịch, tạo thanh toán (có `autoConfirm` cho kế toán/admin), xác nhận/từ chối giao dịch, xuất phiếu thu PDF, CRUD `PaymentAccount`.
4. **Dữ liệu đầu vào:** `CreatePaymentRequest`, `RejectPaymentRequest`, `PaymentAccountRequest`.
5. **Dữ liệu đầu ra:** `PaymentResponse`, `PaymentAccountDto`, `byte[]` PDF receipt.
6. **Quy trình nghiệp vụ:** Khóa hóa đơn → kiểm tra rule trả góp & số dư khả dụng (trừ phần đang `PENDING`) + kiểm tra trùng mã giao dịch → tạo `Payment` `PENDING` → thông báo Kế toán → Kế toán `confirm` (cộng `paidAmount`, chuyển hóa đơn `PAID`/`PARTIALLY_PAID`) hoặc `reject` → phát sync `PAYMENTS` & `INVOICES`.
7. **Quy tắc nghiệp vụ:** `BR-051`–`BR-054`.
8. **Quan hệ module khác:** Trực tiếp cập nhật `Invoice`; đọc `SystemSetting` (`ALLOW_PARTIAL_PAYMENT`); đồng bộ `PAYMENTS`.
9. **API liên quan:** `FinanceController` (`/api/payments*`, `/api/payment-accounts*`), `DashboardReportController` (`/api/payments/{id}/receipt/pdf`).
10. **Entity & Bảng DB:** `payments`, `payment_accounts`.
11. **Quyền truy cập:** Duyệt/Từ chối/CRUD Bank Account: `ADMIN`, `ACCOUNTANT`; Tạo thanh toán & tải biên lai: `ADMIN`, `ACCOUNTANT`, `RESIDENT` (ràng buộc `BANK_TRANSFER` & IDOR căn hộ).
12. **Trạng thái hoàn thiện:** **[Đã triển khai & kiểm chứng]**.

---

## Module 14: Quản lý Phản ánh & Phân công Kỹ thuật (`Complaint & Assignment Workflow`)
1. **Mục đích:** Tiếp nhận phản ánh sự cố từ cư dân, xác nhận/từ chối, điều phối kỹ thuật viên, theo dõi SLA, cập nhật tiến độ sửa chữa, nghiệm thu đóng/mở lại, bình luận và đánh giá sao.
2. **Actor:** `RESIDENT`, `MANAGER`, `ADMIN`, `TECHNICIAN`.
3. **Chức năng:** Danh mục phản ánh, tạo mới, tìm kiếm/chi tiết, confirm/reject, phân công/chuyển người (`assign`), nhận việc/trả việc (`accept`/`return`), cập nhật trạng thái sửa (`IN_PROGRESS`/`WAITING_RESIDENT`/`RESOLVED`), close/reopen, bình luận, thêm ảnh, đánh giá 1–5 sao.
4. **Dữ liệu đầu vào:** `CreateComplaintRequest`, `ConfirmComplaintRequest`, `RejectComplaintRequest`, `AssignTechnicianRequest`, `UpdateComplaintStatusRequest`, `ReopenComplaintRequest`, `CreateCommentRequest`, `CreateRatingRequest`.
5. **Dữ liệu đầu ra:** `ComplaintResponse`, `AssignmentDto`, `CommentDto`, `RatingDto`, `CategoryResponse`.
6. **Quy trình nghiệp vụ:** `PENDING` → `CONFIRMED` → `ASSIGNED` → `IN_PROGRESS` (hoặc `WAITING_RESIDENT`) → `RESOLVED` → `CLOSED` (hoặc `REOPEN` → `IN_PROGRESS`), ghi nhận đầy đủ `ComplaintStatusHistory` và ảnh `BEFORE`/`AFTER_FIX`.
7. **Quy tắc nghiệp vụ:** `BR-064`–`BR-068`.
8. **Quan hệ module khác:** Cung cấp dữ liệu cho `HomeHubAiService` & `AiComplaintAssistantService`; nhắc SLA qua `ScheduledOperationsService`; đồng bộ `COMPLAINTS`, `TECHNICIAN_TASKS`.
9. **API liên quan:** `ComplaintController` (`/api/complaint-categories`, `/api/complaints*`, `/api/complaint-assignments*`, `/api/complaint-comments`, `/api/complaint-ratings`).
10. **Entity & Bảng DB:** `complaints`, `complaint_categories`, `complaint_attachments`, `complaint_assignments`, `complaint_comments`, `complaint_status_histories`, `complaint_ratings`.
11. **Quyền truy cập:** Theo từng hành động cụ thể ở Controller + `enforceReadAccess` trong `ComplaintService`.
12. **Trạng thái hoàn thiện:** **[Đã triển khai & kiểm chứng]**. *Lưu ý nhỏ:* `POST /api/complaints/{id}/attachments` có API riêng nhưng UI chủ yếu gửi ảnh kèm lúc `create`/`updateStatus`.

---

## Module 15: Trợ lý AI Tạo Phản ánh cho Cư dân (`AI Complaint Assistant`)
1. **Mục đích:** Giúp cư dân mô tả sự cố bằng ngôn ngữ tự nhiên; AI trò chuyện gạn lọc thông tin còn thiếu, nhận diện tình huống khẩn cấp, đề xuất danh mục/mức độ ưu tiên và tạo bản nháp phản ánh để cư dân xác nhận gửi 1 chạm.
2. **Actor:** `RESIDENT`, `GeminiLlmClient`.
3. **Chức năng:** Kiểm tra trạng thái AI (`status`), hội thoại từng lượt với nháp động (`chat`), xác nhận tạo phản ánh idempotent (`confirm`).
4. **Dữ liệu đầu vào:** `ChatRequest` (`conversationId`, `message`, `history`, `currentDraft`), `ConfirmAiComplaintRequest` (`clientRequestId`, thông tin phản ánh & ảnh).
5. **Dữ liệu đầu ra:** `StatusResponse`, `ChatResponse` (reply, updatedDraft, missingFields, safetyAlert), `ComplaintResponse`.
6. **Quy trình nghiệp vụ:** Cư dân nhắn tin → `AiComplaintAssistantService` kiểm tra an toàn khẩn cấp & gọi Gemini → trả nháp hợp nhất không ghi đè trường người dùng đã sửa tay → cư dân kiểm tra & bấm gửi `confirm` (kiểm tra `clientRequestId` tránh tạo trùng).
7. **Quy tắc nghiệp vụ:** `BR-069`.
8. **Quan hệ module khác:** Ủy quyền tạo bản ghi vào `ComplaintService.createAiAssistedComplaint`; dùng `BuildingService` lấy danh sách căn hộ cư dân.
9. **API liên quan:** `AiComplaintController` (`/api/ai/complaints/status`, `/chat`, `/confirm`).
10. **Entity & Bảng DB:** Ghi vào `complaints` (các trường `ai_generated`, `ai_summary`, `ai_suggested_category_code`, `ai_client_request_id`) và các bảng con của `complaints`.
11. **Quyền truy cập:** Chỉ `RESIDENT`.
12. **Trạng thái hoàn thiện:** **[Đã triển khai & kiểm chứng]** ở test mock/E2E (`ai-complaint.spec.mjs`). Giao tiếp Gemini API thật là **[Đã triển khai – chưa kiểm chứng live]**.

---

## Module 16: Trợ lý AI Tổng quát & Phân tích Phản ánh (`HomeHub AI Assistant`)
1. **Mục đích:** Trợ lý Hỏi-Đáp thông minh dùng dữ liệu sống (live DB) phân quyền chặt theo vai trò người hỏi, và công cụ AI phân tích hồ sơ phản ánh cho Ban quản lý & Kỹ thuật viên.
2. **Actor:** `AUTH` (Hỏi-Đáp), `ADMIN`/`MANAGER`/`TECHNICIAN` (Phân tích phản ánh), `GeminiLlmClient`.
3. **Chức năng:** Kiểm tra trạng thái AI, hỏi đáp ngữ cảnh (`ask`), phân tích chi tiết phản ánh kèm gợi ý trả lời cư dân (`complaints/{id}/analyze`).
4. **Dữ liệu đầu vào:** `AssistantAskRequest` (`question`, `history`), `complaintId`.
5. **Dữ liệu đầu ra:** `AssistantStatusResponse`, `AssistantAskResponse`, `ComplaintAnalysisResponse` (summary, suggestedPriority, suggestedCategoryCode, resolutionSteps, residentReplyDraft).
6. **Quy trình nghiệp vụ:** Kiểm tra `AiChatRateLimiter` → tổng hợp `knowledgeContext` phù hợp đúng vai trò người gọi → gọi Gemini → trả lời kèm câu trả lời fallback nếu chưa có key/mạng.
7. **Quy tắc nghiệp vụ:** `BR-070`.
8. **Quan hệ module khác:** Đọc dữ liệu từ `BuildingService`, `FinanceService`, `UtilityMeterService`, `ComplaintService`, `NotificationService`, `ContractService`, `VehicleService`.
9. **API liên quan:** `HomeHubAiController` (`/api/ai/assistant/status`, `/ask`, `/complaints/{id}/analyze`).
10. **Entity & Bảng DB:** Không có bảng riêng; đọc tổng hợp từ các bảng nghiệp vụ.
11. **Quyền truy cập:** `/status`, `/ask`: mọi vai trò; `/complaints/{id}/analyze`: `ADMIN`, `MANAGER`, `TECHNICIAN` (KTV phải được gán cho phản ánh).
12. **Trạng thái hoàn thiện:** **[Đã triển khai & kiểm chứng]** với mock/fallback (`homehub-ai-assistant.spec.mjs`). Gọi Gemini live thuộc **[Đã triển khai – chưa kiểm chứng live]**.

---

## Module 17: Quản lý Tài sản & Bảo trì Phòng ngừa (`Preventive Maintenance & Assets`)
1. **Mục đích:** Quản lý thiết bị kỹ thuật chung cư, mã QR thiết bị, lịch bảo trì định kỳ theo tần suất ngày và lưu nhật ký kiểm tra/chi phí bảo trì.
2. **Actor:** `ADMIN`, `MANAGER`, `TECHNICIAN`.
3. **Chức năng:** CRUD tài sản (`BuildingAsset`), CRUD lịch bảo trì (`MaintenanceSchedule`), xem & ghi nhật ký (`MaintenanceLog`), hiển thị mã QR trên UI.
4. **Dữ liệu đầu vào:** `AssetRequest`, `ScheduleRequest`, `LogRequest`.
5. **Dữ liệu đầu ra:** `AssetResponse`, `ScheduleResponse`, `LogResponse`.
6. **Quy trình nghiệp vụ:** Khai báo tài sản → lập lịch chu kỳ `frequencyDays` & gán kỹ thuật viên → cron 07:30 nhắc lịch đến hạn trong 3 ngày → KTV/BQL ghi nhật ký hoàn thành, tự động đẩy `nextDueDate = performedDate + frequencyDays`.
7. **Quy tắc nghiệp vụ:** `BR-071`.
8. **Quan hệ module khác:** Gắn `Building`, `User` (technician), `NotificationService`, đồng bộ Google Sheets `BUILDING_ASSETS` và `MAINTENANCE`.
9. **API liên quan:** `MaintenanceController` (`/api/maintenance/assets*`, `/schedules*`, `/logs*`).
10. **Entity & Bảng DB:** `building_assets`, `maintenance_schedules`, `maintenance_logs`.
11. **Quyền truy cập:** Đọc & Ghi nhật ký: `ADMIN`, `MANAGER`, `TECHNICIAN`; Tạo/Sửa tài sản & lịch: `ADMIN`, `MANAGER`.
12. **Trạng thái hoàn thiện:** **[Đã triển khai & kiểm chứng]** (`operations.spec.mjs`).

---

## Module 18: Bảng tin Thông báo & Thông báo Cá nhân (`Announcements & Notifications`)
1. **Mục đích:** Phát hành bản tin tòa nhà từ BQL và quản lý hộp thông báo cá nhân (Realtime sự kiện thanh toán, hóa đơn, phản ánh, hợp đồng, cư trú, bảo trì).
2. **Actor:** `ADMIN`, `MANAGER` (đăng bản tin), `AUTH` (đọc thông báo & đánh dấu đã đọc).
3. **Chức năng:** Tạo & lọc bản tin theo đối tượng (`ALL_RESIDENTS`, `ROLE`, `APARTMENT`), xem danh sách thông báo cá nhân, đếm số chưa đọc (`/unread-count`), đánh dấu đã đọc 1 cái hoặc tất cả.
4. **Dữ liệu đầu vào:** `CreateAnnouncementRequest`, `notificationId`.
5. **Dữ liệu đầu ra:** `AnnouncementResponse`, `NotificationResponse`, `{ unreadCount }`.
6. **Quy trình nghiệp vụ:** Khi đăng bản tin hoặc khi các service phát sự kiện nghiệp vụ → tạo bản ghi `notifications` cho từng `User` liên quan → Frontend poll 30s & hiển thị badge chuông / Android Local Notification.
7. **Quy tắc nghiệp vụ:** `BR-078`.
8. **Quan hệ module khác:** Được gọi bởi hầu hết các Service (Auth/Contract/Finance/Complaint/Utility/Maintenance/Residency); đồng bộ `ANNOUNCEMENTS` lên Google Sheets.
9. **API liên quan:** `CommunicationController` (`/api/announcements*`, `/api/notifications*`).
10. **Entity & Bảng DB:** `announcements`, `notifications`.
11. **Quyền truy cập:** Tạo thông báo tòa nhà: `ADMIN`, `MANAGER`; Đọc/Đánh dấu đã đọc: `authenticated()` (kiểm tra đúng user & đối tượng nhận).
12. **Trạng thái hoàn thiện:** **[Đã triển khai & kiểm chứng]**. *(Lưu ý nhỏ: `GET /api/announcements/{id}` chưa gọi trên UI).*

---

## Module 19: Kho Tài liệu & Nội quy Tòa nhà (`Building Documents`)
1. **Mục đích:** Lưu trữ và phân phối tài liệu nội quy, hướng dẫn PCCC, biểu mẫu cư trú, quy định thi công theo trạng thái xuất bản.
2. **Actor:** `ADMIN`, `MANAGER` (Quản lý), `ACCOUNTANT`, `TECHNICIAN`, `RESIDENT` (Xem & Tải bản công khai).
3. **Chức năng:** Upload tài liệu kèm metadata/trạng thái `published`, lọc theo `category`, tải về trực tiếp (`Resource`), xóa tài liệu.
4. **Dữ liệu đầu vào:** Multipart `file` + `title`, `category`, `description`, `contentSummary`, `published`.
5. **Dữ liệu đầu ra:** `BuildingDocumentService.DocumentDto`, file `Resource`.
6. **Quy trình nghiệp vụ:** BQL upload file vào `private-uploads/residency` → user thường chỉ thấy bản `published=true` → tải file (Web tải/mở tab, Android mở qua `HomeHubDocument.openDocument` hoặc Share).
7. **Quy tắc nghiệp vụ:** `BR-079`, `BR-085`.
8. **Quan hệ module khác:** Dùng `FileStorageService` (vùng private).
9. **API liên quan:** `BuildingDocumentController` (`/api/documents`, `/api/documents/{id}/download`, `DELETE /api/documents/{id}`).
10. **Entity & Bảng DB:** `building_documents`.
11. **Quyền truy cập:** Quản lý: `ADMIN`, `MANAGER`; Xem & Tải bản đã xuất bản: `authenticated()`.
12. **Trạng thái hoàn thiện:** **[Đã triển khai & kiểm chứng]**.

---

## Module 20: Chat Thời gian thực (`Realtime Chat`)
1. **Mục đích:** Kênh trao đổi tức thời đa chiều trong chung cư gồm phòng tự động theo cơ cấu tổ chức, chat 1-1, nhóm tự tạo, kèm đính kèm file, ghim, trích dẫn, sửa/thu hồi/xóa, đọc tin nhắn và kiểm duyệt.
2. **Actor:** Mọi tài khoản đã đăng nhập (`AUTH`).
3. **Chức năng:** Quản lý danh sách phòng, tạo phòng Direct 1-1 / Custom Group, đổi tên/avatar nhóm, thêm/xóa/phân quyền (`OWNER`/`ADMIN`/`MEMBER`), cấm (`ban`)/bỏ cấm/hạn chế (`restrict`), chặn 1-1 (`block`), gửi/sửa/xóa/thu hồi/ghim tin nhắn, gửi đa file đính kèm, đánh dấu đã đọc/chưa đọc, tìm danh bạ, kết nối STOMP WebSocket.
4. **Dữ liệu đầu vào:** `CreateDirectRoomRequest`, `CreateCustomGroupRequest`, `UpdateRoomRequest`, `SendChatMessageRequest`, `EditChatMessageRequest`, `MultipartFile[]`, STOMP frames.
5. **Dữ liệu đầu ra:** `ChatRoomDto`, `ChatMessagePageDto`, `ChatMessageDto`, `ChatMemberDto`, `ChatPinnedMessageDto`, `ChatUserBlockDto`, `Resource` đính kèm, STOMP events.
6. **Quy trình nghiệp vụ:** Đồng bộ membership tự động qua `ChatMembershipSyncService` → client kết nối `/ws-chat` (JWT xác thực ở `CONNECT` và check quyền phòng ở `SUBSCRIBE`) → gửi tin qua STOMP `/app/chat/rooms/{id}/send` (hoặc REST fallback) qua `ChatRateLimiter` → broadcast tới `/topic/chat.room.{roomId}`.
7. **Quy tắc nghiệp vụ:** `BR-080`–`BR-083`.
8. **Quan hệ module khác:** Lắng nghe thay đổi từ `UserService`, `BuildingService`, `ResidencyVerificationService`, `ContractService`; dùng `FileStorageService` (`private-uploads/chat`).
9. **API liên quan:** `ChatController` (`/api/chat/*`) & `ChatWebSocketController` (`/ws-chat`, `/app/chat/*`).
10. **Entity & Bảng DB:** `chat_rooms`, `chat_members`, `chat_messages`, `chat_message_attachments`, `chat_message_reads`, `chat_pinned_messages`, `chat_user_blocks`.
11. **Quyền truy cập:** `authenticated()` + kiểm soát chặt thành viên phòng, `isBanned`, `isRestricted`, `memberRole`, `ChatUserBlock` ở cả REST và WebSocket Interceptor.
12. **Trạng thái hoàn thiện:** **[Đã triển khai & kiểm chứng]** (`ChatServiceIntegrationTest`).

---

## Module 21: Đồng bộ Google Sheets Hai chiều & Kiểm tra Tích hợp (`Google Sheets Sync & Integration Health`)
1. **Mục đích:** Đồng bộ dữ liệu hai chiều giữa DB HomeHub và Google Sheets cho **20 module nghiệp vụ** với hàng đợi bất đồng bộ, phát hiện/giải quyết xung đột và giám sát sức khỏe tích hợp.
2. **Actor:** `ADMIN` (cấu hình, test, ensure tabs, retry, resolve conflicts, xem health toàn hệ thống), `MANAGER` (13 module), `ACCOUNTANT` (7 module), `TECHNICIAN` (5 module).
3. **Chức năng:** Cấu hình Spreadsheet & chế độ sync, kiểm tra kết nối, inspect tabs, tạo thiếu tabs, đẩy sync theo module/hàng đợi, thử lại lỗi, import preview/apply, xem & xử lý conflict, xem sync logs; và endpoint kiểm tra sức khỏe tích hợp `/api/integrations/*`.
4. **Dữ liệu đầu vào:** `UpdateConfigRequest`, `TriggerSyncRequest`, `ImportPreviewRequest`, `ResolveConflictRequest`.
5. **Dữ liệu đầu ra:** `StatusOverviewDto`, `SpreadsheetInspectDto`, `ExportResultDto`, `ImportResultDto`, `ConflictDto`, `SyncLogDto`, health status map.
6. **Quy trình nghiệp vụ:** Các Service nghiệp vụ phát `SyncChangeEvent` → Listener đưa vào `google_sheets_sync_queue` → Worker/Thủ công đẩy sang Sheets (`GoogleSheetsExportService`), ẩn cột nhạy cảm → Người dùng có thể kéo ngược (`GoogleSheetsImportService`), nếu khác biệt song phương sinh `GoogleSheetsConflict` chờ `ADMIN` xử lý.
7. **Quy tắc nghiệp vụ:** `BR-084`.
8. **Quan hệ module khác:** Liên kết 20 module dữ liệu qua `GoogleSheetsMappingService` và `ApplicationEventPublisher`.
9. **API liên quan:** `GoogleSheetsSyncController` (`/api/integrations/google-sheets/*`), `IntegrationHealthController` (`/api/integrations/status`, `/test-all`).
10. **Entity & Bảng DB:** `google_sheets_config`, `google_sheets_entity_mappings`, `google_sheets_sync_queue`, `google_sheets_sync_logs`, `google_sheets_conflicts`.
11. **Quyền truy cập:** `RESIDENT` cấm hoàn toàn; Staff phân quyền theo danh sách module của vai trò; Config/Resolve/IntegrationHealth chỉ `ADMIN`.
12. **Trạng thái hoàn thiện:** Logic lõi & HTTP mock test **[Đã triển khai & kiểm chứng]** (`GoogleSheetsSyncServiceTest`, `contracts-invoices-sheets.spec.mjs`). Kết nối Google Sheets API thật qua Internet thuộc **[Đã triển khai – chưa kiểm chứng live]** (`GoogleSheetsLiveVerificationTest` bị skip khi không có credentials live). `IntegrationHealthController` chưa có trang UI Frontend gọi trực tiếp (**[Nối dây một phần]**).

---

## Module 22: Lưu trữ Tệp tin & Tầng Đa nền tảng Web/Android (`File Storage & Multi-Platform Shell`)
1. **Mục đích:** Quản lý lưu trữ ảnh công khai (`uploads/` hoặc Cloudinary) và tệp riêng tư (`private-uploads/`), đồng thời cung cấp lớp giao tiếp thống nhất trên Web/PWA và Android Capacitor (mở file `FileProvider`, Camera/Gallery, Keystore token, nút Back, bàn phím, kết nối mạng, thông báo, Deep Link).
2. **Actor:** Tất cả người dùng Web & Android; Hệ thống lưu trữ nội bộ / Cloudinary.
3. **Chức năng:** Upload ảnh chung (`/api/files/upload`), phân loại public vs private storage; trên Android: `HomeHubDocumentPlugin` (`openDocument`, `isPushConfigured`), `secureAuthStorage`, `mediaAdapter`, `fileAdapter`, `notificationAdapter`, `lifecycleAdapter`, `NativeBottomNav`, `NetworkStatusBanner`.
4. **Dữ liệu đầu vào:** `MultipartFile`, URI ảnh/file, sự kiện hệ điều hành Android (`backButton`, `keyboardWillShow`, `networkStatusChange`, `appUrlOpen`).
5. **Dữ liệu đầu ra:** `StoredFile` (URL, fileName, fileSize, storageProvider), file mở bằng app ngoài trên Android hoặc `Blob`/Tab mới trên Web.
6. **Quy trình nghiệp vụ:** Upload ảnh → kiểm tra kích thước (`MAX_UPLOAD_SIZE_MB`) & MIME/extension → lưu Cloudinary (nếu bật) hoặc đĩa cục bộ → với file nhạy cảm lưu `private-uploads` và chỉ trả `Resource` qua controller đã xác thực quyền. Trên Android, file PDF/ảnh tải qua Axios Bearer token được ghi ra `Cache`/`Documents/HomeHub` và mở qua `Intent.ACTION_VIEW` (`FileProvider`).
7. **Quy tắc nghiệp vụ:** `BR-085`.
8. **Quan hệ module khác:** Hỗ trợ mọi module có file/ảnh (Complaint, Utility AI, Residency, Contract, Document, Chat, Invoice Export) và toàn bộ Frontend (`AuthContext`, `PortalLayout`).
9. **API liên quan:** `FileUploadController` (`/api/files/upload`) + Capacitor JS/Java Bridge (`HomeHubDocument`).
10. **Entity & Bảng DB:** Metadata đường dẫn/URL được lưu trong các bảng tương ứng (`complaints`, `residency_documents`, `apartment_contracts`, `building_documents`, `chat_message_attachments`, `payments`, `utility_meter_readings`, `chat_rooms`).
11. **Quyền truy cập:** Upload chung yêu cầu `isAuthenticated()`.
12. **Trạng thái hoàn thiện:** **[Đã triển khai & kiểm chứng]** với lưu trữ local, unit test `platform-adapter.test.mjs`, và build Debug APK thành công (`app-debug.apk`). Cloudinary live, Firebase FCM Push (thiếu `google-services.json`), và Release AAB Signing (thiếu keystore) thuộc **[Đã triển khai – chưa kiểm chứng live / thiếu cấu hình ngoài]**.

---

<!-- SOURCE: docs/system-analysis-design/07-system-architecture.md -->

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

---

<!-- SOURCE: docs/system-analysis-design/08-database-design.md -->

# 08. THIẾT KẾ CƠ SỞ DỮ LIỆU (DATABASE DESIGN)

Tài liệu đặc tả **toàn bộ 55 bảng thực tế** đang được ánh xạ từ 55 JPA Entity trong `com.buildingcare.entity` cùng với lịch sử migration `V1`–`V8` (`postgresql/` và `mysql/`), ràng buộc toàn vẹn, chỉ mục và đối chiếu khác biệt giữa lớp Entity với bảng vật lý.

> **Lưu ý về cấu hình CSDL:**
> - **Production (Render):** PostgreSQL (`render.yaml`, `application-render.yml`, `PostgresSchemaHardener.java`).
> - **Local Docker Compose:** MySQL 8.0 (`docker-compose.yml`).
> - **Kiểm thử tự động:** H2 In-memory (`application-test.yml` / `TestSecurityConfig`).
> - Các cột `BIGINT`/`IDENTITY` dùng `@GeneratedValue(strategy = GenerationType.IDENTITY)` làm khóa chính `id`. Các trường `LocalDateTime` tương ứng `TIMESTAMP` (Postgres) / `DATETIME` (MySQL); `LocalDate` → `DATE`; `boolean` → `BOOLEAN` / `TINYINT(1)`; `@Enumerated(EnumType.STRING)` → `VARCHAR(...)`.

---

## 1. Danh sách tổng quan 55 bảng theo 9 nhóm miền

| Nhóm miền | Số bảng | Danh sách bảng |
|---|---|---|
| **1. Hệ thống, User & Bảo mật** | 6 | `users`, `roles`, `user_roles`, `refresh_tokens`, `password_reset_tokens`, `system_settings`, `activity_logs` *(7 bảng — chi tiết bên dưới)* |
| **2. Tòa nhà & Căn hộ** | 3 | `buildings`, `floors`, `apartments` |
| **3. Cư dân, Cư trú & Xe** | 4 | `residents`, `apartment_owners`, `apartment_residents`, `vehicles` |
| **4. Xác thực Cư trú & Lời mời** | 4 | `residency_requests`, `residency_documents`, `resident_invitations`, `residency_relationship_logs` |
| **5. Hợp đồng Căn hộ** | 2 | `apartment_contracts`, `contract_histories` |
| **6. Tài chính (Phí, Hóa đơn, Thu hộ)** | 5 | `fee_types`, `invoices`, `invoice_items`, `payments`, `payment_accounts` |
| **7. Điện Nước, Kỳ ghi & Biểu giá** | 5 | `utility_billing_periods`, `utility_meter_readings`, `utility_tariffs`, `utility_tariff_tiers`, `utility_tariff_histories` |
| **8. Phản ánh & Bảo trì Tài sản** | 10 | `complaint_categories`, `complaints`, `complaint_attachments`, `complaint_assignments`, `complaint_comments`, `complaint_status_history`, `complaint_ratings`, `building_assets`, `maintenance_schedules`, `maintenance_logs` |
| **9. Thông báo, Tài liệu, Chat & Sync** | 15 | `announcements`, `notifications`, `building_documents`, `chat_rooms`, `chat_members`, `chat_messages`, `chat_message_attachments`, `chat_message_reads`, `chat_pinned_messages`, `chat_user_blocks`, `google_sheets_config`, `google_sheets_entity_mappings`, `google_sheets_sync_queue`, `google_sheets_sync_logs`, `google_sheets_conflicts` |

*(Tổng: 7 + 3 + 4 + 4 + 2 + 5 + 5 + 10 + 15 = **55 bảng**).*

---

## 2. Đặc tả chi tiết từng bảng (55 bảng)

### Nhóm 1: Hệ thống, User, Bảo mật & Audit (7 bảng)

#### 1. `users` – Lưu tài khoản đăng nhập hệ thống
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK (`IDENTITY`) | NOT NULL | Tự tăng |
| `username` | `VARCHAR(60)` | UK | NOT NULL | Tên đăng nhập duy nhất |
| `password_hash` | `VARCHAR(255)` | | NOT NULL | BCrypt hash |
| `full_name` | `VARCHAR(120)` | | NOT NULL | Họ tên |
| `email` | `VARCHAR(120)` | UK | NULL | Email duy nhất nếu có |
| `phone` | `VARCHAR(20)` | | NULL | Số điện thoại |
| `avatar_url` | `VARCHAR(500)` | | NULL | Ảnh đại diện |
| `status` | `VARCHAR(20)` | | NOT NULL | `ACTIVE` \| `LOCKED`, mặc định `ACTIVE` |
| `last_login_at` | `TIMESTAMP` | | NULL | Lần đăng nhập cuối |
| `created_at` | `TIMESTAMP` | | NOT NULL | `@PrePersist` |
| `updated_at` | `TIMESTAMP` | | NOT NULL | `@PreUpdate` |
| `deleted_at` | `TIMESTAMP` | | NULL | Xóa mềm |
- **Quan hệ & Cascade:** `1-N` với `user_roles` (`CascadeType.ALL`, `orphanRemoval = true`).

#### 2. `roles` – Danh mục vai trò chuẩn (`ADMIN`, `MANAGER`, `ACCOUNTANT`, `TECHNICIAN`, `RESIDENT`)
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `code` | `VARCHAR(30)` | UK | NOT NULL | `RoleCode` enum |
| `name` | `VARCHAR(80)` | | NOT NULL | Tên hiển thị |
| `description` | `VARCHAR(255)` | | NULL | Mô tả |

#### 3. `user_roles` – Bảng trung gian N-N giữa `users` và `roles`
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `user_id` | `BIGINT` | FK → `users(id)`, UK(`user_id,role_id`) | NOT NULL | `uk_user_roles` |
| `role_id` | `BIGINT` | FK → `roles(id)`, UK(`user_id,role_id`) | NOT NULL | Fetch `EAGER` |
| `assigned_at` | `TIMESTAMP` | | NOT NULL | `@PrePersist` |

#### 4. `refresh_tokens` – Lưu vết và thu hồi Refresh Token
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `user_id` | `BIGINT` | FK → `users(id)` | NOT NULL | |
| `token_hash` | `VARCHAR(255)` | UK | NOT NULL | |
| `expires_at` | `TIMESTAMP` | | NOT NULL | |
| `revoked` | `BOOLEAN` | | NOT NULL | `false` |
| `revoked_at` | `TIMESTAMP` | | NULL | |
| `created_at` | `TIMESTAMP` | | NOT NULL | |

#### 5. `password_reset_tokens` – Token đặt lại mật khẩu 1 lần
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `user_id` | `BIGINT` | FK → `users(id)` | NOT NULL | |
| `token_hash` | `VARCHAR(64)` | UK | NOT NULL | SHA-256 hex |
| `expires_at` | `TIMESTAMP` | | NOT NULL | |
| `used` | `BOOLEAN` | | NOT NULL | `false` |
| `used_at` | `TIMESTAMP` | | NULL | |
| `created_at` | `TIMESTAMP` | | NOT NULL | |

#### 6. `system_settings` – Tham số cấu hình hệ thống (tòa nhà, hạn thanh toán, upload, cảnh báo HĐ)
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `setting_key` | `VARCHAR(80)` | UK | NOT NULL | Khóa cấu hình |
| `setting_value` | `VARCHAR(500)` | | NOT NULL | Giá trị |
| `description` | `VARCHAR(255)` | | NULL | |
| `updated_by_user_id` | `BIGINT` | FK → `users(id)` | NULL | |
| `updated_at` | `TIMESTAMP` | | NOT NULL | `@PrePersist`/`@PreUpdate` |

#### 7. `activity_logs` – Nhật ký thao tác hệ thống
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `user_id` | `BIGINT` | FK → `users(id)` | NULL | |
| `username` | `VARCHAR(60)` | | NULL | |
| `action` | `VARCHAR(80)` | | NOT NULL | Tên hành động |
| `entity_type` | `VARCHAR(60)` | | NULL | Loại đối tượng |
| `entity_id` | `BIGINT` | | NULL | ID đối tượng |
| `details` | `VARCHAR(1000)` | | NULL | Chi tiết |
| `ip_address` | `VARCHAR(60)` | | NULL | |
| `created_at` | `TIMESTAMP` | | NOT NULL | |
- **Index (V1):** `idx_activity_logs_created (created_at DESC)`, `idx_activity_logs_entity (entity_type, entity_id)`.

---

### Nhóm 2: Tòa nhà, Tầng & Căn hộ (3 bảng)

#### 8. `buildings` – Tòa nhà chung cư
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `code` | `VARCHAR(20)` | UK | NOT NULL | Mã tòa nhà |
| `name` | `VARCHAR(100)` | | NOT NULL | Tên tòa nhà |
| `address` | `VARCHAR(255)` | | NULL | |
| `description` | `VARCHAR(255)` | | NULL | |
| `status` | `VARCHAR(20)` | | NOT NULL | `"ACTIVE"` |
| `created_at` / `updated_at` | `TIMESTAMP` | | NOT NULL | |

#### 9. `floors` – Tầng trong tòa nhà
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `building_id` | `BIGINT` | FK → `buildings(id)`, UK(`building_id,floor_number`) | NULL | `uk_floors_building_number` |
| `floor_number` | `INT` | UK(`building_id,floor_number`) | NOT NULL | |
| `name` | `VARCHAR(80)` | | NOT NULL | |
| `description` | `VARCHAR(255)` | | NULL | |
| `status` | `VARCHAR(20)` | | NOT NULL | `"ACTIVE"` |
| `created_at` / `updated_at` | `TIMESTAMP` | | NOT NULL | |

#### 10. `apartments` – Căn hộ chung cư
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `building_id` | `BIGINT` | FK → `buildings(id)` | NOT NULL | |
| `floor_id` | `BIGINT` | FK → `floors(id)` | NOT NULL | |
| `floor_number` | `INT` | | NOT NULL | |
| `apartment_number` | `VARCHAR(10)` | | NOT NULL | |
| `apartment_code` | `VARCHAR(30)` | Partial UK | NOT NULL | |
| `area` | `DECIMAL(10,2)` | | NOT NULL | m² |
| `room_count` | `INT` | | NOT NULL | `2` |
| `status` | `VARCHAR(20)` | | NOT NULL | `EMPTY`\|`OCCUPIED`\|`MAINTENANCE` |
| `note` | `VARCHAR(500)` | | NULL | |
| `created_at` / `updated_at` | `TIMESTAMP` | | NOT NULL | |
| `deleted_at` | `TIMESTAMP` | | NULL | Xóa mềm |
- **Indexes & Partial UK (V1 PG & Entity):** `idx_apartments_code_deleted`, `idx_apartments_slot_deleted`, `idx_apartments_status`; PostgreSQL partial unique indexes: `uk_apartments_code_active ON (apartment_code) WHERE deleted_at IS NULL` và `uk_apartments_slot_active ON (building_id, floor_number, apartment_number) WHERE deleted_at IS NULL`.

---

### Nhóm 3: Cư dân, Sở hữu, Cư trú & Phương tiện (4 bảng)

#### 11. `residents` – Hồ sơ nhân khẩu cư dân
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `user_id` | `BIGINT` | FK → `users(id)`, UK (1-1) | NULL | Cho phép cư dân chưa có tài khoản |
| `full_name` | `VARCHAR(120)` | | NOT NULL | |
| `id_card_number` | `VARCHAR(30)` | UK | NULL (V5) | Migration V5 chuyển sang nullable |
| `date_of_birth` | `DATE` | | NULL | |
| `gender` | `VARCHAR(15)` | | NULL | |
| `phone` | `VARCHAR(20)` | | NULL (V5) | Migration V5 chuyển sang nullable |
| `email` | `VARCHAR(120)` | | NULL | |
| `hometown` | `VARCHAR(200)` | | NULL | |
| `status` | `VARCHAR(20)` | | NOT NULL | `"ACTIVE"` |
| `created_at` / `updated_at` | `TIMESTAMP` | | NOT NULL | |
| `deleted_at` | `TIMESTAMP` | | NULL | |

#### 12. `apartment_owners` – Quan hệ chủ sở hữu / đồng sở hữu căn hộ
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `apartment_id` | `BIGINT` | FK → `apartments(id)` | NOT NULL | |
| `resident_id` | `BIGINT` | FK → `residents(id)` | NOT NULL | |
| `ownership_type` | `VARCHAR(20)` | | NOT NULL | `SOLE` \| `CO_OWNER` |
| `ownership_percentage` | `DECIMAL(5,2)` | | NOT NULL | `100.00` |
| `ownership_certificate_no` | `VARCHAR(100)` | | NULL | Số sổ hồng/HĐMB |
| `start_date` / `end_date` | `DATE` | | NOT NULL / NULL | |
| `verification_status` | `VARCHAR(20)` | | NOT NULL | `"APPROVED"` |
| `active` | `BOOLEAN` | | NOT NULL | `true` |
| `source_request_id` | `BIGINT` | | NULL | Tham chiếu lỏng tới `residency_requests.id` |
| `approved_by` | `BIGINT` | FK → `users(id)` | NULL | |
| `approved_at` | `TIMESTAMP` | | NULL | |
| `note` | `VARCHAR(500)` | | NULL | |
| `created_at` / `updated_at` | `TIMESTAMP` | | NOT NULL | |

#### 13. `apartment_residents` – Quan hệ cư trú (Chủ hộ, Thành viên, Người thuê)
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `apartment_id` | `BIGINT` | FK → `apartments(id)` | NOT NULL | |
| `resident_id` | `BIGINT` | FK → `residents(id)` | NOT NULL | |
| `relationship_type` | `VARCHAR(20)` | | NOT NULL | `OWNER`\|`MEMBER`\|`TENANT` |
| `start_date` / `end_date` | `DATE` | | NOT NULL / NULL | |
| `is_primary` | `BOOLEAN` | | NOT NULL | `false` |
| `active` | `BOOLEAN` | | NOT NULL | `true` |
| `status` | `VARCHAR(20)` | | NOT NULL | `ACTIVE`\|`EXPIRED`\|`ENDED` |
| `landlord_name` | `VARCHAR(120)` | | NULL | |
| `landlord_phone` | `VARCHAR(20)` | | NULL | |
| `source_request_id` | `BIGINT` | | NULL | |
| `approved_by` | `BIGINT` | FK → `users(id)` | NULL | |
| `approved_at` | `TIMESTAMP` | | NULL | |
| `note` | `VARCHAR(255)` | | NULL | |
| `created_at` / `updated_at` | `TIMESTAMP` | | NOT NULL | |

#### 14. `vehicles` – Phương tiện gắn với căn hộ & cư dân
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `apartment_id` | `BIGINT` | FK → `apartments(id)` | NOT NULL | |
| `resident_id` | `BIGINT` | FK → `residents(id)` | NOT NULL | |
| `vehicle_type` | `VARCHAR(20)` | | NOT NULL | `MOTORBIKE`\|`CAR`\|`OTHER` |
| `license_plate` | `VARCHAR(30)` | Partial UK | NOT NULL | |
| `brand` / `model` / `color` | `VARCHAR(60/60/30)` | | NULL | |
| `status` | `VARCHAR(20)` | | NOT NULL | `ACTIVE`\|`INACTIVE` |
| `registered_at` / `deactivated_at` | `DATE` | | NOT NULL / NULL | |
| `note` | `VARCHAR(255)` | | NULL | |
| `created_at` / `updated_at` | `TIMESTAMP` | | NOT NULL | |
- **Indexes:** `idx_vehicles_plate_status`, `idx_vehicles_apartment_status`, `idx_vehicles_resident_status`; PostgreSQL partial unique index: `uk_vehicles_plate_active ON (UPPER(license_plate)) WHERE status = 'ACTIVE'`.

---

### Nhóm 4: Xác thực Cư trú & Lời mời (4 bảng)

#### 15. `residency_requests` – Yêu cầu xác nhận cư trú (Online & Offline)
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `resident_id` | `BIGINT` | FK → `residents(id)` | NOT NULL | |
| `apartment_id` | `BIGINT` | FK → `apartments(id)` | NOT NULL | |
| `request_type` | `VARCHAR(30)` | | NOT NULL | `OWNERSHIP`\|`TENANCY`\|`FAMILY_MEMBER` |
| `relationship_type` | `VARCHAR(20)` | | NOT NULL | `OWNER`\|`MEMBER`\|`TENANT` |
| `status` | `VARCHAR(20)` | | NOT NULL | `PENDING`\|`NEED_MORE_INFO`\|`APPROVED`\|`REJECTED`\|`CANCELLED` |
| `channel` | `VARCHAR(20)` | | NOT NULL | `ONLINE`\|`OFFLINE` |
| `created_by` | `BIGINT` | FK → `users(id)` | NULL | |
| `active_dedupe_key` | `VARCHAR(120)` | UK | NULL | `<resId>:<aptId>:<type>` chống gửi trùng khi đang mở |
| `also_residing` | `BOOLEAN` | | NOT NULL | `false` |
| `ownership_type` | `VARCHAR(20)` | | NULL | `SOLE`\|`CO_OWNER` |
| `ownership_percentage` | `DECIMAL(5,2)` | | NULL | |
| `ownership_certificate_no` | `VARCHAR(100)` | | NULL | |
| `sponsor_name` | `VARCHAR(120)` | | NULL | |
| `landlord_name` / `landlord_phone` | `VARCHAR(120/20)` | | NULL | |
| `start_date` / `end_date` | `DATE` | | NOT NULL / NULL | |
| `id_card_number` | `VARCHAR(30)` | | NULL | |
| `note` | `VARCHAR(500)` | | NULL | |
| `submitted_at` | `TIMESTAMP` | | NOT NULL | |
| `reviewed_by` | `BIGINT` | FK → `users(id)` | NULL | |
| `reviewed_at` | `TIMESTAMP` | | NULL | |
| `rejection_reason` | `VARCHAR(500)` | | NULL | |
| `resubmitted_count` | `INT` | | NOT NULL | `0` |
| `created_at` / `updated_at` | `TIMESTAMP` | | NOT NULL | |
- **Indexes (V1):** `idx_residency_requests_status_submitted (status, submitted_at DESC)`, `idx_residency_requests_apt_status (apartment_id, status)`.

#### 16. `residency_documents` – Giấy tờ chứng minh kèm yêu cầu cư trú
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `request_id` | `BIGINT` | FK → `residency_requests(id)` | NOT NULL | |
| `document_type` | `VARCHAR(40)` | | NOT NULL | `DocumentType` enum |
| `file_name` | `VARCHAR(255)` | | NOT NULL | |
| `stored_path` | `VARCHAR(500)` | | NOT NULL | |
| `content_type` | `VARCHAR(100)` | | NULL | |
| `file_size` | `BIGINT` | | NOT NULL | `0` |
| `uploaded_by` | `BIGINT` | FK → `users(id)` | NOT NULL | |
| `uploaded_at` | `TIMESTAMP` | | NOT NULL | |
| `verification_status` | `VARCHAR(20)` | | NOT NULL | `PENDING`\|`APPROVED`\|`REJECTED` |
| `verified_by` | `BIGINT` | FK → `users(id)` | NULL | |
| `verified_at` | `TIMESTAMP` | | NULL | |
| `rejection_reason` | `VARCHAR(500)` | | NULL | |

#### 17. `resident_invitations` – Lời mời thành viên vào căn hộ
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `apartment_id` | `BIGINT` | FK → `apartments(id)` | NOT NULL | |
| `invited_by_user_id` | `BIGINT` | FK → `users(id)` | NOT NULL | |
| `invitee_resident_id` | `BIGINT` | FK → `residents(id)` | NULL | |
| `invitee_name` / `invitee_email` / `invitee_phone` | `VARCHAR(120/120/20)` | | NOT NULL / NULL / NOT NULL | |
| `relationship_type` | `VARCHAR(20)` | | NOT NULL | `MEMBER` |
| `invitation_token_hash` | `VARCHAR(64)` | UK | NOT NULL | |
| `status` | `VARCHAR(20)` | | NOT NULL | `PENDING`\|`ACCEPTED`\|`EXPIRED`\|`CANCELLED` |
| `residency_request_id` | `BIGINT` | | NULL | ID request tạo sau khi accept |
| `start_date` | `DATE` | | NOT NULL | |
| `expires_at` / `accepted_at` | `TIMESTAMP` | | NOT NULL / NULL | |
| `note` | `VARCHAR(500)` | | NULL | |
| `created_at` / `updated_at` | `TIMESTAMP` | | NOT NULL | |

#### 18. `residency_relationship_logs` – Nhật ký lịch sử thay đổi quan hệ cư trú/sở hữu
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `apartment_id` | `BIGINT` | FK → `apartments(id)` | NOT NULL | |
| `resident_id` | `BIGINT` | FK → `residents(id)` | NOT NULL | |
| `request_id` | `BIGINT` | | NULL | |
| `relation_category` | `VARCHAR(30)` | | NOT NULL | |
| `action` | `VARCHAR(50)` | | NOT NULL | |
| `from_status` / `to_status` | `VARCHAR(30)` | | NULL | |
| `reason` / `details` | `VARCHAR(500)` | | NULL | |
| `actor_user_id` | `BIGINT` | FK → `users(id)` | NULL | |
| `created_at` | `TIMESTAMP` | | NOT NULL | |

---

### Nhóm 5: Hợp đồng Căn hộ (2 bảng – Migration V4)

#### 19. `apartment_contracts` – Hợp đồng Mua bán / Thuê / Dịch vụ căn hộ
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `contract_code` | `VARCHAR(50)` | UK | NOT NULL | Mã hợp đồng |
| `contract_type` | `VARCHAR(20)` | | NOT NULL | `SALE`\|`RENT`\|`OTHER` *(Lưu ý enum code `ContractType` là `SALE`, `RENT`, `OTHER`)* |
| `apartment_id` | `BIGINT` | FK → `apartments(id)` | NOT NULL | |
| `signer_resident_id` | `BIGINT` | FK → `residents(id)` | NULL | |
| `signer_name` / `signer_phone` / `signer_email` / `signer_id_card` | `VARCHAR(120/20/120/30)` | | NOT NULL / NULL... | |
| `signer_role` | `VARCHAR(30)` | | NOT NULL | `BUYER`\|`TENANT`\|`REPRESENTATIVE`\|`OTHER` |
| `signed_date` / `start_date` / `end_date` | `DATE` | | NULL / NOT NULL / NULL | |
| `contract_value` | `DECIMAL(18,2)` | | NULL | |
| `status` | `VARCHAR(25)` | | NOT NULL | `DRAFT`\|`PENDING`\|`NEED_MORE_INFO`\|`ACTIVE`\|`EXPIRED`\|`TERMINATED`\|`REJECTED` |
| `also_residing` | `BOOLEAN` | | NOT NULL | `true` |
| `ownership_percentage` | `DECIMAL(5,2)` | | NULL | |
| `document_stored_path` / `document_file_name` / `document_content_type` | `VARCHAR(500/255/100)` | | NULL | |
| `document_file_size` | `BIGINT` | | NULL | `0` |
| `residency_request_id` | `BIGINT` | FK → `residency_requests(id)` | NULL | |
| `linked_owner_id` / `linked_residency_id` | `BIGINT` | FK SQL (V4 PG) | NULL | FK logic trong JPA bằng `Long` |
| `rejection_reason` / `termination_reason` | `VARCHAR(500)` | | NULL | |
| `note` | `VARCHAR(1000)` | | NULL | |
| `last_expiry_alert_days` | `INT` | | NULL | Mốc cảnh báo gần nhất đã gửi |
| `created_by_user_id` | `BIGINT` | FK → `users(id)` | NOT NULL | |
| `verified_by_user_id` / `terminated_by_user_id` | `BIGINT` | FK → `users(id)` | NULL | |
| `verified_at` / `terminated_at` / `deleted_at` | `TIMESTAMP` | | NULL | |
| `version` | `BIGINT` | `@Version` | NOT NULL | `0` (Optimistic Locking) |
| `sync_source` | `VARCHAR(30)` | | NOT NULL | `"HOMEHUB"` |
| `created_at` / `updated_at` | `TIMESTAMP` | | NOT NULL | |
- **Indexes (V4):** `idx_contracts_apartment_status`, `idx_contracts_type_end`, `idx_contracts_signer_res`.

#### 20. `contract_histories` – Lịch sử biến động hợp đồng
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `contract_id` | `BIGINT` | FK → `apartment_contracts(id)` | NOT NULL | |
| `action` | `VARCHAR(50)` | | NOT NULL | `CREATE`, `VERIFY`, `EXTEND`, `TERMINATE`, `AUTO_EXPIRE`... |
| `from_status` / `to_status` | `VARCHAR(30)` | | NULL | |
| `reason` / `detail` | `VARCHAR(500/1000)` | | NULL | |
| `actor_user_id` | `BIGINT` | FK → `users(id)` | NULL | |
| `created_at` | `TIMESTAMP` | | NOT NULL | |
- **Index (V4):** `idx_contract_hist_contract (contract_id, created_at DESC)`.

---

### Nhóm 6: Tài chính – Phí, Hóa đơn & Thanh toán (5 bảng)

#### 21. `fee_types` – Danh mục loại phí dịch vụ
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `code` | `VARCHAR(40)` | UK | NOT NULL | |
| `name` | `VARCHAR(120)` | | NOT NULL | |
| `unit` | `VARCHAR(40)` | | NOT NULL | |
| `calculation_method` | `VARCHAR(30)` | | NOT NULL | `FIXED`\|`PER_SQM`\|`PER_VEHICLE`\|`USAGE` |
| `default_unit_price` | `DECIMAL(15,2)` | | NOT NULL | |
| `category` | `VARCHAR(40)` | | NOT NULL | `FeeCategory` enum |
| `active` | `BOOLEAN` | | NOT NULL | `true` |
| `description` | `VARCHAR(255)` | | NULL | |
| `created_at` / `updated_at` | `TIMESTAMP` | | NOT NULL | |

#### 22. `invoices` – Hóa đơn thanh toán theo căn hộ & kỳ
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `invoice_code` | `VARCHAR(40)` | UK | NOT NULL | |
| `apartment_id` | `BIGINT` | FK → `apartments(id)`, UK(`apartment_id,billing_year,billing_month`) | NOT NULL | `uk_invoices_apartment_period` |
| `billing_month` | `INT` | UK composite | NOT NULL | |
| `billing_year` | `INT` | UK composite | NOT NULL | |
| `due_date` | `DATE` | | NOT NULL | |
| `total_amount` / `paid_amount` / `remaining_amount` | `DECIMAL(15,2)` | | NOT NULL | Mặc định `0` |
| `status` | `VARCHAR(25)` | | NOT NULL | `UNPAID`\|`PARTIALLY_PAID`\|`PAID`\|`OVERDUE`\|`CANCELLED` |
| `note` | `VARCHAR(500)` | | NULL | |
| `created_by_user_id` | `BIGINT` | FK → `users(id)` | NOT NULL | |
| `created_at` / `updated_at` | `TIMESTAMP` | | NOT NULL | |
- **Cascade & Index:** `1-N` `items` (`CascadeType.ALL, orphanRemoval = true`). V1 index: `idx_invoices_status_due (status, due_date)`, `idx_invoices_period (billing_year, billing_month)`.

#### 23. `invoice_items` – Chi tiết khoản phí trong hóa đơn (dạng snapshot)
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `invoice_id` | `BIGINT` | FK → `invoices(id)` | NOT NULL | |
| `fee_type_id` | `BIGINT` | FK → `fee_types(id)` | NOT NULL | |
| `fee_name_snapshot` / `unit_snapshot` | `VARCHAR(120/40)` | | NOT NULL | Lưu cố định tên/đơn vị lúc xuất |
| `calculation_method_snapshot` | `VARCHAR(30)` | | NOT NULL | |
| `quantity` | `DECIMAL(12,2)` | | NOT NULL | `1` |
| `unit_price_snapshot` / `amount` | `DECIMAL(15,2)` | | NOT NULL | |
| `note` | `VARCHAR(255)` | | NULL | |
| `calculation_detail_json` | `TEXT` | | NULL | Thêm ở V6 PG (JSON bậc thang điện/nước) |

#### 24. `payments` – Giao dịch thanh toán & chứng từ chuyển khoản
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `payment_code` | `VARCHAR(40)` | UK | NOT NULL | `TT-...` |
| `invoice_id` | `BIGINT` | FK → `invoices(id)` | NOT NULL | |
| `apartment_id` | `BIGINT` | FK → `apartments(id)` | NOT NULL | |
| `amount` | `DECIMAL(15,2)` | | NOT NULL | |
| `payment_method` | `VARCHAR(25)` | | NOT NULL | `BANK_TRANSFER`\|`CASH` |
| `status` | `VARCHAR(25)` | | NOT NULL | `PENDING`\|`CONFIRMED`\|`REJECTED` |
| `transaction_reference` | `VARCHAR(100)` | UK | NULL | Mã GD ngân hàng duy nhất |
| `transfer_content` | `VARCHAR(200)` | | NULL | |
| `proof_image_url` | `VARCHAR(500)` | | NULL | Ảnh biên lai |
| `note` / `rejection_reason` | `VARCHAR(500)` | | NULL | |
| `recorded_by_user_id` | `BIGINT` | FK → `users(id)` | NOT NULL | |
| `confirmed_by_user_id` | `BIGINT` | FK → `users(id)` | NULL | |
| `paid_at` / `confirmed_at` | `TIMESTAMP` | | NOT NULL / NULL | |
| `created_at` / `updated_at` | `TIMESTAMP` | | NOT NULL | |
- **Indexes (V1):** `idx_payments_invoice_status (invoice_id, status)`, `idx_payments_apartment_paid (apartment_id, paid_at DESC)`.

#### 25. `payment_accounts` – Tài khoản ngân hàng nhận tiền của BQL (sinh VietQR)
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `bank_name` / `bank_code` | `VARCHAR(120/30)` | | NOT NULL | |
| `account_number` / `account_holder` | `VARCHAR(50/120)` | | NOT NULL | |
| `qr_template_url` | `VARCHAR(500)` | | NULL | |
| `active` | `BOOLEAN` | | NOT NULL | `true` |
| `created_at` / `updated_at` | `TIMESTAMP` | | NOT NULL | |

---

### Nhóm 7: Điện Nước, Kỳ ghi & Biểu giá bậc thang (5 bảng – V2 & V6)

#### 26. `utility_billing_periods` – Kỳ ghi chỉ số điện/nước hàng tháng
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `utility_type` | `VARCHAR(20)` | UK(`utility_type,billing_year,billing_month`) | NOT NULL | `ELECTRICITY`\|`WATER` |
| `billing_month` / `billing_year` | `INT` | UK composite | NOT NULL | |
| `start_date` / `end_date` | `DATE` | | NOT NULL | |
| `reminder_at` / `lock_at` | `TIMESTAMP` | | NULL | |
| `assigned_user_id` | `BIGINT` | FK → `users(id)` | NULL | |
| `status` | `VARCHAR(20)` | | NOT NULL | `OPEN`\|`LOCKED`\|`CLOSED` |
| `total_apartments` | `INT` | | NOT NULL | `0` |
| `auto_generated` / `reminder_sent` | `BOOLEAN` | | NOT NULL | `false` |
| `note` | `VARCHAR(500)` | | NULL | |
| `created_by_user_id` | `BIGINT` | FK → `users(id)` | NULL | |
| `created_at` / `updated_at` | `TIMESTAMP` | | NOT NULL | |
- **Indexes:** `uk_utility_periods_type_ym`, `idx_utility_periods_status_ym (status, billing_year, billing_month)`.

#### 27. `utility_meter_readings` – Bản ghi chỉ số công tơ & kết quả AI OCR / Tính tiền
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `apartment_id` | `BIGINT` | FK → `apartments(id)`, UK(`apartment_id,utility_type,billing_year,billing_month`) | NOT NULL | `uk_utility_readings_apt_type_period` |
| `period_id` | `BIGINT` | FK → `utility_billing_periods(id)` | NULL | |
| `utility_type` | `VARCHAR(20)` | UK composite | NOT NULL | `ELECTRICITY`\|`WATER` |
| `billing_month` / `billing_year` | `INT` | UK composite | NOT NULL | |
| `previous_index` / `current_index` / `consumption` | `DECIMAL(12,2)` | | NOT NULL / NULL / NOT NULL | `@PrePersist` tính `consumption` |
| `status` | `VARCHAR(30)` | | NOT NULL | `NOT_RECORDED`\|`RECORDED`\|`PENDING_CONFIRMATION`\|`CONFIRMED`\|`ANOMALY`\|`BILLED` |
| `note` / `meter_image_url` | `VARCHAR(255/500)` | | NULL | |
| `ai_detected_index` | `DECIMAL(12,2)` | | NULL | |
| `ai_detected_utility_type` | `VARCHAR(20)` | | NULL | |
| `ai_confidence` | `DECIMAL(5,4)` | | NULL | |
| `ai_model` / `ai_method` / `ai_image_quality` / `ai_raw_note` | `VARCHAR(80/50/40/500)` | | NULL | |
| `ai_detected_at` | `TIMESTAMP` | | NULL | |
| `anomaly_flag` / `anomaly_reason` | `BOOLEAN / VARCHAR(300)` | | NOT NULL (`false`) / NULL | |
| `recorded_by_user_id` / `confirmed_by_user_id` / `assigned_technician_id` | `BIGINT` | FK → `users(id)` | NULL | |
| `recorded_at` / `confirmed_at` / `billed_at` | `TIMESTAMP` | | NULL | |
| `tariff_id` / `billed_invoice_id` | `BIGINT` | | NULL | Snapshot tham chiếu |
| `tariff_code_snapshot` / `tariff_breakdown_json` | `VARCHAR(50) / TEXT` | | NULL | |
| `calculated_subtotal` / `calculated_vat_amount` / `calculated_surcharge_amount` / `calculated_total_amount` | `DECIMAL(15,2)` | | NULL | |
- **Indexes:** `idx_utility_period_type`, `idx_utility_status_period`.

#### 28. `utility_tariffs` – Biểu giá điện/nước
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `code` | `VARCHAR(50)` | UK | NOT NULL | |
| `name` | `VARCHAR(150)` | | NOT NULL | |
| `utility_type` / `pricing_method` | `VARCHAR(20)` | | NOT NULL | `UtilityType`, `FLAT`\|`TIERED` |
| `fixed_unit_price` | `DECIMAL(15,2)` | | NULL | |
| `vat_percent` / `surcharge_percent` | `DECIMAL(5,2)` | | NOT NULL | `0` |
| `surcharge_fixed` | `DECIMAL(15,2)` | | NOT NULL | `0` |
| `effective_from` / `effective_to` | `DATE` | | NOT NULL / NULL | |
| `active` | `BOOLEAN` | | NOT NULL | `true` |
| `description` | `VARCHAR(500)` | | NULL | |
| `created_by_user_id` / `updated_by_user_id` | `BIGINT` | FK → `users(id)` | NULL | |
| `created_at` / `updated_at` | `TIMESTAMP` | | NOT NULL | |
- **Cascade & Index:** `1-N` `tiers` (`CascadeType.ALL, orphanRemoval = true, OrderBy tierOrder ASC`). Index: `idx_utility_tariffs_type_active_eff`.

#### 29. `utility_tariff_tiers` – Chi tiết từng bậc thang của biểu giá
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `tariff_id` | `BIGINT` | FK → `utility_tariffs(id)` (`ON DELETE CASCADE`) | NOT NULL | |
| `tier_order` | `INT` | | NOT NULL | |
| `label` | `VARCHAR(80)` | | NULL | |
| `min_units` / `max_units` | `DECIMAL(12,2)` | | NOT NULL / NULL | |
| `unit_price` | `DECIMAL(15,2)` | | NOT NULL | |

#### 30. `utility_tariff_histories` – Nhật ký thay đổi biểu giá
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `tariff_id` | `BIGINT` | | NOT NULL | Tham chiếu lỏng (không FK SQL để giữ log) |
| `tariff_code` | `VARCHAR(50)` | | NOT NULL | |
| `action` | `VARCHAR(30)` | | NOT NULL | |
| `snapshot_json` | `TEXT` | | NOT NULL | |
| `changed_by_user_id` | `BIGINT` | FK → `users(id)` | NULL | |
| `changed_by_name` / `note` | `VARCHAR(120/300)` | | NULL | |
| `created_at` | `TIMESTAMP` | | NOT NULL | |

---

### Nhóm 8: Phản ánh Sự cố & Bảo trì Tài sản (10 bảng)

#### 31. `complaint_categories` – Danh mục loại sự cố
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `code` | `VARCHAR(40)` | UK | NOT NULL | `TECHNICAL`, `CLEANING`, `SECURITY`, `ENVIRONMENT`, `UTILITIES`, `OTHER` |
| `name` | `VARCHAR(100)` | | NOT NULL | |
| `description` | `VARCHAR(255)` | | NULL | |
| `active` | `BOOLEAN` | | NOT NULL | `true` |
| `created_at` | `TIMESTAMP` | | NOT NULL | |

#### 32. `complaints` – Hồ sơ phản ánh cư dân
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `code` | `VARCHAR(30)` | UK | NOT NULL | `PA-YYYY-NNN` |
| `apartment_id` | `BIGINT` | FK → `apartments(id)` | NOT NULL | |
| `resident_id` | `BIGINT` | FK → `residents(id)`, UK(`resident_id,client_request_id`) | NOT NULL | `uk_complaints_resident_client_req` |
| `category_id` | `BIGINT` | FK → `complaint_categories(id)` | NOT NULL | |
| `title` | `VARCHAR(200)` | | NOT NULL | |
| `description` | `TEXT` | | NOT NULL | |
| `location_detail` | `VARCHAR(255)` | | NULL | |
| `priority` | `VARCHAR(20)` | | NOT NULL | `LOW`\|`MEDIUM`\|`HIGH`\|`URGENT` |
| `status` | `VARCHAR(30)` | | NOT NULL | `PENDING`\|`CONFIRMED`\|`ASSIGNED`\|`IN_PROGRESS`\|`WAITING_RESIDENT`\|`RESOLVED`\|`CLOSED`\|`REJECTED` |
| `rejection_reason` / `resolution_summary` | `VARCHAR(500)` / `TEXT` | | NULL | |
| `ai_summary` / `ai_suggested_priority` / `ai_suggested_category_code` / `client_request_id` | `VARCHAR(500/20/40/64)` | | NULL | Idempotency + metadata AI |
| `due_date` / `resolved_at` / `closed_at` | `TIMESTAMP` | | NULL | |
| `created_at` / `updated_at` | `TIMESTAMP` | | NOT NULL | |
- **Indexes (V1):** `idx_complaints_status_priority`, `idx_complaints_apartment_created`.

#### 33. `complaint_assignments` – Phân công kỹ thuật viên
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `complaint_id` | `BIGINT` | FK → `complaints(id)`, Partial UK | NOT NULL | |
| `technician_id` | `BIGINT` | FK → `users(id)` | NOT NULL | |
| `assigned_by_user_id` | `BIGINT` | FK → `users(id)` | NOT NULL | |
| `assigned_at` | `TIMESTAMP` | | NOT NULL | |
| `accepted_at` / `due_date` | `TIMESTAMP` | | NULL | |
| `is_current` | `BOOLEAN` | | NOT NULL | `true` |
| `status` | `VARCHAR(30)` | | NOT NULL | `ASSIGNED`\|`ACCEPTED`\|`REASSIGNED`\|`COMPLETED`\|`RETURNED` |
| `note` | `VARCHAR(500)` | | NULL | |
- **Indexes:** `idx_complaint_assignments_current`, `idx_complaint_assignments_tech_current`; PG partial unique index: `uk_complaint_assignments_current ON (complaint_id) WHERE is_current = true`.

#### 34. `complaint_attachments` – Ảnh đính kèm hiện trường & sau sửa chữa
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `complaint_id` | `BIGINT` | FK → `complaints(id)` | NOT NULL | |
| `uploaded_by_user_id` | `BIGINT` | FK → `users(id)` | NOT NULL | |
| `attachment_stage` | `VARCHAR(20)` | | NOT NULL | `REPORT`\|`BEFORE_FIX`\|`AFTER_FIX`\|`COMMENT` |
| `file_url` / `file_name` / `file_type` | `VARCHAR(500/255/100)` | | NOT NULL / NOT NULL / NULL | |
| `file_size` | `BIGINT` | | NULL | |
| `created_at` | `TIMESTAMP` | | NOT NULL | |

#### 35. `complaint_comments` – Trao đổi bình luận trong phản ánh
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `complaint_id` | `BIGINT` | FK → `complaints(id)` | NOT NULL | |
| `user_id` | `BIGINT` | FK → `users(id)` | NOT NULL | |
| `content` | `TEXT` | | NOT NULL | |
| `created_at` | `TIMESTAMP` | | NOT NULL | |

#### 36. `complaint_status_history` – Lịch sử chuyển trạng thái phản ánh
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `complaint_id` | `BIGINT` | FK → `complaints(id)` | NOT NULL | |
| `from_status` / `to_status` | `VARCHAR(30)` | | NULL / NOT NULL | |
| `changed_by_user_id` | `BIGINT` | FK → `users(id)` | NOT NULL | |
| `note` | `VARCHAR(500)` | | NULL | |
| `created_at` | `TIMESTAMP` | | NOT NULL | |

#### 37. `complaint_ratings` – Đánh giá chất lượng xử lý (1-1 với `complaints`)
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `complaint_id` | `BIGINT` | FK → `complaints(id)`, UK (1-1) | NOT NULL | Tối đa 1 đánh giá/phản ánh |
| `resident_id` | `BIGINT` | FK → `residents(id)` | NOT NULL | |
| `rating` | `INT` | | NOT NULL | 1–5 |
| `feedback` | `VARCHAR(500)` | | NULL | |
| `created_at` | `TIMESTAMP` | | NOT NULL | |

#### 38. `building_assets` – Tài sản / Thiết bị kỹ thuật tòa nhà (V2)
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `code` | `VARCHAR(40)` | UK | NOT NULL | |
| `name` | `VARCHAR(150)` | | NOT NULL | |
| `category` | `VARCHAR(40)` | | NOT NULL | |
| `building_id` | `BIGINT` | FK → `buildings(id)` | NULL | |
| `location` / `serial_number` | `VARCHAR(200/100)` | | NULL | |
| `status` | `VARCHAR(30)` | | NOT NULL | `"ACTIVE"` |
| `installed_date` | `DATE` | | NULL | |
| `note` | `VARCHAR(500)` | | NULL | |
| `created_at` / `updated_at` | `TIMESTAMP` | | NOT NULL | |

#### 39. `maintenance_schedules` – Lịch bảo trì định kỳ (V2)
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `asset_id` | `BIGINT` | FK → `building_assets(id)` | NOT NULL | |
| `title` / `description` | `VARCHAR(180/500)` | | NOT NULL / NULL | |
| `frequency_days` | `INT` | | NOT NULL | |
| `next_due_date` | `DATE` | | NOT NULL | |
| `assigned_technician_id` | `BIGINT` | FK → `users(id)` | NULL | |
| `active` | `BOOLEAN` | | NOT NULL | `true` |
| `last_completed_at` | `TIMESTAMP` | | NULL | |
| `created_at` / `updated_at` | `TIMESTAMP` | | NOT NULL | |
- **Index (V2):** `idx_maint_sched_due_active (active, next_due_date)`.

#### 40. `maintenance_logs` – Nhật ký bảo trì thiết bị (V2)
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `asset_id` | `BIGINT` | FK → `building_assets(id)` | NOT NULL | |
| `schedule_id` | `BIGINT` | FK → `maintenance_schedules(id)` | NULL | |
| `performed_by_user_id` | `BIGINT` | FK → `users(id)` | NOT NULL | |
| `performed_at` | `TIMESTAMP` | | NOT NULL | |
| `result` | `VARCHAR(30)` | | NOT NULL | |
| `cost` | `DECIMAL(15,2)` | | NOT NULL | `0` |
| `summary` | `VARCHAR(1000)` | | NOT NULL | |
- **Index (V2):** `idx_maint_logs_asset_time (asset_id, performed_at DESC)`.

---

### Nhóm 9: Thông báo, Tài liệu, Chat & Đồng bộ Google Sheets (15 bảng)

#### 41. `announcements` – Bảng tin thông báo tòa nhà
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `title` / `content` | `VARCHAR(200)` / `TEXT` | | NOT NULL | |
| `target_type` | `VARCHAR(30)` | | NOT NULL | `ALL_RESIDENTS`\|`APARTMENT`\|`ROLE` |
| `target_role` | `VARCHAR(30)` | | NULL | |
| `target_apartment_id` | `BIGINT` | FK → `apartments(id)` | NULL | |
| `announcement_type` | `VARCHAR(30)` | | NOT NULL | `GENERAL`\|`MAINTENANCE`\|`BILLING`\|`URGENT` |
| `created_by_user_id` | `BIGINT` | FK → `users(id)` | NOT NULL | |
| `published_at` / `created_at` / `updated_at` | `TIMESTAMP` | | NOT NULL | |

#### 42. `notifications` – Thông báo cá nhân từng User
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `user_id` | `BIGINT` | FK → `users(id)` | NOT NULL | |
| `title` / `content` | `VARCHAR(200/500)` | | NOT NULL | |
| `type` | `VARCHAR(30)` | | NOT NULL | `NotificationType` enum |
| `reference_type` / `reference_id` | `VARCHAR(40)` / `BIGINT` | | NULL | |
| `is_read` | `BOOLEAN` | | NOT NULL | `false` |
| `read_at` / `created_at` | `TIMESTAMP` | | NULL / NOT NULL | |
- **Index (V1):** `idx_notifications_user_read_created (user_id, is_read, created_at DESC)`.

#### 43. `building_documents` – Kho tài liệu & nội quy (V3)
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `title` / `category` | `VARCHAR(200/40)` | | NOT NULL | |
| `description` / `content_summary` | `VARCHAR(500/2000)` | | NULL | |
| `file_name` / `stored_path` / `content_type` | `VARCHAR(255/500/100)` | | NOT NULL / NOT NULL / NULL | |
| `file_size` | `BIGINT` | | NOT NULL | `0` |
| `published` | `BOOLEAN` | | NOT NULL | `true` |
| `uploaded_by_user_id` | `BIGINT` | FK → `users(id)` | NULL | |
| `created_at` / `updated_at` | `TIMESTAMP` | | NOT NULL | |
- **Index (V3):** `idx_building_docs_pub_cat (published, category, created_at DESC)`.

#### 44. `chat_rooms` – Phòng chat (V7 + V8)
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `room_code` | `VARCHAR(80)` | UK | NOT NULL | |
| `name` / `description` | `VARCHAR(150/500)` | | NOT NULL / NULL | |
| `room_type` | `VARCHAR(30)` | | NOT NULL | `COMMUNITY`\|`FLOOR`\|`INTERNAL_MANAGEMENT`\|`INTERNAL_TECHNICIAN`\|`DIRECT`\|`CUSTOM_GROUP` |
| `floor_number` / `building_id` / `created_by_user_id` | `INT / BIGINT / BIGINT` | FK SQL ở V7 (`buildings`, `users`) | NULL | Trong JPA để kiểu scalar `Long` |
| `is_system_default` / `is_private` | `BOOLEAN` | | NOT NULL | `false` |
| `avatar_url` | `VARCHAR(600)` | | NULL | Thêm ở V8 |
| `last_message_id` / `last_message_sender_name` / `last_message_preview` / `last_message_at` | `BIGINT/VARCHAR(150/255)/TIMESTAMP` | | NULL | `last_message_sender_name` thêm ở V8 |
| `created_at` / `updated_at` | `TIMESTAMP` | | NOT NULL | |
- **Indexes (V7):** `idx_chat_rooms_type_floor`, `idx_chat_rooms_last_msg`.

#### 45. `chat_members` – Thành viên phòng chat & quyền kiểm duyệt (V7 + V8)
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `room_id` | `BIGINT` | FK → `chat_rooms(id) ON DELETE CASCADE`, UK(`room_id,user_id`) | NOT NULL | `uk_chat_members_room_user` |
| `user_id` | `BIGINT` | FK → `users(id) ON DELETE CASCADE`, UK(`room_id,user_id`) | NOT NULL | |
| `member_role` | `VARCHAR(20)` | | NOT NULL | `OWNER`\|`ADMIN`\|`MEMBER` |
| `is_active` / `is_auto_managed` / `muted` / `is_banned` / `is_restricted` | `BOOLEAN` | | NOT NULL | Mặc định `active=true`, còn lại `false` (`banned`/`restricted` thêm ở V8) |
| `restricted_reason` / `restricted_by_user_id` / `restricted_at` | `VARCHAR(300)/BIGINT/TIMESTAMP` | FK PG V8 → `users(id)` | NULL | Thêm ở V8 |
| `last_read_message_id` / `last_read_at` | `BIGINT / TIMESTAMP` | | NULL | |
| `joined_at` / `updated_at` | `TIMESTAMP` | | NOT NULL | |

#### 46. `chat_messages` – Tin nhắn chat (V7 + V8)
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `room_id` | `BIGINT` | FK → `chat_rooms(id) ON DELETE CASCADE`, UK(`room_id,sender_user_id,client_message_id`) | NOT NULL | |
| `sender_user_id` | `BIGINT` | FK → `users(id)`, UK composite | NOT NULL | |
| `reply_to_message_id` | `BIGINT` | FK → `chat_messages(id) ON DELETE SET NULL` | NULL | Self-referencing FK |
| `client_message_id` | `VARCHAR(80)` | UK composite | NULL | Idempotency |
| `message_type` | `VARCHAR(20)` | | NOT NULL | `TEXT`\|`IMAGE`\|`FILE`\|`MIXED`\|`SYSTEM` |
| `content` | `TEXT` | | NULL | |
| `is_recalled` / `recalled_by_user_id` / `recalled_at` | `BOOLEAN/BIGINT/TIMESTAMP` | | `NOT NULL(false)` / NULL | |
| `is_edited` / `edited_at` | `BOOLEAN/TIMESTAMP` | | `NOT NULL(false)` / NULL | V8 |
| `is_deleted` / `deleted_by_user_id` / `deleted_at` | `BOOLEAN/BIGINT/TIMESTAMP` | | `NOT NULL(false)` / NULL | V8 |
| `created_at` / `updated_at` | `TIMESTAMP` | | NOT NULL | |
- **Indexes (V7/V8):** `idx_chat_messages_room_id`, `idx_chat_messages_room_created`, `idx_chat_messages_room_deleted_id` (PG).

#### 47. `chat_message_attachments` – Tệp đính kèm tin nhắn (V7)
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `message_id` | `BIGINT` | FK → `chat_messages(id) ON DELETE CASCADE` | NOT NULL | |
| `room_id` / `uploader_user_id` | `BIGINT` | FK SQL ở V7 | NOT NULL | Scalar `Long` trong JPA |
| `file_name` / `stored_path` / `content_type` | `VARCHAR(255/600/120)` | | NOT NULL | |
| `file_size` | `BIGINT` | | NOT NULL | |
| `attachment_kind` | `VARCHAR(20)` | | NOT NULL | `IMAGE`\|`FILE` |
| `created_at` | `TIMESTAMP` | | NOT NULL | |

#### 48. `chat_message_reads` – Biên nhận đã đọc từng tin nhắn (V7)
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `message_id` | `BIGINT` | FK → `chat_messages(id) ON DELETE CASCADE`, UK(`message_id,user_id`) | NOT NULL | `uk_chat_reads_msg_user` |
| `room_id` | `BIGINT` | FK SQL V7 → `chat_rooms(id)` | NOT NULL | Scalar `Long` trong JPA |
| `user_id` | `BIGINT` | FK → `users(id) ON DELETE CASCADE`, UK | NOT NULL | |
| `read_at` | `TIMESTAMP` | | NOT NULL | |

#### 49. `chat_pinned_messages` – Tin nhắn được ghim trong phòng (V7)
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `room_id` | `BIGINT` | FK → `chat_rooms(id) ON DELETE CASCADE`, UK(`room_id,message_id`) | NOT NULL | `uk_chat_pinned_room_msg` |
| `message_id` | `BIGINT` | FK → `chat_messages(id) ON DELETE CASCADE`, UK | NOT NULL | |
| `pinned_by_user_id` | `BIGINT` | FK → `users(id)` | NOT NULL | |
| `is_active` | `BOOLEAN` | | NOT NULL | `true` |
| `pinned_at` / `unpinned_at` | `TIMESTAMP` | | NOT NULL / NULL | |

#### 50. `chat_user_blocks` – Danh sách chặn chat 1-1 giữa người dùng (V8)
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `blocker_user_id` | `BIGINT` | FK → `users(id) ON DELETE CASCADE`, UK(`blocker_user_id,blocked_user_id`) | NOT NULL | `uk_chat_user_blocks_pair` |
| `blocked_user_id` | `BIGINT` | FK → `users(id) ON DELETE CASCADE`, UK | NOT NULL | |
| `reason` | `VARCHAR(300)` | | NULL | |
| `created_at` | `TIMESTAMP` | | NOT NULL | |

#### 51. `google_sheets_config` – Cấu hình kết nối Google Sheets (V4)
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `enabled` / `paused` | `BOOLEAN` | | NOT NULL | `false` |
| `spreadsheet_id` / `spreadsheet_name` | `VARCHAR(180/200)` | | NULL | `"HOMEHUB - BUILDING MANAGEMENT"` |
| `sync_mode` / `sync_interval_seconds` | `VARCHAR(20) / INT` | | NOT NULL | `"MANUAL"` / `300` |
| `enabled_modules` / `last_cursor` | `VARCHAR(1000/120)` | | NULL | |
| `last_sync_at` | `TIMESTAMP` | | NULL | |
| `updated_by_user_id` | `BIGINT` | FK → `users(id)` | NULL | |
| `updated_at` | `TIMESTAMP` | | NOT NULL | |

#### 52. `google_sheets_entity_mappings` – Ánh xạ `stableKey` giữa bản ghi DB và dòng Sheet (V4)
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `module_name` | `VARCHAR(40)` | UK(`module_name,entity_id`) | NOT NULL | `uk_gs_mapping_mod_entity` |
| `entity_id` | `BIGINT` | UK composite | NOT NULL | |
| `stable_key` | `VARCHAR(80)` | UK | NOT NULL | |
| `sheet_name` | `VARCHAR(80)` | | NOT NULL | |
| `last_synced_version` / `last_remote_hash` / `last_synced_at` / `last_sync_source` | `BIGINT/VARCHAR(128)/TIMESTAMP/VARCHAR(30)` | | NULL | Default version `0`, source `"HOMEHUB"` |

#### 53. `google_sheets_sync_queue` – Hàng đợi đẩy dữ liệu bất đồng bộ (V4)
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `module_name` / `entity_id` | `VARCHAR(40) / BIGINT` | | NOT NULL | |
| `action` / `status` | `VARCHAR(20)` | | NOT NULL | `"UPSERT"` / `"PENDING"` |
| `retry_count` / `next_retry_at` / `last_error` | `INT / TIMESTAMP / VARCHAR(1000)` | | NOT NULL(`0`) / NULL / NULL | |
| `created_at` / `updated_at` | `TIMESTAMP` | | NOT NULL | |
- **Index (V4):** `idx_gs_queue_status_retry (status, next_retry_at, created_at)`.

#### 54. `google_sheets_sync_logs` – Nhật ký các phiên đồng bộ (V4)
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `module_name` / `sheet_name` / `direction` / `sync_mode` | `VARCHAR(40/80/30/20)` | | NOT NULL (trừ `sheet_name`) | |
| `success_count` / `failed_count` | `INT` | | NOT NULL | `0` |
| `status` / `error_message` | `VARCHAR(20/1000)` | | NOT NULL / NULL | |
| `actor_user_id` / `actor_username` | `BIGINT / VARCHAR(80)` | FK SQL V4 PG → `users(id)` | NULL | Scalar `Long` trong JPA |
| `started_at` / `finished_at` | `TIMESTAMP` | | NOT NULL / NULL | |
- **Index (V4):** `idx_gs_logs_time (started_at DESC)`.

#### 55. `google_sheets_conflicts` – Xung đột dữ liệu hai chiều chờ phân giải (V4)
| Cột | Kiểu dữ liệu | PK/FK/UK | Nullable | Mặc định / Ghi chú |
|---|---|---|---|---|
| `id` | `BIGINT` | PK | NOT NULL | |
| `module_name` / `entity_id` / `stable_key` / `sheet_name` | `VARCHAR(40)/BIGINT/VARCHAR(80)/VARCHAR(80)` | | NOT NULL | |
| `local_snapshot_json` / `remote_snapshot_json` | `TEXT` | | NULL | |
| `local_version` / `remote_version` | `BIGINT` | | NULL | |
| `status` | `VARCHAR(35)` | | NOT NULL | `"OPEN"` |
| `resolved_by_user_id` | `BIGINT` | FK → `users(id)` | NULL | |
| `resolved_at` / `resolution_note` | `TIMESTAMP / VARCHAR(500)` | | NULL | |
| `created_at` | `TIMESTAMP` | | NOT NULL | |
- **Index (V4):** `idx_gs_conflicts_status (status, created_at DESC)`.

---

## 3. Tổng hợp Quan hệ 1-1, 1-N, N-N & Cascade Behavior

| Quan hệ tiêu biểu | Loại | Cascade / Hành vi xóa |
|---|---|---|
| `User` ↔ `Resident` | `1-1` (`residents.user_id` unique) | Không cascade delete; khóa User đặt `Resident.status = INACTIVE`. |
| `Complaint` ↔ `ComplaintRating` | `1-1` (`complaint_ratings.complaint_id` unique) | Quản lý qua Repository. |
| `User` ↔ `Role` (qua `UserRole`) | `N-N` | `User.userRoles` dùng `CascadeType.ALL, orphanRemoval = true`. |
| `Invoice` → `InvoiceItem` | `1-N` | `CascadeType.ALL, orphanRemoval = true`. |
| `UtilityTariff` → `UtilityTariffTier` | `1-N` | `CascadeType.ALL, orphanRemoval = true` + SQL `ON DELETE CASCADE`. |
| `ChatRoom` → `ChatMember` / `ChatMessage` / `ChatPinnedMessage` | `1-N` | Hibernate `@OnDelete(action = CASCADE)` + SQL V7 `ON DELETE CASCADE`. |
| `ChatMessage` → `ChatMessageAttachment` / `ChatMessageRead` / `ChatPinnedMessage` | `1-N` | `@OnDelete(CASCADE)` + SQL `ON DELETE CASCADE`. |
| `ChatMessage` → `ChatMessage` (`reply_to_message_id`) | Self `1-N` | SQL V7 `ON DELETE SET NULL`. |
| `Building` → `Floor` → `Apartment` | `1-N` → `1-N` | Không cascade delete; Service chặn xóa nếu còn dữ liệu con active. |

---

## 4. Lịch sử Flyway Migration (`V1`–`V8`) & Điểm khác biệt Entity vs DB vật lý

### 4.1. Bảng tóm tắt Flyway `V1`–`V8`
- **`V1__constraints_and_indexes.sql`**: Xóa constraint unique cứng trên `apartments` (`PG`), tạo 4 partial unique index (`apartments`, `complaint_assignments`, `vehicles`) trên PostgreSQL và 11 index hiệu năng chung cho PG & MySQL.
- **`V2__utility_and_maintenance.sql`**: Tạo 4 bảng (`utility_meter_readings`, `building_assets`, `maintenance_schedules`, `maintenance_logs`) trên PG + 3 index trên cả 2 dialect.
- **`V3__building_documents.sql`**: Tạo bảng `building_documents` (PG) + index `idx_building_docs_pub_cat`.
- **`V4__contracts_invoices_google_sheets.sql`**: Tạo 7 bảng (`apartment_contracts`, `contract_histories`, `google_sheets_*`) trên cả PG (có FK SQL) & MySQL (không FK SQL).
- **`V5__nullable_resident_phone.sql`**: Nới lỏng `residents.phone` và `residents.id_card_number` thành nullable.
- **`V6__ai_utility_meter_and_tariffs.sql`**: Tạo 4 bảng biểu giá & kỳ ghi (`utility_billing_periods`, `utility_tariffs`, `utility_tariff_tiers`, `utility_tariff_histories`), bổ sung cột AI Vision/Tariff cho `utility_meter_readings` & `calculation_detail_json` cho `invoice_items` trên **PG** (MySQL V6 chỉ chỉnh nullable 2 cột).
- **`V7__floating_realtime_chat.sql`**: Tạo 6 bảng chat (`chat_rooms`, `chat_members`, `chat_messages`, `chat_message_attachments`, `chat_message_reads`, `chat_pinned_messages`).
- **`V8__chat_enhancements.sql`**: Bổ sung cột `avatar_url`, `last_message_sender_name`, `is_banned`, `is_restricted`, `is_edited`, `is_deleted` và tạo bảng `chat_user_blocks`.

### 4.2. Khác biệt quan trọng giữa JPA Entity (Class) và CSDL vật lý (ERD)
1. **FK dạng Scalar `Long` trong Entity nhưng có FK SQL ở DB (hoặc ngược lại):**
   - `ChatRoom.buildingId`, `ChatRoom.createdByUserId`, `ChatMember.restrictedByUserId`, `ChatMessage.recalledByUserId`, `ChatMessage.deletedByUserId`, `ChatMessageAttachment.roomId`, `ChatMessageAttachment.uploaderUserId`, `ChatMessageRead.roomId`, `GoogleSheetsSyncLog.actorUserId`, `ApartmentContract.linkedOwnerId`, `ApartmentContract.linkedResidencyId`: Trong Java Entity khai báo kiểu `Long` thuần thay vì `@ManyToOne`, nhưng trong Flyway PostgreSQL (`V4`, `V7`, `V8`) vẫn có `FOREIGN KEY` vật lý!
   - Ngược lại, `ApartmentOwner.sourceRequestId`, `ApartmentResident.sourceRequestId`, `ResidencyRelationshipLog.requestId`, `ResidentInvitation.residencyRequestId`, `UtilityMeterReading.tariffId`, `UtilityMeterReading.billedInvoiceId`, `UtilityTariffHistory.tariffId` là **tham chiếu lỏng (loose ID)** ở cả Java lẫn SQL (không tạo FK vật lý để giữ log/snapshot độc lập).
2. **Partial Unique Index chỉ tồn tại trên PostgreSQL & `PostgresSchemaHardener`:** MySQL không hỗ trợ `CREATE UNIQUE INDEX ... WHERE ...`, nên MySQL dựa hoàn toàn vào kiểm tra ở `BuildingService` / `VehicleService` / `ComplaintService`.
3. **V6 MySQL vs Hibernate:** Trên Docker Compose MySQL nếu bật `JPA_DDL_AUTO=validate` mà không chạy `update` trước thì các cột mới thêm ở V6 PostgreSQL cần được cập nhật vào schema MySQL tương ứng.

---

<!-- SOURCE: docs/system-analysis-design/09-api-documentation.md -->

# 09. TÀI LIỆU ĐẶC TẢ API (API DOCUMENTATION)

Tài liệu đặc tả **100% REST endpoints (20 Controller)** và **STOMP WebSocket endpoints (`ChatWebSocketController`)** thực tế đang hoạt động trong HomeHub Backend (`com.buildingcare.controller`).

---

## 1. Quy ước chung về Request, Response & Error Handling

### 1.1. Phong bì phản hồi chuẩn (`ApiResponse<T>`)
Mọi endpoint JSON đều trả về:
```json
{
  "success": true,
  "message": "Thành công",
  "data": { ... },
  "timestamp": "2026-12-15T10:00:00"
}
```
*(Riêng các endpoint tải file nhị phân trả `ResponseEntity<Resource>` hoặc `ResponseEntity<byte[]>` với `Content-Type` tương ứng: `application/pdf`, `image/png`, `text/csv`, `application/vnd.openxmlformats-officedocument.spreadsheetml.sheet`).*

### 1.2. Xử lý lỗi tập trung (`GlobalExceptionHandler.java`)
| Exception | HTTP Status | Tình huống phát sinh |
|---|---|---|
| `ResourceNotFoundException` | `404 Not Found` | Không tìm thấy bản ghi theo ID/mã |
| `BusinessException` / `IllegalArgumentException` | `400 Bad Request` | Vi phạm quy tắc nghiệp vụ hoặc tham số sai |
| `MethodArgumentNotValidException` / `ConstraintViolationException` | `400 Bad Request` | Lỗi `@Valid` trên Request DTO (trả map `field -> message` trong `data`) |
| `ConflictException` | `409 Conflict` | Trùng mã căn hộ, biển số, username, CCCD, mã giao dịch, hóa đơn cùng kỳ |
| `UnauthorizedException` / `AuthenticationException` | `401 Unauthorized` | Chưa đăng nhập, sai mật khẩu, JWT hết hạn hoặc refresh token bị thu hồi |
| `ForbiddenException` / `AccessDeniedException` | `403 Forbidden` | Thiếu role `@PreAuthorize` hoặc vi phạm kiểm soát sở hữu dữ liệu (IDOR) |
| `TooManyRequestsException` | `429 Too Many Requests` | Vượt ngưỡng Rate Limiter (`PasswordReset`, `AiChat`, `Chat`) |
| `MaxUploadSizeExceededException` | `413 Payload Too Large` | File vượt giới hạn multipart |
| `Exception` (chưa bắt riêng) | `500 Internal Server Error` | Lỗi hệ thống không mong đợi |

---

## 2. Danh mục toàn bộ Endpoint theo từng Controller (21 Controllers)

### 2.1. `AuthController` (`/api/auth`) – Baseline `SecurityConfig`
| Method | Endpoint | Mô tả | Auth | Role | Request DTO / Params | Response (`data`) |
|---|---|---|---|---|---|---|
| `POST` | `/api/auth/login` | Đăng nhập hệ thống | Không | Public | `LoginRequest` (`username`, `password`) + Header `X-Client-Platform` | `AuthResponse` (set cookie nếu Web) |
| `POST` | `/api/auth/register` | Tự đăng ký Cư dân | Không | Public | `RegisterRequest` (`fullName`, `email`, `phone`, `password` 8+ hoa/thường/số, `confirmPassword`) | `AuthResponse` |
| `POST` | `/api/auth/forgot-password` | Gửi email đặt lại MK (Rate limit 3/300s) | Không | Public | `ForgotPasswordRequest` (`email`) | `Void` |
| `POST` | `/api/auth/reset-password` | Đặt lại MK từ token email | Không | Public | `ResetPasswordRequest` (`token`, `newPassword`, `confirmPassword`) | `Void` |
| `POST` | `/api/auth/refresh` | Làm mới Access Token & xoay vòng Refresh | Cookie / Body | Public | Cookie `bc_refresh_token` hoặc `{ refreshToken }` (Native) | `AuthResponse` |
| `POST` | `/api/auth/logout` | Đăng xuất & thu hồi Refresh Token | Cookie / Body | Public | Cookie hoặc `{ refreshToken }` | `Void` |
| `POST` | `/api/auth/change-password` | Đổi mật khẩu đang đăng nhập | JWT | `AUTH` | `ChangePasswordRequest` (`currentPassword`, `newPassword`, `confirmPassword`) | `Void` |
| `GET` | `/api/auth/me` | Lấy profile user hiện tại | JWT | `AUTH` | — | `AuthResponse.UserProfileDto` |

### 2.2. `UserController` (`/api`)
| Method | Endpoint | Mô tả | Auth | Role | Request DTO / Params | Response (`data`) |
|---|---|---|---|---|---|---|
| `GET` | `/api/users` | Tìm kiếm & phân trang tài khoản | JWT | `ADMIN` | `?keyword&status&role&page=0&size=10` | `PageResponse<UserResponse>` |
| `GET` | `/api/users/{id}` | Chi tiết user | JWT | `ADMIN` | Path `id` | `UserResponse` |
| `POST` | `/api/users` | Tạo user mới (`201`) | JWT | `ADMIN` | `CreateUserRequest` | `UserResponse` |
| `PUT` | `/api/users/{id}` | Cập nhật user | JWT | `ADMIN` | `UpdateUserRequest` | `UserResponse` |
| `PATCH` | `/api/users/{id}/status` | Khóa / Mở khóa user *(không gắn `@Valid`)* | JWT | `ADMIN` | `UpdateStatusRequest` (`status`) | `UserResponse` |
| `PUT` | `/api/users/{id}/roles` | Gán tập vai trò mới | JWT | `ADMIN` | `AssignRolesRequest` (`roles` `@NotEmpty`) | `UserResponse` |
| `POST` | `/api/users/{id}/send-reset` | Admin phát hành reset password cho user | JWT | `ADMIN` | Path `id` | `Map<String, Object>` |
| `GET` | `/api/users/technicians` | Danh sách KTV đang hoạt động | JWT | `ADMIN`, `MANAGER` | — | `List<UserResponse>` |
| `GET` | `/api/roles` | Danh sách tất cả Role *(UI chưa dùng)* | JWT | `ADMIN` | — | `List<RoleResponse>` |
| `GET` | `/api/activity-logs` | Tra cứu nhật ký hoạt động | JWT | `ADMIN` | `?keyword&entityType&from&to&page=0&size=20` | `PageResponse<ActivityLogResponse>` |
| `GET` | `/api/settings/public` | Thông số công khai tòa nhà | JWT | `AUTH` | — | `Map<String, String>` |
| `GET` | `/api/settings` | Danh sách cấu hình hệ thống | JWT | `ADMIN`, `MANAGER`, `ACCOUNTANT` | — | `List<SystemSettingDto>` |
| `PUT` | `/api/settings/{key}` | Cập nhật giá trị cấu hình | JWT | `ADMIN` | `UpdateSettingRequest` (`settingValue`) | `SystemSettingDto` |

### 2.3. `BuildingController` (`/api`)
| Method | Endpoint | Mô tả | Auth | Role | Request DTO / Params | Response (`data`) |
|---|---|---|---|---|---|---|
| `GET` | `/api/buildings` | Danh sách tòa nhà | JWT | `AUTH` | — | `List<BuildingResponse>` |
| `POST` | `/api/buildings` | Tạo tòa nhà (`201`) | JWT | `ADMIN`, `MANAGER` | `BuildingRequest` | `BuildingResponse` |
| `PUT` | `/api/buildings/{id}` | Cập nhật tòa nhà | JWT | `ADMIN`, `MANAGER` | `BuildingRequest` | `BuildingResponse` |
| `DELETE` | `/api/buildings/{id}` | Xóa tòa nhà | JWT | `ADMIN`, `MANAGER` | Path `id` | `Void` |
| `GET` | `/api/floors` | Danh sách tầng | JWT | `ADMIN`, `MANAGER`, `ACCOUNTANT` | `?buildingId` | `List<FloorResponse>` |
| `POST` | `/api/floors` | Tạo tầng (`201`) | JWT | `ADMIN`, `MANAGER` | `FloorRequest` (`floorNumber >= 1`, `name`) | `FloorResponse` |
| `PUT` | `/api/floors/{id}` | Cập nhật tầng | JWT | `ADMIN`, `MANAGER` | `FloorRequest` | `FloorResponse` |
| `DELETE` | `/api/floors/{id}` | Xóa tầng | JWT | `ADMIN`, `MANAGER` | Path `id` | `Void` |
| `GET` | `/api/floors/{id}/apartments` | Căn hộ theo tầng | JWT | `ADMIN`, `MANAGER`, `ACCOUNTANT` | Path `id` | `List<ApartmentResponse>` |
| `GET` | `/api/apartments` | Lọc & phân trang căn hộ | JWT | `ADMIN`, `MANAGER`, `ACCOUNTANT` | `?keyword&buildingId&floorId&floorNumber&status&page=0&size=10` | `PageResponse<ApartmentResponse>` |
| `GET` | `/api/apartments/my` | Danh sách căn hộ của cư dân | JWT | `RESIDENT` | — | `List<ApartmentResponse>` |
| `GET` | `/api/apartments/{id}` | Chi tiết căn hộ *(IDOR check nếu `RESIDENT`)* | JWT | `ADMIN`, `MANAGER`, `ACCOUNTANT`, `RESIDENT` | Path `id` | `ApartmentResponse` |
| `POST` | `/api/apartments` | Tạo căn hộ (`201`) | JWT | `ADMIN`, `MANAGER` | `ApartmentRequest` (`area >= 10`, `roomCount >= 1`) | `ApartmentResponse` |
| `PUT` | `/api/apartments/{id}` | Cập nhật căn hộ | JWT | `ADMIN`, `MANAGER` | `ApartmentRequest` | `ApartmentResponse` |
| `DELETE` | `/api/apartments/{id}` | Xóa mềm căn hộ | JWT | `ADMIN`, `MANAGER` | Path `id` | `Void` |
| `GET` | `/api/residents` | Tìm kiếm hồ sơ cư dân | JWT | `ADMIN`, `MANAGER` | `?keyword&status&page=0&size=10` | `PageResponse<ResidentResponse>` |
| `GET` | `/api/residents/me` | Hồ sơ cư dân hiện tại | JWT | `RESIDENT` | — | `ResidentResponse` |
| `GET` | `/api/residents/{id}` | Chi tiết cư dân *(IDOR check nếu `RESIDENT`)* | JWT | `ADMIN`, `MANAGER`, `RESIDENT` | Path `id` | `ResidentResponse` |
| `POST` | `/api/residents` | Tạo hồ sơ cư dân (`201`) | JWT | `ADMIN`, `MANAGER` | `ResidentRequest` | `ResidentResponse` |
| `PUT` | `/api/residents/{id}` | Cập nhật hồ sơ cư dân | JWT | `ADMIN`, `MANAGER` | `ResidentRequest` | `ResidentResponse` |
| `POST` | `/api/residents/assign` | Gán cư dân vào căn hộ | JWT | `ADMIN`, `MANAGER` | `AssignResidentRequest` | `ResidencyItemDto` |
| `POST` | `/api/residents/residencies/{residencyId}/end` | Kết thúc cư trú | JWT | `ADMIN`, `MANAGER` | `EndResidencyRequest` | `ResidencyItemDto` |
| `POST` | `/api/residents/residencies/{residencyId}/move` | Chuyển sang căn hộ mới | JWT | `ADMIN`, `MANAGER` | `MoveApartmentRequest` | `ResidencyItemDto` |

### 2.4. `ResidencyController` (`/api`) – Xác thực Cư trú & Lời mời
| Method | Endpoint | Mô tả | Auth | Role | Request DTO / Params | Response (`data`) |
|---|---|---|---|---|---|---|
| `GET` | `/api/apartments/directory` | Danh bạ căn hộ rút gọn | JWT | `ADMIN`, `MANAGER`, `RESIDENT` | — | `List<ApartmentDirectoryItemDto>` |
| `GET` | `/api/apartments/lookup` | Tra cứu căn hộ theo mã | JWT | `ADMIN`, `MANAGER`, `RESIDENT` | `?code&floorNumber` | `ApartmentLookupDto` |
| `GET` | `/api/apartments/lookup-by-location` | Tra cứu theo tòa/tầng/số phòng | JWT | `ADMIN`, `MANAGER`, `RESIDENT` | `?buildingId&floorNumber&apartmentNumber` | `ApartmentLookupDto` |
| `GET` | `/api/residents/me/apartments` | Tổng quan căn hộ, chủ hộ, thành viên của tôi | JWT | `RESIDENT` | — | `List<MyApartmentOverviewDto>` |
| `GET` | `/api/residents/me/invitations` | Lời mời đã gửi / nhận | JWT | `RESIDENT`, `ADMIN`, `MANAGER` | — | `List<InvitationResponse>` |
| `POST` | `/api/residents/me/invitations` | Tạo lời mời thành viên (`201`) | JWT | `RESIDENT`, `ADMIN`, `MANAGER` | `CreateInvitationRequest` | `InvitationResponse` |
| `POST` | `/api/residents/me/invitations/{id}/accept` | Chấp nhận lời mời | JWT | `RESIDENT` | Path `id` | `ResidencyRequestResponse` |
| `POST` | `/api/residents/me/invitations/{id}/cancel` | Hủy lời mời | JWT | `RESIDENT`, `ADMIN`, `MANAGER` | Path `id` | `Void` |
| `POST` | `/api/residency-requests` | Gửi yêu cầu xác thực cư trú online (`201`) | JWT | `RESIDENT` | `CreateResidencyRequest` | `ResidencyRequestResponse` |
| `GET` | `/api/residency-requests/my` | Danh sách yêu cầu của tôi | JWT | `RESIDENT` | — | `List<ResidencyRequestResponse>` |
| `GET` | `/api/residency-requests/{id}` | Chi tiết yêu cầu *(IDOR check)* | JWT | `RESIDENT`, `ADMIN`, `MANAGER` | Path `id` | `ResidencyRequestResponse` |
| `PUT` | `/api/residency-requests/{id}/resubmit` | Nộp lại hồ sơ bổ sung | JWT | `RESIDENT` | `ResubmitResidencyRequest` | `ResidencyRequestResponse` |
| `POST` | `/api/residency-requests/{id}/cancel` | Hủy yêu cầu đang chờ | JWT | `RESIDENT` | Path `id` | `ResidencyRequestResponse` |
| `POST` | `/api/residency-requests/{id}/documents` | Upload giấy tờ hồ sơ (`201`) | JWT | `RESIDENT`, `ADMIN`, `MANAGER` | Multipart `documentType`, `file` | `ResidencyDocumentDto` |
| `GET` | `/api/residency-documents/{docId}/download` | Tải giấy tờ bảo mật *(IDOR check)* | JWT | `RESIDENT`, `ADMIN`, `MANAGER` | Path `docId` | `Resource` (stream) |
| `POST` | `/api/residents/{id}/send-activation` | Gửi kích hoạt tài khoản cho cư dân offline | JWT | `ADMIN`, `MANAGER` | Path `id` | `Map<String, Object>` |
| `GET` | `/api/manager/residency-requests` | BQL lọc danh sách yêu cầu cư trú | JWT | `ADMIN`, `MANAGER` | `?keyword&requestType&status&page=0&size=10` | `PageResponse<ResidencyRequestResponse>` |
| `GET` | `/api/manager/residency-requests/{id}` | BQL xem chi tiết yêu cầu | JWT | `ADMIN`, `MANAGER` | Path `id` | `ResidencyRequestResponse` |
| `POST` | `/api/manager/residency-requests/offline` | Tạo & duyệt cư trú tại quầy (`201`) | JWT | `ADMIN`, `MANAGER` | `OfflineResidencyRequest` | `ResidencyRequestResponse` |
| `POST` | `/api/manager/residency-requests/{id}/approve` | Phê duyệt yêu cầu cư trú | JWT | `ADMIN`, `MANAGER` | Path `id` | `ResidencyRequestResponse` |
| `POST` | `/api/manager/residency-requests/{id}/request-more-info` | Yêu cầu bổ sung giấy tờ | JWT | `ADMIN`, `MANAGER` | `RequestMoreInfoRequest` | `ResidencyRequestResponse` |
| `POST` | `/api/manager/residency-requests/{id}/reject` | Từ chối yêu cầu cư trú | JWT | `ADMIN`, `MANAGER` | `RejectResidencyRequest` | `ResidencyRequestResponse` |
| `POST` | `/api/manager/tenancies/expire-overdue` | Quét hết hạn hợp đồng thuê | JWT | `ADMIN`, `MANAGER` | — | `Map<String, Integer>` |
| `POST` | `/api/manager/tenancies/{residencyId}/renew` | Gia hạn cư trú thuê | JWT | `ADMIN`, `MANAGER` | `RenewTenancyRequest` | `ResidencyItemDto` |
| `POST` | `/api/manager/ownerships/{ownerId}/end` | Kết thúc quyền sở hữu | JWT | `ADMIN`, `MANAGER` | `EndOwnershipRequest` | `ApartmentOwnerDto` |

### 2.5. `ContractController` (`/api/contracts`)
| Method | Endpoint | Mô tả | Auth | Role | Request DTO / Params | Response (`data`) |
|---|---|---|---|---|---|---|
| `GET` | `/api/contracts` | Tìm kiếm & lọc hợp đồng | JWT | `ADMIN`, `MANAGER` | `?keyword&apartmentId&contractType&status&startFrom&startTo&page=0&size=10` | `PageResponse<ContractResponse>` |
| `GET` | `/api/contracts/my` | Hợp đồng của cư dân | JWT | `RESIDENT` | — | `List<ContractResponse>` |
| `GET` | `/api/contracts/alerts-summary` | Thống kê hợp đồng chờ duyệt / sắp hết hạn | JWT | `ADMIN`, `MANAGER` | — | `ContractAlertSummaryDto` |
| `GET` | `/api/contracts/{id}` | Chi tiết hợp đồng *(IDOR check nếu `RESIDENT`)* | JWT | `ADMIN`, `MANAGER`, `RESIDENT` | Path `id` | `ContractResponse` |
| `POST` | `/api/contracts` | Tạo hợp đồng (`201`) | JWT | `ADMIN`, `MANAGER` | `SaveContractRequest` | `ContractResponse` |
| `PUT` | `/api/contracts/{id}` | Sửa hợp đồng (khi chưa ACTIVE/TERMINATED/EXPIRED) | JWT | `ADMIN`, `MANAGER` | `SaveContractRequest` | `ContractResponse` |
| `POST` | `/api/contracts/{id}/document` | Upload file hợp đồng PDF/ảnh | JWT | `ADMIN`, `MANAGER` | Multipart `file` | `ContractResponse` |
| `GET` | `/api/contracts/{id}/document/download` | Xem/tải file hợp đồng *(IDOR check)* | JWT | `ADMIN`, `MANAGER`, `RESIDENT` | `?attachment=false` | `Resource` |
| `POST` | `/api/contracts/{id}/verify` | Phê duyệt hợp đồng → `ACTIVE` | JWT | `ADMIN`, `MANAGER` | `VerifyContractRequest` (optional) | `ContractResponse` |
| `POST` | `/api/contracts/{id}/reject` | Từ chối hợp đồng → `REJECTED` | JWT | `ADMIN`, `MANAGER` | `ReasonRequest` | `ContractResponse` |
| `POST` | `/api/contracts/{id}/request-more-info` | Yêu cầu bổ sung → `NEED_MORE_INFO` | JWT | `ADMIN`, `MANAGER` | `ReasonRequest` | `ContractResponse` |
| `POST` | `/api/contracts/{id}/extend` | Gia hạn hợp đồng | JWT | `ADMIN`, `MANAGER` | `ExtendContractRequest` | `ContractResponse` |
| `POST` | `/api/contracts/{id}/terminate` | Chấm dứt hợp đồng → `TERMINATED` | JWT | `ADMIN`, `MANAGER` | `ReasonRequest` | `ContractResponse` |

### 2.6. `VehicleController` (`/api/vehicles`)
| Method | Endpoint | Mô tả | Auth | Role | Request DTO / Params | Response (`data`) |
|---|---|---|---|---|---|---|
| `GET` | `/api/vehicles` | Lọc danh sách xe | JWT | `ADMIN`, `MANAGER`, `ACCOUNTANT` | `?keyword&apartmentId&vehicleType&status&page=0&size=10` | `PageResponse<VehicleResponse>` |
| `GET` | `/api/vehicles/my` | Xe thuộc căn hộ cư dân | JWT | `RESIDENT` | — | `List<VehicleResponse>` |
| `POST` | `/api/vehicles` | Đăng ký xe mới (`201`, IDOR check) | JWT | `ADMIN`, `MANAGER`, `RESIDENT` | `VehicleRequest` | `VehicleResponse` |
| `PUT` | `/api/vehicles/{id}` | Cập nhật thông tin xe *(IDOR check)* | JWT | `ADMIN`, `MANAGER`, `RESIDENT` | `VehicleRequest` | `VehicleResponse` |
| `DELETE` | `/api/vehicles/{id}` | Ngừng thẻ xe `INACTIVE` *(IDOR check)* | JWT | `ADMIN`, `MANAGER`, `RESIDENT` | Path `id` | `VehicleResponse` |

### 2.7. `FinanceController` (`/api`)
| Method | Endpoint | Mô tả | Auth | Role | Request DTO / Params | Response (`data`) |
|---|---|---|---|---|---|---|
| `GET` | `/api/fees` | Danh sách loại phí | JWT | `ADMIN`, `MANAGER`, `ACCOUNTANT`, `RESIDENT` | `?onlyActive=false` | `List<FeeTypeResponse>` |
| `POST` | `/api/fees` | Tạo loại phí (`201`) | JWT | `ADMIN`, `ACCOUNTANT` | `FeeTypeRequest` | `FeeTypeResponse` |
| `PUT` | `/api/fees/{id}` | Sửa loại phí | JWT | `ADMIN`, `ACCOUNTANT` | `FeeTypeRequest` | `FeeTypeResponse` |
| `GET` | `/api/invoices` | Lọc & phân trang hóa đơn | JWT | `ADMIN`, `MANAGER`, `ACCOUNTANT` | `?keyword&apartmentId&billingMonth&billingYear&status&page=0&size=10` | `PageResponse<InvoiceResponse>` |
| `GET` | `/api/invoices/my` | Hóa đơn của cư dân | JWT | `RESIDENT` | — | `List<InvoiceResponse>` |
| `GET` | `/api/invoices/{id}` | Chi tiết hóa đơn *(IDOR check)* | JWT | `ADMIN`, `MANAGER`, `ACCOUNTANT`, `RESIDENT` | Path `id` | `InvoiceResponse` |
| `POST` | `/api/invoices` | Tạo hóa đơn lẻ (`201`) | JWT | `ADMIN`, `ACCOUNTANT` | `CreateInvoiceRequest` | `InvoiceResponse` |
| `PUT` | `/api/invoices/{id}` | Cập nhật hóa đơn chưa thu tiền | JWT | `ADMIN`, `ACCOUNTANT` | `UpdateInvoiceRequest` | `InvoiceResponse` |
| `POST` | `/api/invoices/{id}/cancel` | Hủy hóa đơn chưa thu tiền | JWT | `ADMIN`, `ACCOUNTANT` | `CancelInvoiceRequest` | `InvoiceResponse` |
| `POST` | `/api/invoices/generate-batch` | Sinh hóa đơn hàng loạt (`201`) | JWT | `ADMIN`, `ACCOUNTANT` | `GenerateBatchInvoiceRequest` | `BatchInvoiceResultDto` |
| `POST` | `/api/invoices/mark-overdue` | Quét & gắn `OVERDUE` | JWT | `ADMIN`, `ACCOUNTANT` | — | `Map<String, Integer>` |
| `GET` | `/api/payments` | Lọc giao dịch thanh toán | JWT | `ADMIN`, `MANAGER`, `ACCOUNTANT` | `?keyword&status&method&apartmentId&page=0&size=10` | `PageResponse<PaymentResponse>` |
| `POST` | `/api/payments` | Tạo giao dịch / gửi chứng từ (`201`) | JWT | `ADMIN`, `ACCOUNTANT`, `RESIDENT` | `CreatePaymentRequest` | `PaymentResponse` |
| `POST` | `/api/payments/{id}/confirm` | Xác nhận thu tiền | JWT | `ADMIN`, `ACCOUNTANT` | Path `id` | `PaymentResponse` |
| `POST` | `/api/payments/{id}/reject` | Từ chối chứng từ | JWT | `ADMIN`, `ACCOUNTANT` | `RejectPaymentRequest` | `PaymentResponse` |
| `GET` | `/api/payment-accounts` | Danh sách TK ngân hàng | JWT | `ADMIN`, `MANAGER`, `ACCOUNTANT`, `RESIDENT` | — | `List<PaymentAccountDto>` |
| `POST` | `/api/payment-accounts` | Thêm TK ngân hàng (`201`) | JWT | `ADMIN`, `ACCOUNTANT` | `PaymentAccountRequest` | `PaymentAccountDto` |
| `PUT` | `/api/payment-accounts/{id}` | Sửa TK ngân hàng | JWT | `ADMIN`, `ACCOUNTANT` | `PaymentAccountRequest` | `PaymentAccountDto` |

### 2.8. `UtilityMeterController` (`/api/utility-readings`)
| Method | Endpoint | Mô tả | Auth | Role | Request DTO / Params | Response (`data`) |
|---|---|---|---|---|---|---|
| `GET` | `/api/utility-readings` | Danh sách chỉ số theo kỳ | JWT | `ADMIN`, `MANAGER`, `ACCOUNTANT` | `?year&month&utilityType=ELECTRICITY&floorNumber&status&keyword` | `List<MeterReadingRowDto>` |
| `GET` | `/api/utility-readings/overview` | Thống kê tiến độ kỳ ghi | JWT | `ADMIN`, `MANAGER`, `ACCOUNTANT` | `?year&month&utilityType=ELECTRICITY` | `UtilityOverviewDto` |
| `POST` | `/api/utility-readings/batch` | Nhập hàng loạt chỉ số | JWT | `ADMIN`, `MANAGER`, `ACCOUNTANT` | `BatchMeterReadingRequest` | `List<MeterReadingRowDto>` |
| `POST` | `/api/utility-readings/ai-scan` | AI Vision đọc ảnh đồng hồ | JWT | `ADMIN`, `MANAGER`, `ACCOUNTANT`, `TECHNICIAN` | `?apartmentId&utilityType&billingYear&billingMonth` + Part `file` | `AiMeterScanResponse` |
| `POST` | `/api/utility-readings/technician-submit` | KTV nộp chỉ số công tơ | JWT | `TECHNICIAN` | `TechnicianReadingRequest` | `MeterReadingRowDto` |
| `GET` | `/api/utility-readings/my-tasks` | Nhiệm vụ ghi chỉ số của KTV | JWT | `TECHNICIAN` | `?year&month&utilityType` | `List<MeterReadingRowDto>` |
| `POST` | `/api/utility-readings/{id}/confirm` | Xác nhận chốt số & áp bậc thang | JWT | `ADMIN`, `MANAGER`, `ACCOUNTANT` | `ConfirmReadingRequest` | `MeterReadingRowDto` |
| `GET` | `/api/utility-readings/periods` | Danh sách kỳ ghi chỉ số | JWT | `ADMIN`, `MANAGER`, `ACCOUNTANT` | — | `List<BillingPeriodResponse>` |
| `POST` | `/api/utility-readings/periods` | Tạo/Cập nhật kỳ ghi (`201`) | JWT | `ADMIN`, `MANAGER` | `BillingPeriodRequest` | `BillingPeriodResponse` |
| `PATCH` | `/api/utility-readings/periods/{id}/lock` | Khóa / Mở khóa kỳ ghi | JWT | `ADMIN`, `MANAGER` | `?lock=true` | `BillingPeriodResponse` |
| `POST` | `/api/utility-readings/generate-invoices` | Sinh hóa đơn điện nước (`201`) | JWT | `ADMIN`, `ACCOUNTANT` | `GenerateUtilityInvoicesRequest` | `BatchInvoiceResultDto` |
| `GET` | `/api/utility-readings/tariffs` | Danh sách biểu giá | JWT | `ADMIN`, `MANAGER`, `ACCOUNTANT` | — | `List<TariffResponse>` |
| `POST` | `/api/utility-readings/tariffs` | Tạo biểu giá mới (`201`) | JWT | `ADMIN`, `ACCOUNTANT` | `TariffRequest` | `TariffResponse` |
| `PUT` | `/api/utility-readings/tariffs/{id}` | Sửa biểu giá | JWT | `ADMIN`, `ACCOUNTANT` | `TariffRequest` | `TariffResponse` |
| `PATCH` | `/api/utility-readings/tariffs/{id}/status` | Bật/Tắt biểu giá | JWT | `ADMIN`, `ACCOUNTANT` | `?active` | `TariffResponse` |
| `GET` | `/api/utility-readings/tariffs/history` | Lịch sử chỉnh sửa biểu giá | JWT | `ADMIN`, `MANAGER`, `ACCOUNTANT` | `?tariffId` | `List<TariffHistoryDto>` |
| `GET` | `/api/utility-readings/report` | Báo cáo tiêu thụ 6 tháng | JWT | `ADMIN`, `MANAGER`, `ACCOUNTANT` | `?year&month&utilityType=ELECTRICITY` | `UtilityReportDto` |
| `GET` | `/api/utility-readings/export-xlsx` | Xuất báo cáo điện nước `.xlsx` | JWT | `ADMIN`, `MANAGER`, `ACCOUNTANT` | `?year&month&utilityType=ELECTRICITY` | `byte[]` (xlsx) |
| `GET` | `/api/utility-readings/my` | Chỉ số điện nước căn hộ tôi | JWT | `RESIDENT` | — | `List<MeterReadingRowDto>` |

### 2.9. `DashboardReportController` (`/api`)
| Method | Endpoint | Mô tả | Auth | Role | Request DTO / Params | Response (`data`) |
|---|---|---|---|---|---|---|
| `GET` | `/api/dashboard/admin` | KPI tổng quan tòa nhà | JWT | `ADMIN`, `MANAGER` | — | `AdminDashboardDto` |
| `GET` | `/api/dashboard/accountant` | KPI kế toán & công nợ | JWT | `ADMIN`, `ACCOUNTANT` | — | `AccountantDashboardDto` |
| `GET` | `/api/dashboard/technician` | KPI nhiệm vụ KTV | JWT | `TECHNICIAN` | — | `TechnicianDashboardDto` |
| `GET` | `/api/dashboard/resident` | KPI căn hộ cư dân | JWT | `RESIDENT` | — | `ResidentDashboardDto` |
| `GET` | `/api/reports/financial` | Báo cáo tài chính chi tiết | JWT | `ADMIN`, `MANAGER`, `ACCOUNTANT` | `?year&month` | `AccountantDashboardDto` |
| `GET` | `/api/reports/invoices/export` | Xuất danh sách hóa đơn `.csv` | JWT | `ADMIN`, `MANAGER`, `ACCOUNTANT` | `?year&month` | `byte[]` (`text/csv`) |
| `GET` | `/api/reports/invoices/export-xlsx` | Xuất danh sách hóa đơn `.xlsx` | JWT | `ADMIN`, `MANAGER`, `ACCOUNTANT` | `?year&month` | `byte[]` (`xlsx`) |
| `GET` | `/api/invoices/{id}/pdf` | Tải hóa đơn PDF *(IDOR check)* | JWT | `ADMIN`, `MANAGER`, `ACCOUNTANT`, `RESIDENT` | Path `id` | `byte[]` (`application/pdf`) |
| `GET` | `/api/invoices/{id}/png` | Tải hóa đơn PNG *(IDOR check)* | JWT | `ADMIN`, `MANAGER`, `ACCOUNTANT`, `RESIDENT` | Path `id` | `byte[]` (`image/png`) |
| `GET` | `/api/payments/{id}/receipt/pdf` | Tải phiếu thu PDF *(IDOR check)* | JWT | `ADMIN`, `MANAGER`, `ACCOUNTANT`, `RESIDENT` | Path `id` | `byte[]` (`application/pdf`) |

### 2.10. `ComplaintController` (`/api`)
| Method | Endpoint | Mô tả | Auth | Role | Request DTO / Params | Response (`data`) |
|---|---|---|---|---|---|---|
| `GET` | `/api/complaint-categories` | Danh mục phản ánh đang bật | JWT | `AUTH` | — | `List<CategoryResponse>` |
| `GET` | `/api/complaints` | Lọc danh sách phản ánh *(tự lọc theo cư dân nếu `RESIDENT`)* | JWT | `ADMIN`, `MANAGER`, `RESIDENT` | `?keyword&status&priority&categoryId&apartmentId&page=0&size=10` | `PageResponse<ComplaintResponse>` |
| `GET` | `/api/complaints/{id}` | Chi tiết phản ánh *(IDOR check)* | JWT | `ADMIN`, `MANAGER`, `TECHNICIAN`, `RESIDENT` | Path `id` | `ComplaintResponse` |
| `POST` | `/api/complaints` | Cư dân gửi phản ánh mới (`201`) | JWT | `RESIDENT` | `CreateComplaintRequest` | `ComplaintResponse` |
| `POST` | `/api/complaints/{id}/confirm` | Xác nhận tiếp nhận → `CONFIRMED` | JWT | `ADMIN`, `MANAGER` | `ConfirmComplaintRequest` | `ComplaintResponse` |
| `POST` | `/api/complaints/{id}/reject` | Từ chối → `REJECTED` | JWT | `ADMIN`, `MANAGER` | `RejectComplaintRequest` | `ComplaintResponse` |
| `PATCH` | `/api/complaints/{id}/status` | KTV cập nhật `IN_PROGRESS` / `WAITING_RESIDENT` / `RESOLVED` | JWT | `TECHNICIAN` | `UpdateComplaintStatusRequest` | `ComplaintResponse` |
| `POST` | `/api/complaints/{id}/close` | BQL nghiệm thu đóng → `CLOSED` | JWT | `ADMIN`, `MANAGER` | `{ note }` | `ComplaintResponse` |
| `POST` | `/api/complaints/{id}/reopen` | Yêu cầu xử lý lại → `IN_PROGRESS` | JWT | `ADMIN`, `MANAGER` | `ReopenComplaintRequest` | `ComplaintResponse` |
| `POST` | `/api/complaints/{id}/attachments` | Thêm ảnh đính kèm (`201`, *UI ít dùng*) | JWT | `ADMIN`, `MANAGER`, `TECHNICIAN`, `RESIDENT` | `AttachmentInput` | `AttachmentDto` |
| `POST` | `/api/complaint-assignments` | Phân công / chuyển KTV (`201`) | JWT | `ADMIN`, `MANAGER` | `AssignTechnicianRequest` | `AssignmentDto` |
| `GET` | `/api/complaint-assignments/my-tasks` | Danh sách công việc của KTV | JWT | `TECHNICIAN` | `?onlyCurrent=true&status&page=0&size=10` | `PageResponse<AssignmentDto>` |
| `POST` | `/api/complaint-assignments/{id}/accept` | KTV bấm nhận việc → `ACCEPTED` | JWT | `TECHNICIAN` | Path `id` | `AssignmentDto` |
| `POST` | `/api/complaint-assignments/{id}/return` | KTV trả việc về BQL → `RETURNED` | JWT | `TECHNICIAN` | `{ reason }` | `AssignmentDto` |
| `POST` | `/api/complaint-comments` | Gửi bình luận (`201`) | JWT | `ADMIN`, `MANAGER`, `TECHNICIAN`, `RESIDENT` | `CreateCommentRequest` | `CommentDto` |
| `POST` | `/api/complaint-ratings` | Cư dân đánh giá 1–5 sao (`201`) | JWT | `RESIDENT` | `CreateRatingRequest` | `RatingDto` |

### 2.11. `AiComplaintController` (`/api/ai/complaints`) & `HomeHubAiController` (`/api/ai/assistant`)
| Controller | Method | Endpoint | Mô tả | Auth | Role | Request DTO | Response (`data`) |
|---|---|---|---|---|---|---|---|
| `AiComplaint` | `GET` | `/api/ai/complaints/status` | Trạng thái AI soạn phản ánh | JWT | `RESIDENT` | — | `StatusResponse` |
| `AiComplaint` | `POST` | `/api/ai/complaints/chat` | Hội thoại bóc tách nháp phản ánh | JWT | `RESIDENT` | `ChatRequest` | `ChatResponse` |
| `AiComplaint` | `POST` | `/api/ai/complaints/confirm` | Xác nhận tạo phản ánh idempotent (`201`) | JWT | `RESIDENT` | `ConfirmAiComplaintRequest` | `ComplaintResponse` |
| `HomeHubAi` | `GET` | `/api/ai/assistant/status` | Trạng thái Trợ lý AI tổng quát | JWT | `ALL 5 ROLES` | — | `AssistantStatusResponse` |
| `HomeHubAi` | `POST` | `/api/ai/assistant/ask` | Hỏi đáp AI theo ngữ cảnh quyền (20/60s) | JWT | `ALL 5 ROLES` | `AssistantAskRequest` | `AssistantAskResponse` |
| `HomeHubAi` | `POST` | `/api/ai/assistant/complaints/{id}/analyze` | AI phân tích phản ánh & gợi ý trả lời | JWT | `ADMIN`, `MANAGER`, `TECHNICIAN` | Path `id` | `ComplaintAnalysisResponse` |

### 2.12. `MaintenanceController` (`/api/maintenance`)
| Method | Endpoint | Mô tả | Auth | Role | Request DTO / Params | Response (`data`) |
|---|---|---|---|---|---|---|
| `GET` | `/api/maintenance/assets` | Danh sách thiết bị tòa nhà | JWT | `ADMIN`, `MANAGER`, `TECHNICIAN` | — | `List<AssetResponse>` |
| `POST` | `/api/maintenance/assets` | Thêm thiết bị (`201`) | JWT | `ADMIN`, `MANAGER` | `AssetRequest` | `AssetResponse` |
| `PUT` | `/api/maintenance/assets/{id}` | Sửa thiết bị | JWT | `ADMIN`, `MANAGER` | `AssetRequest` | `AssetResponse` |
| `GET` | `/api/maintenance/schedules` | Danh sách lịch bảo trì | JWT | `ADMIN`, `MANAGER`, `TECHNICIAN` | — | `List<ScheduleResponse>` |
| `POST` | `/api/maintenance/schedules` | Tạo lịch bảo trì (`201`) | JWT | `ADMIN`, `MANAGER` | `ScheduleRequest` | `ScheduleResponse` |
| `PUT` | `/api/maintenance/schedules/{id}` | Cập nhật lịch bảo trì | JWT | `ADMIN`, `MANAGER` | `ScheduleRequest` | `ScheduleResponse` |
| `GET` | `/api/maintenance/logs` | Lịch sử bảo trì | JWT | `ADMIN`, `MANAGER`, `TECHNICIAN` | `?assetId` | `List<LogResponse>` |
| `POST` | `/api/maintenance/logs` | Ghi nhật ký bảo trì (`201`) | JWT | `ADMIN`, `MANAGER`, `TECHNICIAN` | `LogRequest` | `LogResponse` |

### 2.13. `CommunicationController` (`/api`) & `BuildingDocumentController` (`/api/documents`)
| Controller | Method | Endpoint | Mô tả | Auth | Role | Request DTO / Params | Response (`data`) |
|---|---|---|---|---|---|---|---|
| `Comm` | `GET` | `/api/announcements` | Xem bảng tin *(lọc theo quyền/căn hộ)* | JWT | `AUTH` | `?keyword&type&page=0&size=10` | `PageResponse<AnnouncementResponse>` |
| `Comm` | `GET` | `/api/announcements/{id}` | Chi tiết bảng tin *(UI chưa gọi)* | JWT | `AUTH` | Path `id` | `AnnouncementResponse` |
| `Comm` | `POST` | `/api/announcements` | Tạo thông báo tòa nhà (`201`) | JWT | `ADMIN`, `MANAGER` | `CreateAnnouncementRequest` | `AnnouncementResponse` |
| `Comm` | `GET` | `/api/notifications` | Hộp thông báo của tôi | JWT | `AUTH` | `?page=0&size=15` | `PageResponse<NotificationResponse>` |
| `Comm` | `GET` | `/api/notifications/unread-count` | Đếm thông báo chưa đọc | JWT | `AUTH` | — | `{ unreadCount }` |
| `Comm` | `PATCH` | `/api/notifications/{id}/read` | Đánh dấu 1 thông báo đã đọc | JWT | `AUTH` | Path `id` | `NotificationResponse` |
| `Comm` | `PATCH` | `/api/notifications/read-all` | Đánh dấu tất cả đã đọc | JWT | `AUTH` | — | `Void` |
| `Doc` | `GET` | `/api/documents` | Danh sách tài liệu *(lọc `published` cho non-staff)* | JWT | `AUTH` | `?category` | `List<DocumentDto>` |
| `Doc` | `POST` | `/api/documents` | Upload tài liệu tòa nhà (`201`) | JWT | `ADMIN`, `MANAGER` | Multipart `file`, `title`, `category`, `published` | `DocumentDto` |
| `GET` | `/api/documents/{id}/download` | Tải tài liệu *(kiểm `published`)* | JWT | `AUTH` | Path `id` | `Resource` |
| `DELETE` | `/api/documents/{id}` | Xóa tài liệu | JWT | `ADMIN`, `MANAGER` | Path `id` | `Void` |

### 2.14. `ChatController` (`/api/chat`) & `ChatWebSocketController` (`/ws-chat`)
*(Tất cả REST endpoints yêu cầu `authenticated()` và kiểm tra thành viên/quyền moderation tại `ChatRoomService`/`ChatMessageService`)*

| Method | Endpoint | Mô tả | Request DTO / Params | Response (`data`) |
|---|---|---|---|---|
| `GET` | `/api/chat/rooms` | Danh sách phòng của tôi | `?keyword` | `List<ChatRoomDto>` |
| `GET` | `/api/chat/rooms/{roomId}` | Chi tiết phòng | Path `roomId` | `ChatRoomDto` |
| `PATCH` | `/api/chat/rooms/{roomId}` | Đổi tên/mô tả phòng (Moderator) | `UpdateRoomRequest` | `ChatRoomDto` |
| `POST` | `/api/chat/rooms/{roomId}/avatar` | Đổi ảnh đại diện nhóm | Multipart `file` | `ChatRoomDto` |
| `PATCH` | `/api/chat/rooms/{roomId}/mute` | Tắt/Bật chuông phòng | `MuteRoomRequest` | `ChatRoomDto` |
| `GET` | `/api/chat/rooms/{roomId}/members` | Thành viên phòng | Path `roomId` | `List<ChatMemberDto>` |
| `GET` | `/api/chat/rooms/{roomId}/banned` | Thành viên bị cấm | Path `roomId` | `List<ChatMemberDto>` |
| `GET` | `/api/chat/users` | Tìm danh bạ user để chat | `?keyword` | `List<ChatUserSummaryDto>` |
| `GET` | `/api/chat/blocks` | Danh sách user mình đã chặn | — | `List<ChatUserBlockDto>` |
| `POST` | `/api/chat/users/{targetUserId}/block` | Chặn chat 1-1 | `BlockUserRequest` (opt) | `Void` |
| `DELETE` | `/api/chat/users/{targetUserId}/block` | Bỏ chặn | Path `targetUserId` | `Void` |
| `POST` | `/api/chat/rooms/direct` | Tạo/Lấy phòng 1-1 | `CreateDirectRoomRequest` | `ChatRoomDto` |
| `POST` | `/api/chat/rooms/groups` | Tạo nhóm chat tùy biến | `CreateCustomGroupRequest` | `ChatRoomDto` |
| `POST` | `/api/chat/rooms/{roomId}/members` | Thêm thành viên vào nhóm | `AddRoomMembersRequest` | `List<ChatMemberDto>` |
| `PATCH` | `/api/chat/rooms/{roomId}/members/{userId}/role` | Đổi vai trò nhóm (chỉ `OWNER`) | `UpdateMemberRoleRequest` | `List<ChatMemberDto>` |
| `DELETE` | `/api/chat/rooms/{roomId}/members/{userId}` | Xóa thành viên khỏi nhóm | Path `roomId`, `userId` | `Void` |
| `POST`/`POST` | `/api/chat/rooms/{roomId}/members/{userId}/ban` & `unban` | Cấm / Bỏ cấm thành viên | `RestrictMemberRequest` | `Void` |
| `POST`/`POST` | `/api/chat/rooms/{roomId}/members/{userId}/restrict` & `unrestrict` | Hạn chế / Bỏ hạn chế gửi tin | `RestrictMemberRequest` | `ChatMemberDto` |
| `POST` | `/api/chat/rooms/{roomId}/leave` | Rời nhóm tùy biến | Path `roomId` | `Void` |
| `GET` | `/api/chat/rooms/{roomId}/messages` | Lịch sử tin nhắn (cursor `beforeId`) | `?beforeId&size=30` | `ChatMessagePageDto` |
| `POST` | `/api/chat/rooms/{roomId}/messages` | Gửi tin nhắn JSON (REST fallback) | `SendChatMessageRequest` | `ChatMessageDto` |
| `POST` | `/api/chat/rooms/{roomId}/messages/multipart` | Gửi tin nhắn kèm file/ảnh | `content`, `replyToMessageId`, `clientMessageId`, `files` | `ChatMessageDto` |
| `PUT` | `/api/chat/rooms/{roomId}/messages/{messageId}` | Sửa nội dung tin nhắn | `EditChatMessageRequest` | `ChatMessageDto` |
| `DELETE` | `/api/chat/rooms/{roomId}/messages/{messageId}` | Xóa mềm tin nhắn | Path `roomId`, `messageId` | `Void` |
| `POST` | `/api/chat/rooms/{roomId}/messages/{messageId}/recall` | Thu hồi tin nhắn | Path `roomId`, `messageId` | `ChatMessageDto` |
| `POST` / `POST` | `/api/chat/rooms/{roomId}/read` & `unread` | Đánh dấu đã đọc / chưa đọc | `MarkRoomReadRequest` (opt) | `Void` / `Map` |
| `GET`/`POST`/`DELETE` | `/api/chat/rooms/{roomId}/pins` & `/messages/{id}/pin` | Xem / Ghim / Bỏ ghim tin nhắn | Path IDs | `List` / `ChatPinnedMessageDto` / `Void` |
| `GET` | `/api/chat/attachments/{attachmentId}/download` | Tải tệp đính kèm *(kiểm quyền phòng)* | Path `attachmentId` | `Resource` |
- **STOMP (`ChatWebSocketController` trên `/ws-chat`):**
  - `@MessageMapping("/chat/rooms/{roomId}/send")` (`/app/chat/rooms/{roomId}/send`): Nhận `SendChatMessageRequest` *(lưu ý không gắn `@Valid`)* → broadcast `/topic/chat.room.{roomId}`.
  - `@MessageMapping("/chat/rooms/{roomId}/read")` (`/app/chat/rooms/{roomId}/read`): Cập nhật mốc đã đọc.
  - `@MessageExceptionHandler`: Gửi lỗi về `@SendToUser("/queue/chat.errors")`.

### 2.15. `GoogleSheetsSyncController` (`/api/integrations/google-sheets`), `IntegrationHealthController` (`/api/integrations`), `FileUploadController` (`/api/files`), `HealthController` (`/api/health`)
| Controller | Method | Endpoint | Auth | Role | Params / Body | Response (`data`) |
|---|---|---|---|---|---|---|
| `GSheets` | `GET` | `/api/integrations/google-sheets/overview` | JWT | `ADMIN`, `MANAGER`, `ACCOUNTANT`, `TECHNICIAN` | — | `StatusOverviewDto` |
| `GSheets` | `PUT` | `/api/integrations/google-sheets/config` | JWT | `ADMIN` | `UpdateConfigRequest` | `StatusOverviewDto` |
| `GSheets` | `POST` | `/api/integrations/google-sheets/test-connection` | JWT | `ADMIN` | — | `StatusOverviewDto` |
| `GSheets` | `GET` | `/api/integrations/google-sheets/inspect` | JWT | 4 staff roles | — | `SpreadsheetInspectDto` |
| `GSheets` | `POST` | `/api/integrations/google-sheets/ensure-tabs` | JWT | `ADMIN` | — | `SpreadsheetInspectDto` |
| `GSheets` | `POST` | `/api/integrations/google-sheets/sync` | JWT | 4 staff roles | `TriggerSyncRequest` (opt) | `List<ExportResultDto>` |
| `GSheets` | `POST` | `/api/integrations/google-sheets/retry-failed` | JWT | `ADMIN` | — | `Map<String, Integer>` |
| `GSheets` | `POST` | `/api/integrations/google-sheets/import/preview` | JWT | 4 staff roles | `ImportPreviewRequest` | `ImportResultDto` |
| `GSheets` | `POST` | `/api/integrations/google-sheets/import/apply` | JWT | 4 staff roles | `ImportPreviewRequest` | `ImportResultDto` |
| `GSheets` | `GET` | `/api/integrations/google-sheets/conflicts` | JWT | `ADMIN`, `MANAGER` | — | `List<ConflictDto>` |
| `GSheets` | `POST` | `/api/integrations/google-sheets/conflicts/{id}/resolve` | JWT | `ADMIN` | `ResolveConflictRequest` | `ConflictDto` |
| `GSheets` | `GET` | `/api/integrations/google-sheets/logs` | JWT | 4 staff roles | `?page=0&size=20` | `PageResponse<SyncLogDto>` |
| `IntHealth` | `GET` | `/api/integrations/status` | JWT | `ADMIN` | — | `Map<String, Object>` *(chưa nối UI)* |
| `IntHealth` | `POST` | `/api/integrations/test-all` | JWT | `ADMIN` | — | `Map<String, Object>` *(chưa nối UI)* |
| `File` | `POST` | `/api/files/upload` | JWT | `AUTH` | Multipart `file` | `StoredFile` |
| `Health` | `GET` | `/api/health` | No | Public (`permitAll`) | — | `{ status: "UP", ... }` |

---

<!-- SOURCE: docs/system-analysis-design/10-source-code-structure.md -->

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

---

<!-- SOURCE: docs/system-analysis-design/11-integrations.md -->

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

---

<!-- SOURCE: docs/system-analysis-design/12-deployment-design.md -->

# 12. THIẾT KẾ TRIỂN KHAI (DEPLOYMENT DESIGN)

Tài liệu mô tả cấu hình triển khai thực tế của HomeHub theo từng môi trường, phân biệt rõ phần **đã cấu hình sẵn trong repository**, **đã build kiểm chứng cục bộ** và **phần vận hành trên cloud chưa kiểm thử live**.

---

## 1. Tổng quan Môi trường Triển khai

| Môi trường | Web Frontend | Backend API | Database | File Storage | Trạng thái kiểm chứng |
|---|---|---|---|---|---|
| **Local Dev** | Vite Dev Server (`:5173`, proxy `/api`) | Spring Boot Maven (`:8080`) | PostgreSQL / MySQL / H2 | Local `uploads/` & `private-uploads/` | Đã chạy & kiểm chứng (`mvn test`, `npm test`, Playwright E2E) |
| **Local Docker** (`docker-compose.yml`) | Nginx (`:5173 -> 80`) phục vụ SPA build | Container Dockerfile (`:8080`, Spring profile `prod`?) | `mysql:8.0` (`:3306`, init `apartment_management.sql`) | Volume `backend_uploads` | Cấu hình sẵn trong `docker-compose.yml` |
| **Production Web + API** (`vercel.json` + `render.yaml`) | **Vercel** (`frontend/dist`, CDN HTTPS) | **Render Web Service** (Docker, Spring profile `render`) | **Render Managed PostgreSQL** (`buildingcare-db`) | Local container disk hoặc **Cloudinary** HTTPS | Cấu hình sẵn trong `render.yaml` & `vercel.json`; chưa deploy live trong phiên cục bộ |
| **Mobile Android** | Bundled static `frontend/dist` trong Capacitor WebView | Gọi tới Render Production Backend (`VITE_API_BASE_URL`) | Dùng chung DB Backend | Ghi tạm `Cache`/`Documents/HomeHub` trên máy Android | Đã build & verify `app-debug.apk` (`10,554,788` bytes); AAB release chờ keystore |

---

## 2. Cấu hình Chi tiết từng Nền tảng

### 2.1. Vercel – Web Frontend Production (`vercel.json`, `frontend/vercel.json`)
- **Build pipeline:** `installCommand: "cd frontend && npm ci"`, `buildCommand: "cd frontend && npm run build"`, `outputDirectory: "frontend/dist"`.
- **SPA Fallback Routing (`rewrites`):** Điều hướng mọi đường dẫn UI (`/admin/*`, `/resident/*`, `/login`...) về `/index.html`, ngoại trừ các đường dẫn tĩnh `/api/*`, `/assets/*`, `/img/*`, `/favicon.svg`, `/logo-homehub.svg`, `/manifest.webmanifest`, `/sw.js`.
- **Biến môi trường Vercel:**
  - `VITE_API_BASE_URL` = URL Backend Production (ví dụ `https://buildingcare-backend.onrender.com/api`).

### 2.2. Render – Backend & Managed PostgreSQL (`render.yaml`, `application-render.yml`, `backend/Dockerfile`)
- **Database Service (`buildingcare-db`):** Managed PostgreSQL (plan `free`, DB `buildingcare`, user `buildingcare`).
- **Web Service (`buildingcare-backend`):**
  - Build từ `backend/Dockerfile` (`eclipse-temurin:21-jre` runtime).
  - Healthcheck endpoint: `GET /api/health`.
  - Spring Profile: `SPRING_PROFILES_ACTIVE=render`.
  - Schema management: `JPA_DDL_AUTO=update`, `FLYWAY_ENABLED=false` (mặc định trong YAML) kết hợp `PostgresSchemaHardener` tự chạy các lệnh `CREATE UNIQUE INDEX IF NOT EXISTS ... WHERE ...` khi khởi động.
  - Chính sách bảo mật Production: `APP_SEED_ENABLED=false`, `APP_DEMO_ACCOUNTS_ENABLED=false`, `JWT_COOKIE_SECURE=true`, `JWT_COOKIE_SAME_SITE=None` (bắt buộc cho cookie giữa Vercel và Render khác domain).
  - Bắt buộc khai báo mật khẩu admin ban đầu `APP_BOOTSTRAP_ADMIN_USERNAME` / `APP_BOOTSTRAP_ADMIN_PASSWORD` (tối thiểu 12 ký tự đủ hoa/thường/số) và `JWT_SECRET` (tự sinh hoặc secret >= 32 ký tự).

### 2.3. Android Capacitor Build (`scripts/build-android.sh`, `frontend/android/`)
- **Định danh & SDK:** `applicationId = "com.homehub.buildingcare"`, `appName = "HomeHub"`, `minSdkVersion = 24`, `compileSdkVersion = 36`, `targetSdkVersion = 36`, `versionCode = 1`, `versionName = "1.0.0"`.
- **An toàn mạng & Dữ liệu Android (`AndroidManifest.xml`):**
  - Bản Release: `android:allowBackup="false"`, `android:usesCleartextTraffic="false"` (chỉ gọi HTTPS).
  - Bản Debug (`src/debug/`): Dùng `network_security_config.xml` cho phép HTTP tới `10.0.2.2`, `localhost`, `127.0.0.1` khi test với emulator/máy cục bộ.
  - Quyền tối thiểu đúng chức năng: `INTERNET`, `ACCESS_NETWORK_STATE`, `CAMERA`, `READ_MEDIA_IMAGES` (và `READ_EXTERNAL_STORAGE` `maxSdkVersion=32`, `WRITE_EXTERNAL_STORAGE` `maxSdkVersion=28`), `POST_NOTIFICATIONS`, `VIBRATE`.
- **Quy trình Build chuẩn (`./scripts/build-android.sh [debug|release|both]`):**
  1. `cd frontend && npm run build` (tạo bundle `dist/` với `VITE_API_BASE_URL` production).
  2. `npx cap sync android` (copy `dist/` vào `android/app/src/main/assets/public/` & cập nhật Capacitor plugin).
  3. `./gradlew assembleDebug` (luôn tạo được APK cài thử nghiệm) và `./gradlew bundleRelease` nếu có `keystore.properties` hoặc `ANDROID_KEYSTORE_*`.
- **Signing & Firebase Push:**
  - Nếu thiếu `frontend/android/keystore.properties` và biến môi trường `ANDROID_KEYSTORE_*`, Gradle không ký release AAB.
  - Nếu thiếu `frontend/android/app/google-services.json`, Gradle tự bỏ qua plugin `com.google.gms.google-services` và ứng dụng tắt Push FCM an toàn (giữ Local Notification).

---

## 3. Danh sách Biến môi trường cần Cấu hình

### 3.1. Backend (`backend/.env` hoặc Render Env Vars)
- **Cốt lõi & Bảo mật:** `SPRING_PROFILES_ACTIVE`, `PORT`, `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JPA_DDL_AUTO`, `FLYWAY_ENABLED`, `JWT_SECRET`, `JWT_ACCESS_EXPIRATION_MS`, `JWT_REFRESH_EXPIRATION_MS`, `JWT_COOKIE_SECURE`, `JWT_COOKIE_SAME_SITE`.
- **CORS & Frontend URL:** `APP_FRONTEND_URL`, `APP_CORS_ALLOWED_ORIGINS`.
- **Khởi tạo & Demo:** `APP_BOOTSTRAP_ADMIN_USERNAME`, `APP_BOOTSTRAP_ADMIN_PASSWORD`, `APP_BOOTSTRAP_ADMIN_EMAIL`, `APP_SEED_ENABLED` (`false` ở prod), `APP_DEMO_ACCOUNTS_ENABLED` (`false` ở prod).
- **AI Gemini:** `GEMINI_API_KEY`, `GEMINI_MODEL`, `GEMINI_VISION_MODEL`, `AI_COMPLAINT_ENABLED`, `HOMEHUB_AI_ENABLED`.
- **Google Sheets:** `GOOGLE_SHEETS_ENABLED`, `GOOGLE_SHEETS_SPREADSHEET_ID`, `GOOGLE_SHEETS_CREDENTIALS_JSON` (hoặc path).
- **Lưu trữ & Email:** `STORAGE_PROVIDER` (`local` hoặc `cloudinary`), `CLOUDINARY_CLOUD_NAME`, `CLOUDINARY_API_KEY`, `CLOUDINARY_API_SECRET`, `MAIL_ENABLED`, `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`.

### 3.2. Frontend & Android (`frontend/.env.production`)
- `VITE_API_BASE_URL`: URL gốc của Backend API (bắt buộc HTTPS cho Production Web & Android APK).
- *(Tùy chọn cho bản Release Android)*: `ANDROID_KEYSTORE_FILE`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD` (hoặc file `frontend/android/keystore.properties`) và `frontend/android/app/google-services.json` (nếu bật Firebase Push).

---

<!-- SOURCE: docs/system-analysis-design/13-system-limitations.md -->

# 13. HẠN CHẾ HỆ THỐNG, SAI LỆCH TÀI LIỆU & ĐIỂM CHƯA XÁC MINH

Tài liệu này tổng hợp trung thực mọi hạn chế, điểm nối dây một phần, sai lệch giữa tài liệu cũ với mã nguồn hiện tại, và các thành phần chưa thể xác minh live trong môi trường kiểm thử cục bộ.

---

## 1. Các thành phần Backend/Frontend đã có nhưng nối dây một phần hoặc chưa gọi ở UI

| STT | Thành phần | Mô tả thực tế trong code | Mức độ ảnh hưởng |
|---|---|---|---|
| 1 | `IntegrationHealthController` (`/api/integrations/status`, `/api/integrations/test-all`) | Controller tồn tại đầy đủ ở Backend cho `ADMIN` kiểm tra DB, Gemini AI, Cloudinary, Google Sheets, nhưng **không có** hàm gọi trong `endpoints.js` và không có màn hình UI tương ứng. | Trung bình (quản trị viên phải gọi trực tiếp API/Swagger nếu muốn dùng) |
| 2 | Các hàm `endpoints.js` không có UI gọi | 4 hàm có trong Frontend/Backend nhưng chưa có page nào gọi trực tiếp: `usersApi.roles()` (`GET /api/roles` — `UsersPage` đang hardcode mảng `ALL_ROLES`), `communicationApi.announcementDetail(id)` (`GET /api/announcements/{id}`), `complaintsApi.addAttachment()` (`POST /api/complaints/{id}/attachments` — UI gửi ảnh khi `create`/`updateStatus`), `authApi.me()` (`GET /api/auth/me` — mới khai báo `refreshProfile()` trong `AuthContext`, `ProfilePage` đọc từ context). | Thấp |
| 3 | Phân quyền upload file Hợp đồng trên Resident UI vs Backend | `ContractController` quy định `POST /api/contracts/{id}/document` với `@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")`, trong khi `ContractsPage.jsx` ở `residentMode` chỉ nên xem/tải về (`GET /api/contracts/my`, `/document/download`); nếu cư dân cố upload file hợp đồng từ API đó sẽ bị `403` (luồng đúng của cư dân là nộp qua `ResidencyRequest` hoặc BQL upload). | Thấp (cần đồng bộ rõ nghiệp vụ UI nếu cho cư dân upload bổ sung hợp đồng) |
| 4 | Phân quyền lập/khóa kỳ Điện Nước đối với `ACCOUNTANT` | `UtilityMeterController`: `POST /api/utility-readings/periods` và `PATCH /api/utility-readings/periods/{id}/lock` gắn `@PreAuthorize("hasAnyRole('ADMIN', 'MANAGER')")` — **không bao gồm `ACCOUNTANT`**. Tuy nhiên trên UI, `UtilityReadingsPage` cũng hiển thị cho tuyến `/accountant/utility-readings`; nếu Kế toán bấm tạo/khóa kỳ sẽ nhận `403 Forbidden`. | Trung bình |
| 5 | `PATCH /api/users/{id}/status` và STOMP `sendMessage` thiếu `@Valid` | `UserController.updateStatus` nhận `UpdateStatusRequest` không gắn `@Valid`; `ChatWebSocketController.sendMessage` nhận `@Payload SendChatMessageRequest` không gắn `@Valid` (đều dựa vào kiểm tra thủ công trong Service `UserService`/`ChatMessageService`). | Thấp |

---

## 2. Các hạn chế kỹ thuật / UX đang tồn tại trong code

1. **Xử lý lỗi `ResetPasswordPage.jsx`:** Khi `POST /api/auth/reset-password` trả HTTP `400`, trang này đặt `setTokenError(msg)` và ẩn luôn form nhập mật khẩu, dù lỗi `400` có thể là lỗi mật khẩu mới không khớp hoặc không đạt quy tắc chứ không phải token hết hạn.
2. **Hỗ trợ đa vai trò trên một tài khoản (`PortalLayout.jsx` & `AuthContext`):** Hàm `getHomePathForUser(user)` và `getMenuItems(user)` dùng cấu trúc `if/else if` ưu tiên đơn nhánh (`ADMIN`/`MANAGER` → `ACCOUNTANT` → `TECHNICIAN` → `RESIDENT`). Nếu một tài khoản được Admin gán đồng thời cả `MANAGER` và `ACCOUNTANT` (hoặc `RESIDENT`), giao diện chỉ hiển thị menu của vai trò có thứ tự ưu tiên cao nhất mà chưa có nút chuyển đổi workspace.
3. **Tái thử hàng đợi 401 trong `api.js`:** Khi nhiều request cùng gặp `401` lúc Access Token hết hạn, `processQueue` chạy lại các request đang đợi nhưng chỉ request đầu tiên được gắn `originalRequest._retry = true`.
4. **Rate Limiter lưu trong bộ nhớ JVM:** `AiChatRateLimiter`, `ChatRateLimiter` và `PasswordResetRateLimiter` sử dụng `ConcurrentHashMap` nội bộ. Nếu triển khai đa instance (horizontal scaling) sau này, bộ đếm sẽ không đồng bộ giữa các container (hiện tại Render đang chạy 1 instance nên hoạt động đúng).
5. **Chênh lệch Flyway Migration `V6` giữa PostgreSQL và MySQL:**
   - Trong `db/migration/postgresql/V6__ai_utility_meter_and_tariffs.sql`, file có đầy đủ các lệnh `ALTER TABLE utility_meter_readings ADD COLUMN ...` cho các cột AI Vision & Tariff và `ALTER TABLE invoice_items ADD COLUMN calculation_detail_json TEXT`.
   - Trong `db/migration/mysql/V6__ai_utility_meter_and_tariffs.sql`, file chỉ chạy `MODIFY COLUMN` cho `current_index` & `recorded_at`, không có `ADD COLUMN` cho các cột mới mà trông cậy vào Hibernate `JPA_DDL_AUTO` (`validate` trên Docker Compose MySQL sẽ gặp lỗi nếu database khởi tạo chỉ từ SQL thuần mà chưa có cột mới!).
   - Thực tế `render.yaml` đang chạy `JPA_DDL_AUTO=update` và `FLYWAY_ENABLED` mặc định `false`, đồng thời dựa vào `PostgresSchemaHardener` để bổ sung partial unique index khi khởi động PostgreSQL.
6. **File dư thừa ngoài phạm vi chính thức:** Thư mục `frontend/ios/` và `scripts/build-ios-testflight.sh` vẫn tồn tại trong repository dù phạm vi phát hành chính thức chỉ gồm Web & Android.

---

## 3. Các thành phần đã triển khai nhưng CHƯA kiểm chứng Live ngoài Internet

Trong quá trình kiểm thử và audit hệ thống cục bộ, các dịch vụ bên ngoài sau đây được thay thế bằng cấu hình cục bộ (H2 / stub HTTP / fallback logic), do đó **chưa được kiểm chứng kết nối thực tế tới hạ tầng Production**:

| Dịch vụ / Hạ tầng | Trạng thái trong code | Lý do chưa kiểm chứng live |
|---|---|---|
| **Render Web Service & Managed PostgreSQL** (`render.yaml`) | Có Dockerfile, `application-render.yml`, `PostgresSchemaHardener`, healthcheck `/api/health`. | Chưa kiểm thử trực tiếp trên instance Render thật trong phiên làm việc cục bộ. |
| **Vercel Frontend Production** (`vercel.json`, `frontend/vercel.json`) | Đã cấu hình rewrite SPA & `npm run build` pass. | Chưa deploy live lên Vercel. |
| **Google Gemini API** (`gemini-2.5-flash`, `gemini-2.5-flash-lite`) | Đã cài đủ cho AI Complaint, Utility Vision OCR, HomeHub AI Assistant, kèm fallback an toàn. | Kiểm thử E2E & unit chạy không phụ thuộc quota/key live; chất lượng OCR thực tế với đồng hồ thật chưa đo trên môi trường live. |
| **Google Sheets API v4** (`GoogleSheetsSyncService`, `PollingService`) | Đã pass `GoogleSheetsSyncServiceTest` dùng mock/stub. | Test live `GoogleSheetsLiveVerificationTest` bị `@Disabled` / skip khi chạy `./mvnw test` (1 test skipped) do thiếu Service Account key & Spreadsheet live. |
| **Cloudinary File Storage** (`FileStorageService`) | Có nhánh upload HTTPS tới Cloudinary khi cấu hình `CLOUDINARY_*`. | Test cục bộ dùng Local Storage (`uploads/` và `private-uploads/`). |
| **SMTP Email Server** (`AuthService`) | Có cấu hình gửi mail `JavaMailSender` cho Quên mật khẩu & Kích hoạt. | Chưa kiểm chứng gửi mail tới hộp thư thật. |
| **Firebase Cloud Messaging (FCM)** & **Android Release Signing (.AAB)** | Có plugin `PushNotifications`, `HomeHubDocument.isPushConfigured()` và cấu hình Gradle đọc `keystore.properties` / `ANDROID_KEYSTORE_*`. | Tệp `frontend/android/app/google-services.json` và khóa ký `keystore.properties` không có trong repo; mới build & verify thành công bản `app-debug.apk`. |

---

## 4. Đối chiếu sai lệch so với Bộ tài liệu cũ trong `docs/`

Nếu đọc lại các file tài liệu cũ như `docs/DATABASE.md`, `docs/API.md`, `docs/ARCHITECTURE.md`, `docs/PROGRESS.md`, cần lưu ý các thông tin đã **lỗi thời**:
- **`docs/DATABASE.md` & `database/apartment_management.sql`**: Ghi nhận 32 bảng, thực tế hiện tại là **55 bảng** (+23 bảng thuộc Điện nước AI & Biểu giá, Bảo trì tài sản, Hợp đồng căn hộ, Tài liệu tòa nhà, Chat thời gian thực, Google Sheets).
- **`docs/API.md`**: Thiếu hoàn toàn hơn một nửa tổng số API hiện tại (Utility, Maintenance, Contract, Building Document, HomeHub AI Assistant, Chat REST/STOMP, Google Sheets Sync, Invoice PDF/PNG, Receipt PDF, Excel export).
- **`docs/ARCHITECTURE.md`**: Chỉ mô tả Web-only 3 tầng với MySQL/MariaDB, chưa có kiến trúc đa nền tảng Capacitor Android (`src/platform/*`), STOMP WebSocket và PostgreSQL Production.
- **`docs/PROGRESS.md`**: Ghi tài khoản cư dân tự đăng ký chưa gắn `Resident` (`residentId = null`); thực tế `AuthService.register()` hiện tự động tìm khớp hoặc tạo mới bản ghi `Resident` ngay lúc đăng ký.
- **`docs/HOMEHUB_PRODUCT_BACKLOG.md`**: Từng xếp tính năng OCR công tơ điện/nước vào danh sách hoãn P3; thực tế tính năng này đã được triển khai đầy đủ (`UtilityMeterAiService` + `UtilityAiScanModal`).

---

## 5. Các giả định thiết kế khi lập bộ tài liệu

1. Tài liệu giả định các tham số môi trường Production (`JWT_SECRET`, `DB_*`, `GEMINI_API_KEY`, `GOOGLE_SHEETS_*`, `CLOUDINARY_*`, `ANDROID_KEYSTORE_*`) sẽ được nạp đúng lúc triển khai qua biến môi trường hoặc secret manager như khai báo trong `render.yaml` và `build.gradle`.
2. Toàn bộ mô tả cột CSDL trong `08-database-design.md` và `uml/04-class-diagrams.md` được tổng hợp trực tiếp từ **55 JPA Entity + 8 file Flyway PostgreSQL + 8 file Flyway MySQL**, ưu tiên phản ánh mô hình Entity hiện hành kết hợp với index/constraint thực tế do Flyway & `PostgresSchemaHardener` áp đặt.

---

<!-- SOURCE: docs/system-analysis-design/uml/01-use-case-diagrams.md -->

# UML 01 – SƠ ĐỒ USE CASE (USE CASE DIAGRAMS & HƯỚNG DẪN STARUML)

> **Quy ước chuẩn UML trong tài liệu này (tuyệt đối không dùng tùy tiện):**
> - **Association (`——`):** Kết nối trực tiếp giữa Actor và Use Case mà Actor chủ động khởi phát hoặc tham gia.
> - **`<<include>>` (`- - ->`, mũi tên hướng từ Use Case gốc sang Use Case được bao gồm):** Hành vi **bắt buộc** luôn được thực thi như một phần con của Use Case gốc (ví dụ: *Kiểm tra quyền sở hữu căn hộ*, *Xác thực JWT / Kiểm tra phiên*, *Ghi nhật ký hoạt động*, *Gửi thông báo*).
> - **`<<extend>>` (`- - ->`, mũi tên hướng từ Use Case mở rộng VỀ Use Case gốc):** Hành vi **tùy chọn / có điều kiện**, chỉ xảy ra ở một nhánh nhất định (ví dụ: *Soạn phản ánh bằng Trợ lý AI* mở rộng cho *Gửi phản ánh*, *Quét ảnh công tơ bằng AI Vision OCR* mở rộng cho *Ghi nhận chỉ số điện/nước*, *Xuất Hóa đơn PDF/PNG* mở rộng cho *Xem chi tiết hóa đơn*).
> - **Generalization (`——▷`, mũi tên tam giác rỗng):** Quan hệ kế thừa giữa Actor (ví dụ: `ADMIN`, `MANAGER`, `ACCOUNTANT`, `TECHNICIAN`, `RESIDENT` kế thừa từ Actor trừu tượng `Authenticated User`) hoặc giữa Use Case chuyên biệt và Use Case tổng quát.

---

## SƠ ĐỒ 1: USE CASE TỔNG THỂ HỆ THỐNG HOMEHUB (`UC_Overall_HomeHub`)

### 1. Thông tin StarUML
- **Tên sơ đồ trong StarUML:** `UC_00_Overall_System` (`UMLUseCaseDiagram`)
- **Mục đích:** Toàn cảnh các phân hệ nghiệp vụ trong `System Boundary: HomeHub (BuildingCare) System` và mối tương tác với 5 vai trò người dùng cùng các dịch vụ ngoài.
- **Tác nhân (Actors):**
  - Primary Actors: `Guest`, `Authenticated User` (Abstract), `RESIDENT`, `TECHNICIAN`, `ACCOUNTANT`, `MANAGER`, `ADMIN`.
  - Secondary / External Actors (đặt bên phải System Boundary): `Google Gemini API`, `Google Sheets API`, `SMTP Mail Server`, `Cloudinary Storage` *(Optional)*, `Scheduler (Cron)`.
- **Quan hệ Generalization giữa Actor:**
  - `ADMIN ——▷ Authenticated User`
  - `MANAGER ——▷ Authenticated User`
  - `ACCOUNTANT ——▷ Authenticated User`
  - `TECHNICIAN ——▷ Authenticated User`
  - `RESIDENT ——▷ Authenticated User`

### 2. Sơ đồ minh họa cấu trúc tổng thể

```mermaid
flowchart LR
    Guest([Guest])
    AuthUser([Authenticated User])
    ADMIN([ADMIN]) --> AuthUser
    MANAGER([MANAGER]) --> AuthUser
    ACCOUNTANT([ACCOUNTANT]) --> AuthUser
    TECHNICIAN([TECHNICIAN]) --> AuthUser
    RESIDENT([RESIDENT]) --> AuthUser

    subgraph HomeHub["System Boundary: HomeHub (BuildingCare)"]
        UC_Auth["Đăng ký / Đăng nhập / Quên MK"]
        UC_Profile["Quản lý Phiên & Đổi mật khẩu"]
        UC_UserAdmin["Quản lý Người dùng, Vai trò & Cài đặt"]
        UC_Building["Quản lý Tòa nhà, Tầng, Căn hộ & Cư dân"]
        UC_Residency["Xác thực Cư trú, Lời mời & Hợp đồng"]
        UC_Vehicle["Quản lý Phương tiện"]
        UC_Utility["Quản lý Biểu giá, Kỳ ghi & Chỉ số Điện/Nước"]
        UC_Finance["Quản lý Biểu phí, Hóa đơn & Thanh toán"]
        UC_Complaint["Quản lý Phản ánh & Phân công Kỹ thuật"]
        UC_Maintenance["Quản lý Tài sản & Bảo trì Phòng ngừa"]
        UC_Comm["Bảng tin, Thông báo & Tài liệu Tòa nhà"]
        UC_Chat["Chat Thời gian thực (REST + STOMP)"]
        UC_AiAsk["Hỏi đáp Trợ lý AI HomeHub"]
        UC_GS["Đồng bộ Google Sheets 2 chiều"]
    end

    Gemini(["Google Gemini API"])
    GSheets(["Google Sheets API"])
    SMTP(["SMTP Mail Server"])

    Guest --- UC_Auth
    AuthUser --- UC_Profile
    AuthUser --- UC_Comm
    AuthUser --- UC_Chat
    AuthUser --- UC_AiAsk

    ADMIN --- UC_UserAdmin
    MANAGER --- UC_Building
    MANAGER --- UC_Residency
    MANAGER --- UC_Vehicle
    MANAGER --- UC_Complaint
    MANAGER --- UC_Maintenance
    ACCOUNTANT --- UC_Utility
    ACCOUNTANT --- UC_Finance
    TECHNICIAN --- UC_Complaint
    TECHNICIAN --- UC_Maintenance
    TECHNICIAN --- UC_Utility
    RESIDENT --- UC_Residency
    RESIDENT --- UC_Vehicle
    RESIDENT --- UC_Finance
    RESIDENT --- UC_Complaint

    UC_AiAsk --- Gemini
    UC_Complaint --- Gemini
    UC_Utility --- Gemini
    UC_GS --- GSheets
    UC_Auth --- SMTP
```

---

## SƠ ĐỒ 2: USE CASE RIÊNG CHO `ADMIN` (`UC_01_Admin`)

### 1. Danh sách Use Case & Quan hệ chính xác
- **System Boundary:** `HomeHub - Admin Workspace`
- **Actor:** `ADMIN` (chính), `SMTP Mail Server`, `Google Gemini API`, `Google Sheets API` (phụ).
- **Use Cases của `ADMIN` (Association trực tiếp):**
  1. `UC-A01`: Xem Dashboard Quản trị (`/admin/dashboard`)
  2. `UC-A02`: Quản lý Tài khoản Người dùng (`Tìm kiếm`, `Tạo`, `Sửa`, `Khóa/Mở`, `Gán Role`, `Cấp Reset MK`)
  3. `UC-A03`: Quản lý Cấu hình Hệ thống (`PUT /api/settings/{key}`) & Xem Nhật ký Hoạt động (`GET /api/activity-logs`)
  4. `UC-A04`: Kiểm tra Sức khỏe Tích hợp (`/api/integrations/status`, `/test-all` – *API-only*)
  5. `UC-A05`: Cấu hình & Giải quyết Xung đột Google Sheets (`PUT config`, `test-connection`, `ensure-tabs`, `retry-failed`, `resolve conflict`)
  6. `UC-A06`: Thừa hưởng toàn quyền vận hành của `MANAGER` & `ACCOUNTANT` trên các phân hệ: Tòa nhà/Căn hộ/Cư dân, Cư trú & Hợp đồng, Phương tiện, Biểu phí, Biểu giá & Kỳ ghi Điện nước, Hóa đơn & Thanh toán, Phản ánh (trừ tạo/đánh giá của `RESIDENT` & `PATCH /status` của `TECHNICIAN`), Bảo trì, Thông báo, Tài liệu, Chat & Trợ lý AI.
- **Quan hệ `<<include>>` / `<<extend>>`:**
  - `UC-A02 (Khóa tài khoản)` `<<include>>` `Thu hồi toàn bộ Refresh Token`
  - `UC-A02 (Gán vai trò)` `<<include>>` `Đồng bộ thành viên phòng Chat mặc định`
  - `UC-A02 (Cấp Reset MK)` `<<extend>>` → `UC-A02 (Quản lý Người dùng)` (hoặc kết nối `SMTP Mail Server` nếu mail bật)
  - `UC-A05 (Cấu hình Google Sheets)` `<<extend>>` ← `Kiểm tra kết nối & Tạo Tab thiếu (ensure-tabs)`
  - `UC-A03` / `UC-A02` / `UC-A05` `<<include>>` `Ghi ActivityLog`

---

## SƠ ĐỒ 3: USE CASE RIÊNG CHO `MANAGER` (`UC_02_Manager`)

### 1. Danh sách Use Case & Quan hệ chính xác
- **System Boundary:** `HomeHub - Manager Workspace`
- **Actor:** `MANAGER` (chính), `Google Gemini API`, `Google Sheets API` (phụ).
- **Use Cases của `MANAGER`:**
  1. `UC-M01`: Xem Dashboard Quản lý & Báo cáo Tài chính (chỉ đọc báo cáo/hóa đơn/thanh toán/loại phí)
  2. `UC-M02`: Quản lý Tòa nhà, Tầng & Căn hộ (CRUD + xóa mềm căn hộ)
  3. `UC-M03`: Quản lý Hồ sơ Cư dân, Gán/Chuyển/Kết thúc cư trú & Kích hoạt tài khoản
  4. `UC-M04`: Thẩm định Yêu cầu Cư trú Online, Tiếp nhận Offline & Gia hạn/Kết thúc Sở hữu
  5. `UC-M05`: Quản lý Hợp đồng Căn hộ (`Tạo`, `Sửa`, `Upload scan`, `Verify`, `Request More Info`, `Reject`, `Extend`, `Terminate`)
  6. `UC-M06`: Quản lý Phương tiện
  7. `UC-M07`: Lập Kỳ ghi & Khóa/Mở khóa Kỳ ghi Điện Nước; Xem & Xác nhận Chỉ số Điện Nước
  8. `UC-M08`: Tiếp nhận, Từ chối, Phân công KTV, Nghiệm thu Đóng/Mở lại Phản ánh
  9. `UC-M09`: Quản lý Tài sản Tòa nhà, Mã QR & Lịch Bảo trì Phòng ngừa
  10. `UC-M10`: Phát hành Thông báo Tòa nhà & Quản lý Kho Tài liệu Nội quy
  11. `UC-M11`: Tham gia & Kiểm duyệt Phòng Chat mặc định (`restrict`), Đồng bộ 13 module Google Sheets & Hỏi Trợ lý AI
- **Quan hệ `<<include>>` & `<<extend>>` chuẩn:**
  - `UC-M04 (Phê duyệt yêu cầu cư trú)` `<<include>>` `Cập nhật Apartment thành OCCUPIED`
  - `UC-M04 (Phê duyệt yêu cầu cư trú)` `<<include>>` `Đồng bộ phòng Chat Cư dân`
  - `UC-M05 (Verify hợp đồng)` `<<include>>` `Tự động liên kết ApartmentOwner / ApartmentResident`
  - `UC-M05 (Terminate hợp đồng)` `<<include>>` `Kết thúc cư trú & Vô hiệu hóa xe liên kết`
  - `UC-M08 (Phân tích phản ánh bằng AI)` `<<extend>>` → `UC-M08 (Xem chi tiết Phản ánh)` (kết nối `Google Gemini API`)
  - `UC-M08 (Đóng/Mở lại phản ánh)` `<<extend>>` → `UC-M08 (Quản lý Phản ánh)` (chỉ thực hiện khi phản ánh ở `RESOLVED`)
- **Lưu ý phân quyền:** Không vẽ cho `MANAGER` các Use Case `Tạo/Sửa FeeType`, `Lập/Hủy Hóa đơn`, `Duyệt/Từ chối Thanh toán`, `Quản lý User/Settings`.

---

## SƠ ĐỒ 4: USE CASE RIÊNG CHO `ACCOUNTANT` (`UC_03_Accountant`)

### 1. Danh sách Use Case & Quan hệ chính xác
- **System Boundary:** `HomeHub - Accountant Workspace`
- **Actor:** `ACCOUNTANT` (chính), `Google Gemini API`, `Google Sheets API` (phụ).
- **Use Cases của `ACCOUNTANT`:**
  1. `UC-AC01`: Xem Dashboard Kế toán & Xuất Báo cáo Tài chính (`.csv`, `.xlsx`)
  2. `UC-AC02`: Tạo & Cập nhật Danh mục Loại phí (`FeeType`)
  3. `UC-AC03`: Quản lý Biểu giá Điện/Nước bậc thang/cố định (`UtilityTariff`) & Xem lịch sử sửa giá
  4. `UC-AC04`: Xem/Nhập hàng loạt & Xác nhận Chỉ số Điện Nước (tính tiền bậc thang & phát hiện bất thường)
  5. `UC-AC05`: Tạo Hóa đơn lẻ, Phát hành Hóa đơn Hàng loạt (`generate-batch` & `generate-invoices` điện nước), Sửa, Hủy & Quét Quá hạn
  6. `UC-AC06`: Xuất Hóa đơn PDF/PNG & Phiếu thu PDF
  7. `UC-AC07`: Ghi nhận Thanh toán trực tiếp (`autoConfirm`), Xác nhận / Từ chối Chứng từ Chuyển khoản của Cư dân
  8. `UC-AC08`: Quản lý Tài khoản Ngân hàng Thu hộ (`PaymentAccount` cho VietQR)
  9. `UC-AC09`: Đồng bộ 7 module Tài chính lên Google Sheets, Hỏi Trợ lý AI & Chat nội bộ
- **Quan hệ `<<include>>` & `<<extend>>`:**
  - `UC-AC05 (Phát hành hóa đơn điện nước)` `<<include>>` `Đánh dấu UtilityMeterReading thành BILLED`
  - `UC-AC07 (Xác nhận thanh toán)` `<<include>>` `Cập nhật công nợ & trạng thái Hóa đơn (PAID/PARTIALLY_PAID)`
  - `UC-AC06 (Xuất PDF/PNG Hóa đơn)` `<<extend>>` → `UC-AC05 (Quản lý Hóa đơn)`
  - `UC-AC04 (Xử lý chỉ số giảm bất thường)` `<<extend>>` → `UC-AC04 (Xác nhận chỉ số công tơ)` (kích hoạt khi `consumption < 0`)
- **Lưu ý phân quyền thực tế:** Trong Controller hiện tại, `Tạo/Khóa kỳ ghi chỉ số điện nước` chỉ mở cho `ADMIN`, `MANAGER`, nên không gắn `ACCOUNTANT` với Use Case đó.

---

## SƠ ĐỒ 5: USE CASE RIÊNG CHO `TECHNICIAN` (`UC_04_Technician`)

### 1. Danh sách Use Case & Quan hệ chính xác
- **System Boundary:** `HomeHub - Technician Workspace`
- **Actor:** `TECHNICIAN` (chính), `Google Gemini API`, `Google Sheets API` (phụ).
- **Use Cases của `TECHNICIAN`:**
  1. `UC-T01`: Xem Dashboard Kỹ thuật viên
  2. `UC-T02`: Xem danh sách Nhiệm vụ Phản ánh được giao (`/my-tasks`)
  3. `UC-T03`: Tiếp nhận (`Accept`) hoặc Trả lại (`Return`) Nhiệm vụ Phản ánh
  4. `UC-T04`: Cập nhật Tiến độ Xử lý Phản ánh (`IN_PROGRESS`, `WAITING_RESIDENT`, `RESOLVED`) kèm Ảnh sau sửa & Bình luận
  5. `UC-T05`: Dùng AI Phân tích Phản ánh được phân công (`/complaints/{id}/analyze`)
  6. `UC-T06`: Xem Tài sản, Lịch bảo trì & Ghi Nhật ký Bảo trì Thiết bị (`POST /api/maintenance/logs`)
  7. `UC-T07`: Xem Nhiệm vụ Ghi Chỉ số & Nộp Chỉ số Công tơ Điện/Nước (`technician-submit`)
  8. `UC-T08`: Quét ảnh Công tơ bằng AI Vision OCR (`ai-scan`)
  9. `UC-T09`: Chat nội bộ/phòng kỹ thuật, Đọc Tài liệu công khai/Thông báo, Hỏi Trợ lý AI & Đồng bộ 5 module kỹ thuật lên Google Sheets
- **Quan hệ `<<include>>` & `<<extend>>`:**
  - `UC-T03`, `UC-T04`, `UC-T05`, `UC-T07` `<<include>>` `Kiểm tra phân công hợp lệ của Kỹ thuật viên`
  - `UC-T08 (Quét AI OCR công tơ)` `<<extend>>` → `UC-T07 (Nộp chỉ số công tơ)`
  - `UC-T05 (AI Phân tích phản ánh)` `<<extend>>` → `UC-T02 (Xem chi tiết nhiệm vụ)`
  - `UC-T06 (Ghi nhật ký bảo trì)` `<<include>>` `Tự động tính lại nextDueDate cho Lịch bảo trì` (nếu gắn `scheduleId`)

---

## SƠ ĐỒ 6: USE CASE RIÊNG CHO `RESIDENT` (`UC_05_Resident`)

### 1. Danh sách Use Case & Quan hệ chính xác
- **System Boundary:** `HomeHub - Resident Portal & Mobile App`
- **Actor:** `RESIDENT` (chính), `Google Gemini API` (phụ).
- **Use Cases của `RESIDENT`:**
  1. `UC-R01`: Xem Dashboard Cư dân & Tổng quan Căn hộ của tôi
  2. `UC-R02`: Tra cứu Căn hộ, Nộp / Bổ sung / Hủy Yêu cầu Xác thực Cư trú & Upload Giấy tờ
  3. `UC-R03`: Gửi, Hủy hoặc Chấp nhận Lời mời Thành viên Căn hộ (`ResidentInvitation`)
  4. `UC-R04`: Xem Hợp đồng Căn hộ của mình & Tải bản PDF hợp đồng
  5. `UC-R05`: Đăng ký, Cập nhật & Hủy Phương tiện cho Căn hộ của mình
  6. `UC-R06`: Xem Chỉ số Điện/Nước tiêu thụ hàng tháng (`/api/utility-readings/my`)
  7. `UC-R07`: Xem Hóa đơn, Tải Hóa đơn PDF/PNG & Gửi Chứng từ Chuyển khoản Thanh toán + Tải Phiếu thu PDF
  8. `UC-R08`: Tạo Phản ánh Sự cố Thủ công & Đính kèm ảnh hiện trường
  9. `UC-R09`: Soạn & Gửi Phản ánh qua Trợ lý AI Hội thoại (`/api/ai/complaints/*`)
  10. `UC-R10`: Theo dõi tiến độ, Bình luận, Yêu cầu Mở lại (qua BQL? - *Wait: UI `ComplaintDetailPage` có nút gửi comment/rating, chỉ BQL mới gọi `/reopen`*) & Đánh giá 1–5 sao khi Phản ánh xong
  11. `UC-R11`: Đọc Bảng tin Thông báo, Tài liệu Nội quy Công khai, Chat (Cộng đồng/Tầng/1-1/Nhóm) & Hỏi Trợ lý AI cá nhân
- **Quan hệ `<<include>>` & `<<extend>>`:**
  - `UC-R04`, `UC-R05`, `UC-R07`, `UC-R08`, `UC-R09` `<<include>>` `Kiểm tra quyền sở hữu/cư trú Căn hộ (IDOR Guard)`
  - `UC-R09 (Soạn phản ánh bằng AI)` `<<extend>>` → `UC-R08 (Tạo phản ánh)` *(hoặc vẽ thành 2 Use Case con cùng trỏ sang `<<include>> Lưu hồ sơ Phản ánh`)*
  - `UC-R10 (Đánh giá chất lượng 1–5 sao)` `<<extend>>` → `UC-R10 (Theo dõi chi tiết Phản ánh)` *(chỉ mở rộng khi trạng thái đạt `RESOLVED`/`CLOSED` và chưa đánh giá)*
  - `UC-R07 (Gửi chứng từ chuyển khoản)` `<<include>>` `Upload ảnh chứng từ`

---

## HƯỚNG DẪN TỪNG BƯỚC VẼ TRÊN STARUML

1. **Tạo Diagram:** Chuột phải vào Model → `Add Diagram` → chọn **`Use Case Diagram`**.
2. **Tạo System Boundary:** Chọn công cụ **`UseCase Subject`** trên Toolbox, kéo thành hình chữ nhật lớn và đặt tên chính xác (ví dụ `HomeHub (BuildingCare) System`).
3. **Tạo Actor:**
   - Chọn **`Actor`** đặt ngoài System Boundary (trái cho người dùng, phải cho External Systems như `Google Gemini API`, `Google Sheets API`, `SMTP Mail Server`).
   - Trên sơ đồ Tổng thể, dùng **`Generalization`** kéo từ `ADMIN`, `MANAGER`, `ACCOUNTANT`, `TECHNICIAN`, `RESIDENT` về `Authenticated User` (chỉnh `isAbstract = true` trong Properties của `Authenticated User`).
4. **Tạo Use Case & Association:** Kéo **`Use Case`** vào bên trong `UseCase Subject`. Nối Actor với Use Case bằng **`Association`** (tắt mũi tên điều hướng nếu cần sạch theo chuẩn UML).
5. **Tạo `<<include>>` và `<<extend>>` đúng chiều:**
   - Chọn **`Include`**: kéo từ **Use Case chính** → **Use Case con bắt buộc**.
   - Chọn **`Extend`**: kéo từ **Use Case mở rộng (tùy chọn)** → **Use Case chính được mở rộng** *(lỗi phổ biến nhất là kéo ngược chiều Extend từ Use Case chính ra ngoài!)*. Có thể điền `Extension Point` (ví dụ `status == RESOLVED`) trên Use Case gốc.
6. **Lỗi thường gặp cần tránh:**
   - Không gán nhầm quyền (ví dụ kéo `RESIDENT` vào duyệt thanh toán hay kéo `MANAGER` vào tạo loại phí `FeeType`).
   - Không dùng `<<include>>` cho các nhánh tùy chọn (như AI OCR hay Xuất PDF) — phải dùng `<<extend>>`.
   - Không vẽ Use Case mà không có System Boundary.

---

<!-- SOURCE: docs/system-analysis-design/uml/02-activity-diagrams.md -->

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

---

<!-- SOURCE: docs/system-analysis-design/uml/03-sequence-diagrams.md -->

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
