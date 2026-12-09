# HOMEHUB – HOÀN THIỆN HÓA ĐƠN, IN A4 & XUẤT PDF/PNG

## 1. Dữ liệu & Nghiệp vụ Hóa đơn

- Giữ nguyên bảng cốt lõi `invoices`, `invoice_items`, `payments`, `payment_accounts`, đồng bộ trực tiếp từ PostgreSQL (không đọc số liệu tài chính từ Google Sheets hay cache).
- Bổ sung trạng thái `CANCELLED` vào `InvoiceStatus` cùng cơ chế điều chỉnh và hủy hóa đơn an toàn kế toán:
  - `PUT /api/invoices/{id}` (`ADMIN, ACCOUNTANT`): Chỉ cho phép điều chỉnh hạn thanh toán, ghi chú hoặc dòng phí khi hóa đơn chưa phát sinh thanh toán (`paidAmount == 0` và chưa `PAID`/`PARTIALLY_PAID`/`CANCELLED`), ghi chi tiết giá trị trước/sau vào `activity_logs`.
  - `POST /api/invoices/{id}/cancel` (`ADMIN, ACCOUNTANT`): Yêu cầu lý do hủy, từ chối hủy nếu đã có thanh toán, đặt `remainingAmount = 0`, giữ lại bản ghi kế toán và gửi thông báo cho cư dân.
- Bổ sung đầy đủ thông tin hóa đơn: tên tòa nhà, địa chỉ, hotline (`BUILDING_NAME`, `BUILDING_ADDRESS`, `BUILDING_PHONE`, `BUILDING_LOGO_URL`), mã/số căn hộ, tầng, người chịu trách nhiệm thanh toán (`payerName`, `payerPhone`), chi tiết khoản thu và hướng dẫn chuyển khoản/VietQR khi `payment_accounts` đã cấu hình.

---

## 2. In A4, Xuất PDF Tiếng Việt & Xuất PNG

| Tính năng | Công nghệ | Tên file / Cơ chế |
|---|---|---|
| **Xem trước & In A4** | `InvoicePrintPreview` + `@media print` (`frontend/src/index.css`) | Ẩn `#root` (Sidebar, Header, nút thao tác), giữ bảng lặp `<thead>` khi sang trang, tránh cắt dòng bằng `break-inside: avoid` |
| **Xuất PDF (`GET /api/invoices/{id}/pdf`)** | OpenPDF `%PDF-1.4` + font nhúng `NotoSans-Regular.ttf` & `NotoSans-Bold.ttf` (`IDENTITY_H`) | `HOADON_{invoiceCode}_{apartmentCode}.pdf`, hỗ trợ đầy đủ dấu tiếng Việt và số trang `Trang X / Y` |
| **Xuất PNG (`GET /api/invoices/{id}/png`)** | Java 2D `Graphics2D` với font `NotoSans` (`1240px` chiều rộng A4 @ 150DPI, tự mở rộng chiều cao cho hóa đơn nhiều dòng) | `HOADON_{invoiceCode}_{apartmentCode}.png`, dùng chia sẻ nhanh hoặc Web Share API |

---

## 3. Phân quyền & Bảo toàn dữ liệu

- `ADMIN`, `MANAGER`, `ACCOUNTANT`: Xem, in, xuất PDF/PNG toàn tòa nhà; riêng `ADMIN`/`ACCOUNTANT` được tạo/điều chỉnh/hủy/xác nhận thanh toán.
- `RESIDENT`: Chỉ được xem, in, xuất PDF/PNG hóa đơn thuộc căn hộ mình (`BuildingService.requireResidentApartmentAccess`); truy cập hóa đơn căn hộ khác bị chặn `HTTP 403`.
- `TECHNICIAN`: Bị chặn `HTTP 403` trên toàn bộ API tài chính.
- In / xuất PDF / xuất PNG chỉ đọc (`@Transactional(readOnly = true)`), tuyệt đối không tạo Payment giả hoặc thay đổi trạng thái công nợ.
