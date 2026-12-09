# Tài liệu API — BuildingCare

Tài liệu chi tiết tương tác có sẵn qua Swagger UI khi chạy Backend:
- `http://localhost:8080/swagger-ui.html`
- OpenAPI JSON: `http://localhost:8080/v3/api-docs`

Tất cả response sử dụng định dạng thống nhất `ApiResponse<T>`:
```json
{
  "success": true,
  "message": "Thành công",
  "data": {},
  "timestamp": "2026-12-07T14:30:00"
}
```

## 1. Xác thực (`/api/auth`)
| Method | Endpoint | Quyền | Mô tả |
|---|---|---|---|
| POST | `/api/auth/login` | Public | Đăng nhập bằng username hoặc email, trả Access Token + set HttpOnly cookie `bc_refresh_token` |
| POST | `/api/auth/register` | Public | Đăng ký tài khoản cư dân (`RESIDENT`), trả Access Token + set HttpOnly cookie `bc_refresh_token` |
| POST | `/api/auth/forgot-password` | Public | Yêu cầu đặt lại mật khẩu qua email (rate-limited, trả thông báo trung lập) |
| POST | `/api/auth/reset-password` | Public | Đặt lại mật khẩu mới bằng token hợp lệ, vô hiệu hóa token & thu hồi phiên cũ |
| POST | `/api/auth/refresh` | Public | Làm mới Access Token bằng Refresh Token (rotation) |
| POST | `/api/auth/logout` | Public | Đăng xuất & thu hồi Refresh Token trong DB |
| POST | `/api/auth/change-password` | Authenticated | Đổi mật khẩu & thu hồi toàn bộ phiên |
| GET | `/api/auth/me` | Authenticated | Lấy hồ sơ tài khoản hiện tại |

## 2. Tài khoản, Vai trò & Cấu hình (`/api/users`, `/api/roles`, `/api/settings`)
| Method | Endpoint | Quyền | Mô tả |
|---|---|---|---|
| GET | `/api/users` | ADMIN | Tìm kiếm, lọc theo vai trò/trạng thái, phân trang |
| POST | `/api/users` | ADMIN | Tạo tài khoản & gán vai trò |
| PUT | `/api/users/{id}` | ADMIN | Cập nhật thông tin tài khoản |
| PATCH | `/api/users/{id}/status` | ADMIN | Khóa / mở khóa tài khoản |
| PUT | `/api/users/{id}/roles` | ADMIN | Cập nhật vai trò người dùng |
| GET | `/api/users/technicians` | ADMIN, MANAGER | Danh sách kỹ thuật viên đang hoạt động |
| GET | `/api/roles` | ADMIN | Danh sách vai trò |
| GET | `/api/activity-logs` | ADMIN | Nhật ký hoạt động hệ thống |
| GET / PUT | `/api/settings`, `/api/settings/{key}` | ADMIN (GET: +MANAGER, ACCOUNTANT) | Xem và cập nhật cấu hình |

## 3. Tòa nhà, Cư dân & Phương tiện (`/api/floors`, `/api/apartments`, `/api/residents`, `/api/vehicles`)
| Method | Endpoint | Quyền | Mô tả |
|---|---|---|---|
| GET / POST / PUT | `/api/buildings`, `/api/buildings/{id}` | ADMIN, MANAGER (GET: Authenticated) | Quản lý danh mục tòa nhà (`code`, `name`) |
| GET / POST / PUT | `/api/floors`, `/api/floors/{id}` | ADMIN, MANAGER (GET: +ACCOUNTANT) | Quản lý tầng theo tòa nhà (`?buildingId=`) |
| GET | `/api/floors/{id}/apartments` | ADMIN, MANAGER, ACCOUNTANT | Căn hộ thuộc tầng |
| GET / POST / PUT / DELETE | `/api/apartments` | ADMIN, MANAGER (GET: +ACCOUNTANT) | CRUD & tìm kiếm/lọc (`keyword`, `buildingId`, `floorId`, `floorNumber`, `status`); tự sinh `apartmentCode` và khóa đổi vị trí khi đã có dữ liệu liên kết |
| GET | `/api/apartments/directory` | Authenticated | Danh mục mã căn hộ gọn |
| GET | `/api/apartments/lookup?code=...&floorNumber=...` | Authenticated | Kiểm tra tồn tại & đối chiếu `apartmentCode + floorNumber` trước khi gửi yêu cầu (không lộ thông tin chủ sở hữu) |
| GET | `/api/apartments/lookup-by-location?buildingId=...&floorNumber=...&apartmentNumber=...` | Authenticated | Hỗ trợ tra cứu khi cư dân quên mã căn hộ (không lộ thông tin chủ sở hữu) |
| GET | `/api/apartments/my` | RESIDENT | Danh sách căn hộ mà cư dân có quan hệ sở hữu hoặc cư trú đã xác minh |
| GET | `/api/residents/me/apartments` | RESIDENT | Tổng quan căn hộ đã xác minh (tách rõ quyền sở hữu `myOwnerships` + `%` và cư trú `myResidencies`) |
| POST / GET | `/api/residency-requests`, `/api/residency-requests/my`, `/{id}` | RESIDENT (chi tiết: +ADMIN, MANAGER) | Gửi và theo dõi yêu cầu xác minh (`OWNERSHIP` kèm `%`, `TENANCY`, `FAMILY_MEMBER` kèm `sponsorName`) |
| PUT / POST | `/api/residency-requests/{id}/resubmit`, `/{id}/cancel` | RESIDENT (chính chủ) | Bổ sung và gửi lại hồ sơ từ `REJECTED`/`NEED_MORE_INFO` hoặc hủy yêu cầu `PENDING`/`NEED_MORE_INFO` |
| POST / GET | `/api/residency-requests/{id}/documents`, `/api/residency-documents/{docId}/download` | RESIDENT (chính chủ), ADMIN, MANAGER | Upload và tải tài liệu xác minh được bảo vệ (không public) |
| POST / GET | `/api/residents/me/invitations`, `/{id}/accept`, `/{id}/cancel` | RESIDENT, ADMIN, MANAGER | Chủ sở hữu/chủ hộ/Manager mời thành viên gia đình (`MEMBER` không có quyền mời) |
| POST | `/api/manager/residency-requests/offline` | ADMIN, MANAGER | Ban quản lý tiếp nhận hồ sơ trực tiếp tại văn phòng (`channel=OFFLINE`, vẫn phải qua hàng chờ `PENDING` để duyệt) |
| GET / POST | `/api/manager/residency-requests`, `/{id}/approve`, `/{id}/request-more-info`, `/{id}/reject` | ADMIN, MANAGER | Danh sách, lọc, phê duyệt, yêu cầu bổ sung (`NEED_MORE_INFO`) hoặc từ chối kèm lý do bắt buộc |
| POST | `/api/manager/tenancies/expire-overdue`, `/tenancies/{id}/renew`, `/ownerships/{id}/end` | ADMIN, MANAGER | Đánh dấu hợp đồng thuê hết hạn (giữ lịch sử & không mất quyền sở hữu), gia hạn thuê, kết thúc sở hữu |
| GET | `/api/apartments/{id}` | ADMIN, MANAGER, ACCOUNTANT, RESIDENT (chỉ căn của mình) | Chi tiết căn hộ & cư trú |
| GET / POST / PUT | `/api/residents` | ADMIN, MANAGER | Quản lý hồ sơ cư dân |
| GET | `/api/residents/me` | RESIDENT | Hồ sơ & lịch sử cư trú cá nhân |
| POST | `/api/residents/assign` | ADMIN, MANAGER | Liên kết cư dân vào căn hộ |
| POST | `/api/residents/residencies/{id}/end` | ADMIN, MANAGER | Kết thúc cư trú (giữ lịch sử) |
| POST | `/api/residents/residencies/{id}/move` | ADMIN, MANAGER | Chuyển căn hộ (giữ lịch sử) |
| GET / POST / PUT / DELETE | `/api/vehicles` | ADMIN, MANAGER, RESIDENT (chỉ xe của căn hộ mình) | Quản lý phương tiện |
| GET | `/api/vehicles/my` | RESIDENT | Phương tiện của cư dân |

## 4. Phản ánh & Xử lý sự cố (`/api/complaints`, `/api/complaint-*`)
| Method | Endpoint | Quyền | Mô tả |
|---|---|---|---|
| GET | `/api/complaint-categories` | Authenticated | Danh mục phản ánh |
| GET | `/api/complaints` | ADMIN, MANAGER, RESIDENT (tự lọc theo cư dân) | Danh sách, tìm kiếm, lọc |
| GET | `/api/complaints/{id}` | ADMIN, MANAGER, TECHNICIAN (được giao), RESIDENT (chính chủ) | Chi tiết, lịch sử, bình luận, đánh giá |
| POST | `/api/complaints` | RESIDENT | Gửi phản ánh mới (status `PENDING`) |
| GET | `/api/ai/complaints/status` | RESIDENT | Kiểm tra trạng thái sẵn sàng của trợ lý HomeHub AI & giới hạn độ dài/lịch sử |
| POST | `/api/ai/complaints/chat` | RESIDENT | Phân tích tin nhắn tiếng Việt tự nhiên qua Gemini backend, trả câu hỏi bổ sung, cảnh báo an toàn & draft gợi ý |
| POST | `/api/ai/complaints/confirm` | RESIDENT | Xác nhận draft phản ánh từ AI (chống gửi trùng theo `clientRequestId` và tạo Complaint `PENDING` qua `ComplaintService`) |
| POST | `/api/complaints/{id}/confirm` | ADMIN, MANAGER | Xác nhận phản ánh (`CONFIRMED`) |
| POST | `/api/complaints/{id}/reject` | ADMIN, MANAGER | Từ chối kèm lý do (`REJECTED`) |
| POST | `/api/complaint-assignments` | ADMIN, MANAGER | Phân công kỹ thuật viên (`ASSIGNED`) |
| GET | `/api/complaint-assignments/my-tasks` | TECHNICIAN | Danh sách việc được giao |
| POST | `/api/complaint-assignments/{id}/accept` | TECHNICIAN (chính chủ) | Tiếp nhận nhiệm vụ |
| PATCH | `/api/complaints/{id}/status` | TECHNICIAN (chính chủ) | Cập nhật `IN_PROGRESS` / `WAITING_RESIDENT` / `RESOLVED` |
| POST | `/api/complaints/{id}/close` | ADMIN, MANAGER | Nghiệm thu & đóng (`CLOSED`) |
| POST | `/api/complaints/{id}/reopen` | ADMIN, MANAGER | Yêu cầu xử lý lại (`IN_PROGRESS`) |
| POST | `/api/complaint-comments` | Có quyền xem phản ánh | Thêm bình luận |
| POST | `/api/complaint-ratings` | RESIDENT (chính chủ, sau `RESOLVED`/`CLOSED`) | Đánh giá 1–5 sao |

## 5. Tài chính (`/api/fees`, `/api/invoices`, `/api/payments`, `/api/payment-accounts`)
| Method | Endpoint | Quyền | Mô tả |
|---|---|---|---|
| GET / POST / PUT | `/api/fees` | ADMIN, ACCOUNTANT (GET: +MANAGER, RESIDENT) | Quản lý danh mục phí |
| GET / POST | `/api/invoices`, `/api/invoices/generate-batch` | ADMIN, ACCOUNTANT (GET: +MANAGER) | Tạo hóa đơn lẻ & hàng loạt |
| GET | `/api/invoices/my` | RESIDENT | Hóa đơn của cư dân |
| GET | `/api/invoices/{id}` | ADMIN, MANAGER, ACCOUNTANT, RESIDENT (chính chủ) | Chi tiết hóa đơn + QR thanh toán |
| POST | `/api/invoices/mark-overdue` | ADMIN, ACCOUNTANT | Đánh dấu hóa đơn quá hạn |
| GET / POST | `/api/payments` | ADMIN, ACCOUNTANT, RESIDENT (chỉ `BANK_TRANSFER` căn hộ mình) | Lịch sử & tạo thanh toán |
| POST | `/api/payments/{id}/confirm` | ADMIN, ACCOUNTANT | Xác nhận thanh toán (`@Transactional`) |
| POST | `/api/payments/{id}/reject` | ADMIN, ACCOUNTANT | Từ chối thanh toán kèm lý do |
| GET / POST / PUT | `/api/payment-accounts` | ADMIN, ACCOUNTANT (GET: Authenticated) | Cấu hình tài khoản nhận tiền |

## 6. Thông báo, Dashboard, Báo cáo & Upload
- `/api/announcements` (GET, POST), `/api/notifications` (GET, `/unread-count`, `/{id}/read`, `/read-all`)
- `/api/dashboard/admin`, `/api/dashboard/accountant`, `/api/dashboard/technician`, `/api/dashboard/resident`
- `/api/reports/financial`, `/api/reports/invoices/export` (CSV UTF-8 BOM)
- `POST /api/files/upload` (multipart ảnh JPG/PNG/WEBP tối đa 5MB)
