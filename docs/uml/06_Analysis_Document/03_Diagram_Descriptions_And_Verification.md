# MÔ TẢ BIỂU ĐỒ UML VÀ BẢNG ĐỐI CHIẾU KIỂM TRA CHẤT LƯỢNG

> Tài liệu mô tả toàn bộ **50 biểu đồ UML** (1 Component + 6 Use Case + 20 Activity + 15 Sequence + 8 Class) đã xây dựng trong StarUML ([HomeHub_UML.mdj](../07_StarUML_Project/HomeHub_UML.mdj)) và đối chiếu 100% với mã nguồn thực tế tại `/home/bear/Projects/HomeHub`.

---

## 1. Danh mục và mô tả các biểu đồ đã xuất (PNG + `.mdj`)

### 1.1. Component Diagram (`01_Component_Diagram/`)
- **CD_00_Component_Diagram**: Kiến trúc phân tầng đầy đủ gồm `Web Client (Browser)`, `Android Client (Capacitor 8)`, `React Frontend (Vite + Tailwind)`, `API Client (Axios + STOMP)`, `REST API (/api/**)`, `WebSocket STOMP (/ws-chat)`, `Security Layer (JWT + RBAC)`, `Controller Layer (13 Controllers)`, `Scheduler (@Scheduled Tasks)`, `Service Layer`, `Repository Layer (54 JPA Repos)`, `Database (PostgreSQL / MySQL)`, cùng 4 dịch vụ ngoài (`Google Gemini API`, `Google Sheets & Drive API`, `SMTP Mail Server`, `Cloudinary Storage`).

### 1.2. Use Case Diagrams (`02_Use_Case_Diagrams/`)
- **UC_00_Overall**: Biểu đồ tổng quát với System Boundary `HomeHub – BuildingCare System`, kế thừa Actor (`ADMIN`, `MANAGER`, `ACCOUNTANT`, `TECHNICIAN`, `RESIDENT` -> `AuthenticatedUser`), `Guest` và 4 External Actors.
- **UC_01_Admin**: Quản lý tài khoản, khóa/mở khóa, gán vai trò, gửi reset password, nhật ký hoạt động, cấu hình hệ thống, cấu hình/xung đột Google Sheets, kiểm tra sức khỏe tích hợp.
- **UC_02_Manager**: Quản lý tòa nhà/tầng/căn hộ, hồ sơ cư dân, vòng đời cư trú, thẩm định yêu cầu cư trú & tạo hồ sơ offline, quản lý/xác minh/gia hạn/chấm dứt hợp đồng, phương tiện, thẩm định/phân công/nghiệm thu phản ánh, tài sản & lịch bảo trì, kỳ chốt điện nước, bảng tin & tài liệu.
- **UC_03_Accountant**: Quản lý loại phí, tài khoản thanh toán, biểu giá điện nước, ghi/xác nhận chỉ số & AI OCR, lập/sinh hàng loạt/hủy/quá hạn hóa đơn, ghi nhận/xác nhận/từ chối thanh toán, xuất biên lai/báo cáo tài chính XLSX/CSV.
- **UC_04_Technician**: Xem/nhận/trả nhiệm vụ phản ánh, cập nhật trạng thái & ảnh trước/sau sửa chữa, phân tích phản ánh bằng AI, ghi chỉ số điện nước & quét công tơ AI OCR, xem tài sản/lịch bảo trì & ghi nhận nhật ký bảo trì.
- **UC_05_Resident**: Xem căn hộ & hồ sơ cá nhân, nộp/bổ sung yêu cầu xác thực cư trú & upload tài liệu, mời thành viên/chấp nhận lời mời, xem hợp đồng, đăng ký/hủy phương tiện, xem chỉ số điện nước, xem/tải hóa đơn & gửi thanh toán chuyển khoản, tạo phản ánh thường hoặc qua trợ lý AI, bình luận/đánh giá phản ánh, xem thông báo/tài liệu & chat.

### 1.3. Activity Diagrams (`03_Activity_Diagrams/`)
20 biểu đồ hoạt động (`AD_01_Register` đến `AD_20_Google_Sheets_Sync`), phân chia Swimlane rõ ràng (Người dùng / Hệ thống / Tác nhân khác), đầy đủ Initial Node, Action, Decision Node, Merge Node, Fork/Join (cho xử lý song song như ghi log + đồng bộ + thông báo), Final Node và các nhánh ngoại lệ (`400`, `401`, `403`, `409`, `503`).

### 1.4. Sequence Diagrams (`04_Sequence_Diagrams/`)
15 biểu đồ tuần tự (`SD_01_Login` đến `SD_15_Google_Sheets_Sync`) thể hiện đúng chuỗi `Actor → Frontend → API Client → Controller → Service → Repository → Database → External Service`, sử dụng đúng tên class và method thực tế trong source code, kèm Combined Fragment `alt` / `opt` / `loop`.

### 1.5. Class Diagrams (`05_Class_Diagrams/`)
8 biểu đồ lớp (`CD_01_User_Management` đến `CD_08_Sync_And_Config`) bao phủ toàn bộ **55 `@Entity`** với thuộc tính, kiểu dữ liệu, visibility `private`, quan hệ JPA thực tế (`@ManyToOne`, `@OneToMany`, `@OneToOne`) và Composition (`cascade = CascadeType.ALL, orphanRemoval = true` / `@OnDelete(CASCADE)`). Các trường `Long` ID không có quan hệ JPA được giữ nguyên là thuộc tính `Long`.

---

## 2. Bảng đối chiếu kiểm tra chất lượng (Giai đoạn 10)

| Phân hệ | Source code | Use Case | Activity | Sequence | Class |
|---|---|---|---|---|---|
| Xác thực & Tài khoản (`AuthController`, `UserController`) | Đã kiểm tra | Đã vẽ (`UC_00`, `UC_01`) | Đã vẽ (`AD_01`, `AD_02`) | Đã vẽ (`SD_01`, `SD_02`) | Đã đối chiếu (`CD_01`) |
| Tòa nhà, Căn hộ & Phương tiện (`BuildingController`, `VehicleController`) | Đã kiểm tra | Đã vẽ (`UC_02`, `UC_05`) | Đã vẽ (`AD_03`, `AD_07`) | Đã vẽ (`SD_05`) | Đã đối chiếu (`CD_02`) |
| Cư dân, Cư trú & Hợp đồng (`ResidencyController`, `ContractController`) | Đã kiểm tra | Đã vẽ (`UC_02`, `UC_05`) | Đã vẽ (`AD_04`, `AD_05`, `AD_06`) | Đã vẽ (`SD_03`, `SD_04`) | Đã đối chiếu (`CD_03`) |
| Tài chính & Điện nước (`FinanceController`, `UtilityMeterController`) | Đã kiểm tra | Đã vẽ (`UC_03`, `UC_04`, `UC_05`) | Đã vẽ (`AD_08`, `AD_09`, `AD_10`, `AD_11`) | Đã vẽ (`SD_06`, `SD_07`, `SD_08`, `SD_09`) | Đã đối chiếu (`CD_04`) |
| Phản ánh & Bảo trì (`ComplaintController`, `MaintenanceController`) | Đã kiểm tra | Đã vẽ (`UC_02`, `UC_04`, `UC_05`) | Đã vẽ (`AD_12`, `AD_13`, `AD_14`, `AD_15`) | Đã vẽ (`SD_10`, `SD_11`, `SD_13`) | Đã đối chiếu (`CD_05`) |
| Thông báo & Tài liệu (`CommunicationController`, `BuildingDocumentController`) | Đã kiểm tra | Đã vẽ (`UC_00`, `UC_02`, `UC_05`) | Đã vẽ (`AD_16`, `AD_17`) | Đã kiểm tra (lồng trong luồng nghiệp vụ) | Đã đối chiếu (`CD_06`) |
| Chat thời gian thực (`ChatController`, `ChatWebSocketController`) | Đã kiểm tra | Đã vẽ (`UC_00`, `UC_05`) | Đã vẽ (`AD_18`) | Đã vẽ (`SD_14`) | Đã đối chiếu (`CD_07`) |
| Trợ lý AI (`AiComplaintController`, `HomeHubAiController`, `UtilityMeterAiService`) | Đã kiểm tra | Đã vẽ (`UC_00`, `UC_03`, `UC_04`, `UC_05`) | Đã vẽ (`AD_19`) | Đã vẽ (`SD_07`, `SD_12`) | Đã đối chiếu (`CD_04`, `CD_05`) |
| Đồng bộ Google Sheets & Cấu hình (`GoogleSheetsSyncController`) | Đã kiểm tra | Đã vẽ (`UC_01`, `UC_02`, `UC_03`, `UC_04`) | Đã vẽ (`AD_20`) | Đã vẽ (`SD_15`) | Đã đối chiếu (`CD_08`) |

---

## 3. Danh sách chức năng chưa đủ căn cứ / chưa hoàn thiện trong mã nguồn
1. **FCM Push Notification (Android)**: `notification-adapter.js` có khởi tạo `@capacitor/push-notifications`, nhưng thiếu `google-services.json` và Backend chưa có API đăng ký device token. Không đưa vào luồng gửi Push Notification qua FCM.
2. **UI kiểm tra tích hợp (`IntegrationHealthController`)**: Backend có `GET /api/integrations/status` và `POST /api/integrations/test-all`, nhưng Frontend chưa có màn hình gọi 2 endpoint này (chỉ xuất hiện ở tầng Backend Use Case `UC_01_Admin`).
