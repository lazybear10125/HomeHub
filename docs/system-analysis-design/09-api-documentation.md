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
