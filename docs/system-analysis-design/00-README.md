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
