package com.buildingcare.service.ai;

import com.buildingcare.dto.building.BuildingDtos;
import com.buildingcare.entity.Announcement;
import com.buildingcare.entity.ApartmentContract;
import com.buildingcare.entity.BuildingDocument;
import com.buildingcare.entity.Complaint;
import com.buildingcare.entity.ComplaintAssignment;
import com.buildingcare.entity.FeeType;
import com.buildingcare.entity.Invoice;
import com.buildingcare.entity.Resident;
import com.buildingcare.entity.UtilityMeterReading;
import com.buildingcare.entity.UtilityTariff;
import com.buildingcare.entity.Vehicle;
import com.buildingcare.entity.enums.ApartmentStatus;
import com.buildingcare.entity.enums.ComplaintStatus;
import com.buildingcare.entity.enums.InvoiceStatus;
import com.buildingcare.entity.enums.ResidencyRequestStatus;
import com.buildingcare.entity.enums.RoleCode;
import com.buildingcare.entity.enums.UtilityReadingStatus;
import com.buildingcare.entity.enums.VehicleStatus;
import com.buildingcare.repository.AnnouncementRepository;
import com.buildingcare.repository.ApartmentContractRepository;
import com.buildingcare.repository.ApartmentOwnerRepository;
import com.buildingcare.repository.ApartmentRepository;
import com.buildingcare.repository.ComplaintAssignmentRepository;
import com.buildingcare.repository.ComplaintRepository;
import com.buildingcare.repository.FeeTypeRepository;
import com.buildingcare.repository.InvoiceRepository;
import com.buildingcare.repository.ResidencyRequestRepository;
import com.buildingcare.repository.UtilityMeterReadingRepository;
import com.buildingcare.repository.UtilityTariffRepository;
import com.buildingcare.repository.VehicleRepository;
import com.buildingcare.security.CustomUserDetails;
import com.buildingcare.service.BuildingDocumentService;
import com.buildingcare.service.BuildingService;
import com.buildingcare.service.SettingService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class HomeHubAiContextBuilder {

    private static final Pattern CONTROL_CHARS = Pattern.compile("[\\p{Cntrl}&&[^\n\t]]");

    private final ComplaintRepository complaintRepository;
    private final ComplaintAssignmentRepository complaintAssignmentRepository;
    private final BuildingService buildingService;
    private final BuildingDocumentService buildingDocumentService;
    private final FeeTypeRepository feeTypeRepository;
    private final AnnouncementRepository announcementRepository;
    private final SettingService settingService;
    private final UtilityTariffRepository utilityTariffRepository;
    private final InvoiceRepository invoiceRepository;
    private final UtilityMeterReadingRepository utilityMeterReadingRepository;
    private final ApartmentContractRepository apartmentContractRepository;
    private final ApartmentOwnerRepository apartmentOwnerRepository;
    private final ApartmentRepository apartmentRepository;
    private final VehicleRepository vehicleRepository;
    private final ResidencyRequestRepository residencyRequestRepository;

    public String buildRoleScopedContext(CustomUserDetails actor) {
        StringBuilder sb = new StringBuilder();
        Set<RoleCode> roles = actor.getRoles();

        String buildingName = sanitizeOutputText(settingService.getValue("BUILDING_NAME", "HomeHub"), 120);
        String address = sanitizeOutputText(settingService.getValue("BUILDING_ADDRESS", ""), 200);
        String dueDays = sanitizeOutputText(settingService.getValue("INVOICE_DUE_DAYS", "10"), 20);
        String partial = sanitizeOutputText(settingService.getValue("ALLOW_PARTIAL_PAYMENT", "true"), 20);

        sb.append("- Thông tin tòa nhà: ").append(defaultIfBlank(buildingName, "HomeHub"));
        if (address != null && !address.isBlank()) {
            sb.append(" | Địa chỉ: ").append(address);
        }
        sb.append(" | Hạn thanh toán mặc định: ").append(defaultIfBlank(dueDays, "10"))
                .append(" ngày | Cho phép thanh toán một phần: ")
                .append("true".equalsIgnoreCase(partial) ? "Có" : "Không").append("\n");

        List<FeeType> activeFees = feeTypeRepository.findByActiveTrueOrderByNameAsc();
        if (!activeFees.isEmpty()) {
            sb.append("- Danh mục phí đang áp dụng (chỉ đọc):\n");
            activeFees.stream().limit(15).forEach(fee -> sb.append("  * ")
                    .append(sanitizeOutputText(fee.getName(), 100))
                    .append(" (").append(fee.getCode()).append("): ")
                    .append(fee.getDefaultUnitPrice() != null ? fee.getDefaultUnitPrice().toPlainString() : "0")
                    .append(" đ/").append(fee.getUnit()).append("\n"));
        }

        List<UtilityTariff> activeTariffs = utilityTariffRepository.findAllWithTiersOrderByEffective().stream()
                .filter(UtilityTariff::isActive)
                .limit(6)
                .toList();
        if (!activeTariffs.isEmpty()) {
            sb.append("- Biểu giá điện/nước đang kích hoạt (chỉ đọc):\n");
            for (UtilityTariff t : activeTariffs) {
                sb.append("  * ").append(t.getUtilityType()).append(" [").append(t.getCode()).append(" - ")
                        .append(sanitizeOutputText(t.getName(), 80)).append("] | Phương thức: ")
                        .append(t.getPricingMethod());
                if (t.getFixedUnitPrice() != null) {
                    sb.append(" | Đơn giá: ").append(t.getFixedUnitPrice().toPlainString()).append(" đ");
                }
                if (t.getTiers() != null && !t.getTiers().isEmpty()) {
                    String tierSummary = t.getTiers().stream()
                            .limit(6)
                            .map(tier -> (tier.getMinUnits() != null ? tier.getMinUnits().toPlainString() : "0")
                                    + "-" + (tier.getMaxUnits() != null ? tier.getMaxUnits().toPlainString() : "∞")
                                    + ": " + (tier.getUnitPrice() != null ? tier.getUnitPrice().toPlainString() : "0") + "đ")
                            .collect(Collectors.joining("; "));
                    sb.append(" | Bậc thang: ").append(tierSummary);
                }
                if (t.getVatPercent() != null) {
                    sb.append(" | VAT: ").append(t.getVatPercent().toPlainString()).append("%");
                }
                sb.append("\n");
            }
        }

        List<BuildingDocument> docs = buildingDocumentService.listPublishedDocuments();
        if (!docs.isEmpty()) {
            sb.append("- Nội quy & tài liệu công bố:\n");
            docs.stream().limit(10).forEach(doc -> sb.append("  * [").append(doc.getCategory()).append("] ")
                    .append(sanitizeOutputText(doc.getTitle(), 120))
                    .append(doc.getContentSummary() != null ? ": " + sanitizeOutputText(doc.getContentSummary(), 220) : "")
                    .append("\n"));
        }

        boolean isResidentOnly = roles.size() == 1 && roles.contains(RoleCode.RESIDENT);
        List<Long> aptIds = List.of();
        if (roles.contains(RoleCode.RESIDENT)) {
            List<BuildingDtos.ApartmentResponse> myApts = buildingService.getMyApartments();
            aptIds = myApts.stream().map(BuildingDtos.ApartmentResponse::getId).toList();
            String aptCodes = myApts.isEmpty() ? "Chưa liên kết căn hộ"
                    : myApts.stream().map(BuildingDtos.ApartmentResponse::getApartmentCode).collect(Collectors.joining(", "));
            sb.append("- Căn hộ của người dùng hiện tại: ").append(aptCodes).append("\n");

            appendResidentOwnContext(sb, actor.getId(), aptIds);
        }

        List<String> roleStrings = roles.stream().map(Enum::name).toList();
        List<Announcement> announcements = isResidentOnly
                ? announcementRepository.searchVisibleAnnouncements(
                        null, null, aptIds, roleStrings,
                        PageRequest.of(0, 6, Sort.by(Sort.Direction.DESC, "publishedAt"))).getContent()
                : announcementRepository.searchAnnouncements(
                        null, null,
                        PageRequest.of(0, 6, Sort.by(Sort.Direction.DESC, "publishedAt"))).getContent();

        if (!announcements.isEmpty()) {
            sb.append("- Thông báo gần đây trong phạm vi quyền:\n");
            announcements.forEach(a -> sb.append("  * ")
                    .append(sanitizeOutputText(a.getTitle(), 120))
                    .append(": ")
                    .append(sanitizeOutputText(a.getContent(), 200))
                    .append("\n"));
        }

        if (!isResidentOnly) {
            appendStaffOperationalContext(sb, actor.getId(), roles);
        }

        sb.append("- Hướng dẫn nghiệp vụ theo vai trò:\n");
        if (roles.contains(RoleCode.ADMIN) || roles.contains(RoleCode.MANAGER)) {
            sb.append("  * Quản trị & Quản lý: Tiếp nhận/xác nhận/phân công phản ánh, cấu hình kỳ ghi điện nước 60 căn, theo dõi bảo trì QR, duyệt hồ sơ cư trú, đồng bộ Google Sheets.\n");
        }
        if (roles.contains(RoleCode.ACCOUNTANT)) {
            sb.append("  * Kế toán: Cấu hình biểu giá điện/nước cố định hoặc bậc thang, kiểm tra và xác nhận chỉ số, lập hóa đơn hàng loạt, đối soát thanh toán và công nợ OVERDUE.\n");
        }
        if (roles.contains(RoleCode.TECHNICIAN)) {
            sb.append("  * Kỹ thuật viên: Cập nhật tiến độ và ảnh trước/sau sửa chữa tại 'Công việc được giao', quét AI hoặc nhập chỉ số đồng hồ tại 'Ghi chỉ số Điện / Nước', ghi nhật ký bảo trì.\n");
        }
        if (roles.contains(RoleCode.RESIDENT)) {
            sb.append("  * Cư dân: Gửi phản ánh bằng form truyền thống hoặc Trợ lý AI (/resident/complaints/ai-assistant), theo dõi hóa đơn tại 'Hóa đơn & Thanh toán', xem lịch sử chỉ số điện nước (chỉ đọc).\n");
        }
        return sb.toString();
    }

    private void appendResidentOwnContext(StringBuilder sb, Long userId, List<Long> aptIds) {
        if (!aptIds.isEmpty()) {
            List<Invoice> myInvoices = invoiceRepository.findByApartmentIds(aptIds);
            long unpaidCount = invoiceRepository.countUnpaidByApartmentIds(aptIds);
            BigDecimal totalDebt = invoiceRepository.sumRemainingByApartmentIds(aptIds);
            sb.append("- Tổng quan hóa đơn của căn hộ bạn: ")
                    .append(unpaidCount).append(" hóa đơn chưa thanh toán | Tổng còn nợ: ")
                    .append(totalDebt != null ? totalDebt.toPlainString() : "0").append(" đ\n");
            if (!myInvoices.isEmpty()) {
                myInvoices.stream().limit(5).forEach(inv -> sb.append("  * Hóa đơn ")
                        .append(inv.getInvoiceCode())
                        .append(" (").append(inv.getApartment().getApartmentCode())
                        .append(" - Kỳ ").append(inv.getBillingMonth()).append("/").append(inv.getBillingYear())
                        .append("): Tổng ").append(inv.getTotalAmount() != null ? inv.getTotalAmount().toPlainString() : "0")
                        .append(" đ | Còn lại ").append(inv.getRemainingAmount() != null ? inv.getRemainingAmount().toPlainString() : "0")
                        .append(" đ | Trạng thái: ").append(inv.getStatus())
                        .append(inv.getDueDate() != null ? " | Hạn: " + inv.getDueDate() : "")
                        .append("\n"));
            }

            List<UtilityMeterReading> myReadings = utilityMeterReadingRepository.findByApartmentIdsOrderByPeriodDesc(aptIds);
            if (!myReadings.isEmpty()) {
                sb.append("- Chỉ số điện/nước gần đây của căn hộ bạn:\n");
                myReadings.stream().limit(6).forEach(r -> sb.append("  * ")
                        .append(r.getApartment().getApartmentCode())
                        .append(" | ").append(r.getUtilityType())
                        .append(" kỳ ").append(r.getBillingMonth()).append("/").append(r.getBillingYear())
                        .append(": cũ ").append(r.getPreviousIndex() != null ? r.getPreviousIndex().toPlainString() : "0")
                        .append(" -> mới ").append(r.getCurrentIndex() != null ? r.getCurrentIndex().toPlainString() : "—")
                        .append(" | Tiêu thụ: ").append(r.getConsumption() != null ? r.getConsumption().toPlainString() : "—")
                        .append(" | Trạng thái: ").append(r.getStatus()).append("\n"));
            }

            List<Vehicle> myVehicles = vehicleRepository.findByApartmentIds(aptIds).stream()
                    .filter(v -> v.getStatus() == VehicleStatus.ACTIVE)
                    .limit(6)
                    .toList();
            if (!myVehicles.isEmpty()) {
                sb.append("- Phương tiện đang hoạt động của căn hộ bạn:\n");
                myVehicles.forEach(v -> sb.append("  * ")
                        .append(v.getApartment().getApartmentCode()).append(" | ")
                        .append(v.getVehicleType()).append(" | Biển số: ")
                        .append(sanitizeOutputText(v.getLicensePlate(), 30)).append("\n"));
            }
        }

        Optional<Resident> residentOpt = buildingService.findResidentByUserId(userId);
        if (residentOpt.isPresent()) {
            Long residentId = residentOpt.get().getId();
            List<Complaint> myComplaints = complaintRepository.searchComplaints(
                    null, null, null, null, null, residentId,
                    PageRequest.of(0, 5, Sort.by(Sort.Direction.DESC, "createdAt"))).getContent();
            if (!myComplaints.isEmpty()) {
                sb.append("- Phản ánh gần đây do bạn gửi:\n");
                myComplaints.forEach(c -> sb.append("  * ")
                        .append(c.getCode()).append(" (").append(c.getApartment().getApartmentCode()).append("): ")
                        .append(sanitizeOutputText(c.getTitle(), 100))
                        .append(" | Trạng thái: ").append(c.getStatus())
                        .append(" | Ưu tiên: ").append(c.getPriority()).append("\n"));
            }

            List<Long> ownedApartmentIds = apartmentOwnerRepository.findByResidentIdAndActiveTrue(residentId).stream()
                    .map(ao -> ao.getApartment().getId())
                    .toList();
            List<Long> safeOwnedIds = ownedApartmentIds.isEmpty() ? List.of(-1L) : ownedApartmentIds;
            List<ApartmentContract> myContracts = apartmentContractRepository.findVisibleForResident(residentId, safeOwnedIds);
            if (!myContracts.isEmpty()) {
                sb.append("- Hợp đồng căn hộ liên quan đến bạn:\n");
                myContracts.stream().limit(5).forEach(ct -> sb.append("  * ")
                        .append(ct.getContractCode()).append(" (").append(ct.getApartment().getApartmentCode())
                        .append(" - ").append(ct.getContractType()).append("): Trạng thái ")
                        .append(ct.getStatus())
                        .append(ct.getEndDate() != null ? " | Hết hạn: " + ct.getEndDate() : "")
                        .append("\n"));
            }
        }
    }

    private void appendStaffOperationalContext(StringBuilder sb, Long actorId, Set<RoleCode> roles) {
        if (roles.contains(RoleCode.ADMIN) || roles.contains(RoleCode.MANAGER)) {
            long totalApts = apartmentRepository.countByDeletedAtIsNull();
            long occupiedApts = apartmentRepository.countByStatusAndDeletedAtIsNull(ApartmentStatus.OCCUPIED);
            long pendingComplaints = complaintRepository.countByStatus(ComplaintStatus.PENDING);
            long inProgressComplaints = complaintRepository.countByStatus(ComplaintStatus.ASSIGNED)
                    + complaintRepository.countByStatus(ComplaintStatus.IN_PROGRESS);
            long pendingResidency = residencyRequestRepository.searchRequests(
                    null, null, ResidencyRequestStatus.PENDING, PageRequest.of(0, 1)).getTotalElements();
            sb.append("- Thống kê vận hành tòa nhà (tổng hợp nội bộ, không gồm dữ liệu cá nhân):\n")
                    .append("  * Căn hộ: ").append(occupiedApts).append("/").append(totalApts).append(" đang sử dụng\n")
                    .append("  * Phản ánh chờ tiếp nhận: ").append(pendingComplaints)
                    .append(" | Đang xử lý/phân công: ").append(inProgressComplaints).append("\n")
                    .append("  * Hồ sơ cư trú chờ duyệt: ").append(pendingResidency).append("\n");
        }
        if (roles.contains(RoleCode.ADMIN) || roles.contains(RoleCode.MANAGER) || roles.contains(RoleCode.ACCOUNTANT)) {
            long unpaid = invoiceRepository.countByStatus(InvoiceStatus.UNPAID);
            long partial = invoiceRepository.countByStatus(InvoiceStatus.PARTIALLY_PAID);
            long overdue = invoiceRepository.countByStatus(InvoiceStatus.OVERDUE);
            BigDecimal remaining = invoiceRepository.sumRemainingAmount();
            sb.append("- Tổng quan hóa đơn toàn tòa nhà (tổng hợp): Chưa thanh toán=")
                    .append(unpaid).append(", Thanh toán một phần=").append(partial)
                    .append(", Quá hạn=").append(overdue)
                    .append(" | Tổng công nợ còn lại: ")
                    .append(remaining != null ? remaining.toPlainString() : "0").append(" đ\n");
        }
        if (roles.contains(RoleCode.TECHNICIAN)) {
            List<ComplaintAssignment> techTasks = complaintAssignmentRepository.findTechnicianAssignments(
                    actorId, true, PageRequest.of(0, 6, Sort.by(Sort.Direction.DESC, "assignedAt"))).getContent();
            if (!techTasks.isEmpty()) {
                sb.append("- Công việc phản ánh đang được giao cho bạn:\n");
                techTasks.forEach(ca -> sb.append("  * ")
                        .append(ca.getComplaint().getCode())
                        .append(" (").append(ca.getComplaint().getApartment().getApartmentCode()).append("): ")
                        .append(sanitizeOutputText(ca.getComplaint().getTitle(), 100))
                        .append(" | Trạng thái: ").append(ca.getComplaint().getStatus())
                        .append(" | Ưu tiên: ").append(ca.getComplaint().getPriority()).append("\n"));
            }
            List<UtilityMeterReading> meterTasks = utilityMeterReadingRepository.findTechnicianTasks(actorId, null, null, null);
            if (!meterTasks.isEmpty()) {
                long needRecord = meterTasks.stream()
                        .filter(r -> r.getStatus() == UtilityReadingStatus.NOT_RECORDED || r.getStatus() == UtilityReadingStatus.ANOMALY)
                        .count();
                sb.append("- Nhiệm vụ ghi chỉ số điện/nước được giao cho bạn: ")
                        .append(meterTasks.size()).append(" mục (cần ghi/kiểm tra lại: ")
                        .append(needRecord).append(")\n");
            }
        }
    }

    private String sanitizeOutputText(String input, int maxLength) {
        if (input == null) return "";
        String cleaned = CONTROL_CHARS.matcher(input).replaceAll(" ").trim();
        return cleaned.length() > maxLength ? cleaned.substring(0, maxLength) + "..." : cleaned;
    }

    private String defaultIfBlank(String val, String fallback) {
        return (val == null || val.isBlank()) ? fallback : val;
    }
}
