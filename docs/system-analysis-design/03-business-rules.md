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
