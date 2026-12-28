package com.buildingcare.config;

import com.buildingcare.dto.finance.UtilityDtos;
import com.buildingcare.entity.*;
import com.buildingcare.entity.enums.*;
import com.buildingcare.repository.*;
import com.buildingcare.service.FileStorageService;
import com.buildingcare.service.UtilityTariffService;
import com.lowagie.text.Document;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.PdfWriter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Idempotent operational & media demo seeder for non-production environments.
 * Populates DEMO contracts (with real PDF scans), building documents, maintenance
 * assets/schedules/logs, official-structure DEMO utility tariffs & 60-apartment meter
 * readings across 3 periods, and complaint photo attachments.
 */
@Slf4j
@Component
@Profile("!prod & !production & !render")
@RequiredArgsConstructor
public class DemoOperationsSeeder {

    private final ApartmentContractRepository contractRepository;
    private final ContractHistoryRepository contractHistoryRepository;
    private final BuildingDocumentRepository buildingDocumentRepository;
    private final BuildingAssetRepository assetRepository;
    private final MaintenanceScheduleRepository scheduleRepository;
    private final MaintenanceLogRepository maintenanceLogRepository;
    private final UtilityTariffRepository tariffRepository;
    private final UtilityTariffHistoryRepository tariffHistoryRepository;
    private final UtilityBillingPeriodRepository periodRepository;
    private final UtilityMeterReadingRepository readingRepository;
    private final ComplaintRepository complaintRepository;
    private final ComplaintAttachmentRepository attachmentRepository;
    private final FileStorageService fileStorageService;
    private final UtilityTariffService tariffService;
    private final FloorRepository floorRepository;
    private final InspectionRequestRepository inspectionRequestRepository;
    private final InspectionChecklistItemRepository inspectionChecklistRepository;
    private final InspectionAiAnalysisRepository inspectionAiAnalysisRepository;
    private final AcceptanceRecordRepository acceptanceRecordRepository;
    private final InspectionHistoryRepository inspectionHistoryRepository;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final TechnicianTeamRepository technicianTeamRepository;
    private final TechnicianProfileRepository technicianProfileRepository;

    @Transactional
    public void seedOperationsData(
            Building buildingA,
            Map<String, Apartment> aptMap,
            List<Resident> residents,
            User admin,
            User manager,
            User accountant,
            User tech1,
            User tech2
    ) {
        seedDemoContracts(aptMap, residents, admin, manager);
        seedDemoBuildingDocuments(manager);
        seedDemoMaintenance(buildingA, manager, tech1, tech2);
        seedDemoUtilityTariffsPeriodsAndReadings(aptMap, manager, accountant, tech1);
        seedDemoComplaintAttachments(manager, tech1, tech2);
        seedDemoTechnicianWorkforce(tech1, tech2);
        seedDemoInspections(buildingA, manager, tech1, tech2);
    }

    private void seedDemoContracts(Map<String, Apartment> aptMap, List<Resident> residents, User admin, User manager) {
        Resident r1 = residents.get(0);   // Nguyễn Văn An (resident1): A1301, A0501, A0805
        Resident r2 = residents.get(1);   // Trần Thị Bình: A1401 tenant
        Resident r3 = residents.get(2);   // Lê Minh Cường: A1402
        Resident r7 = residents.get(6);   // Hoàng Quốc Hải: A0702
        Resident r8 = residents.get(7);   // Bùi Phương Hoa: A1603
        Resident r12 = residents.get(11); // Lý Hồng Nhung: A0805 tenant
        Resident r13 = residents.get(12); // Phan Thanh Phong: A1604
        Resident r19 = residents.get(18); // Nguyễn Hữu Vinh: A1102 pending
        Resident r21 = residents.get(20); // Kiều Anh Vũ: A1204 need more info
        Resident r23 = residents.get(22); // Đào Nhật Hoàng: A0901 tenant

        LocalDate today = LocalDate.now();
        ensureContract("HD-DEMO-A0101-MB", ContractType.SALE, aptMap.get("A1301"), r1, ContractSignerRole.BUYER,
                today.minusMonths(18), today.minusMonths(18), null, new BigDecimal("2650000000"),
                ContractStatus.ACTIVE, true, new BigDecimal("100.00"),
                "[DEMO] Hợp đồng mua bán căn hộ A1301 (tài liệu minh họa)", null, null, admin, manager);

        ensureContract("HD-DEMO-A0501-MB", ContractType.SALE, aptMap.get("A0501"), r1, ContractSignerRole.BUYER,
                today.minusMonths(10), today.minusMonths(10), null, new BigDecimal("1980000000"),
                ContractStatus.ACTIVE, false, new BigDecimal("100.00"),
                "[DEMO] Hợp đồng mua bán căn hộ A0501 (tài liệu minh họa)", null, null, admin, manager);

        ensureContract("HD-DEMO-A0805-MB", ContractType.SALE, aptMap.get("A0805"), r1, ContractSignerRole.BUYER,
                today.minusMonths(14), today.minusMonths(14), null, new BigDecimal("3820000000"),
                ContractStatus.ACTIVE, false, new BigDecimal("100.00"),
                "[DEMO] Hợp đồng mua bán căn hộ A0805 (tài liệu minh họa)", null, null, admin, manager);

        ensureContract("HD-DEMO-A0805-TH", ContractType.RENT, aptMap.get("A0805"), r12, ContractSignerRole.TENANT,
                today.minusMonths(4), today.minusMonths(4), today.plusMonths(8), new BigDecimal("18000000"),
                ContractStatus.ACTIVE, true, null,
                "[DEMO] Hợp đồng thuê căn hộ A0805 thời hạn 12 tháng (chủ hộ Nguyễn Văn An cho thuê)", null, null, manager, manager);

        ensureContract("HD-DEMO-A0201-TH", ContractType.RENT, aptMap.get("A1401"), r2, ContractSignerRole.TENANT,
                today.minusMonths(3), today.minusMonths(3), today.plusMonths(9), new BigDecimal("14000000"),
                ContractStatus.ACTIVE, true, null,
                "[DEMO] Hợp đồng thuê căn hộ A1401 thời hạn 12 tháng", null, null, manager, manager);

        ensureContract("HD-DEMO-A0702-TH", ContractType.RENT, aptMap.get("A0702"), r7, ContractSignerRole.TENANT,
                today.minusMonths(11).minusDays(12), today.minusMonths(11).minusDays(12), today.plusDays(18), new BigDecimal("13500000"),
                ContractStatus.ACTIVE, true, null,
                "[DEMO] Hợp đồng thuê A0702 sắp hết hạn trong 18 ngày (cần nhắc gia hạn)", null, null, manager, manager);

        ensureContract("HD-DEMO-A0403-TH", ContractType.RENT, aptMap.get("A1603"), r8, ContractSignerRole.TENANT,
                today.minusMonths(11).minusDays(5), today.minusMonths(11).minusDays(5), today.plusDays(25), new BigDecimal("13000000"),
                ContractStatus.ACTIVE, true, null,
                "[DEMO] Hợp đồng thuê A1603 sắp đến hạn gia hạn (còn 25 ngày)", null, null, manager, manager);

        ensureContract("HD-DEMO-A0901-TH", ContractType.RENT, aptMap.get("A0901"), r23, ContractSignerRole.TENANT,
                today.minusMonths(2), today.minusMonths(2), today.plusMonths(10), new BigDecimal("12500000"),
                ContractStatus.ACTIVE, true, null,
                "[DEMO] Hợp đồng thuê căn hộ A0901", null, null, manager, manager);

        ensureContract("HD-DEMO-A1102-MB", ContractType.SALE, aptMap.get("A1102"), r19, ContractSignerRole.BUYER,
                today.minusDays(2), today.minusDays(2), null, new BigDecimal("2450000000"),
                ContractStatus.PENDING, true, new BigDecimal("100.00"),
                "[DEMO] Hợp đồng mua bán A1102 đang chờ Ban quản lý thẩm định", null, null, manager, null);

        ensureContract("HD-DEMO-A1204-TH", ContractType.RENT, aptMap.get("A1204"), r21, ContractSignerRole.TENANT,
                today.minusDays(3), today.minusDays(3), today.plusMonths(12), new BigDecimal("15000000"),
                ContractStatus.NEED_MORE_INFO, true, null,
                "[DEMO] Thiếu phụ lục xác nhận bàn giao tài sản", "Vui lòng bổ sung trang chữ ký phụ lục bàn giao.", null, manager, manager);

        ensureContract("HD-DEMO-A0404-EX", ContractType.RENT, aptMap.get("A1604"), r13, ContractSignerRole.REPRESENTATIVE,
                today.minusMonths(13), today.minusMonths(13), today.minusMonths(1), new BigDecimal("12000000"),
                ContractStatus.EXPIRED, false, null,
                "[DEMO] Hợp đồng cũ đã hết hiệu lực", null, null, manager, manager);

        ensureContract("HD-DEMO-A0202-SV", ContractType.OTHER, aptMap.get("A1402"), r3, ContractSignerRole.BUYER,
                today.minusDays(1), today.plusDays(1), today.plusYears(1), new BigDecimal("1500000"),
                ContractStatus.DRAFT, false, null,
                "[DEMO] Bản nháp thỏa thuận sử dụng gói tiện ích nội khu", null, null, admin, null);
    }

    private void ensureContract(String code, ContractType type, Apartment apt, Resident signer, ContractSignerRole signerRole,
                                LocalDate signedDate, LocalDate startDate, LocalDate endDate, BigDecimal value,
                                ContractStatus status, boolean alsoResiding, BigDecimal ownershipPct,
                                String note, String rejectionReason, String terminationReason,
                                User creator, User verifier) {
        if (apt == null || contractRepository.existsByContractCodeIgnoreCaseAndDeletedAtIsNull(code)) {
            return;
        }
        byte[] pdfBytes = createDemoPdfBytes(
                "HOMEHUB - [DEMO] HOP DONG MINH HOA",
                "Ma hop dong: " + code + "\n"
                        + "Can ho: " + apt.getApartmentCode() + " | Loai: " + type.name() + "\n"
                        + "Ben ky: " + signer.getFullName() + " (" + signerRole.name() + ")\n"
                        + "Hieu luc: " + startDate + (endDate != null ? " -> " + endDate : " -> Lau dai") + "\n"
                        + "Trang thai: " + status.name() + "\n\n"
                        + "LUU Y: Day la ban scan minh hoa phuc vu moi truong DEMO HomeHub, khong phai tai lieu phap ly that."
        );
        String fileName = code.toLowerCase() + "-demo.pdf";
        String storedPath = fileStorageService.ensurePrivateDemoFile("contracts", fileName, pdfBytes);

        ApartmentContract contract = contractRepository.save(ApartmentContract.builder()
                .contractCode(code)
                .contractType(type)
                .apartment(apt)
                .signerResident(signer)
                .signerName(signer.getFullName())
                .signerPhone(signer.getPhone())
                .signerEmail(signer.getEmail())
                .signerIdCard(signer.getIdCardNumber())
                .signerRole(signerRole)
                .signedDate(signedDate)
                .startDate(startDate)
                .endDate(endDate)
                .contractValue(value)
                .status(status)
                .alsoResiding(alsoResiding)
                .ownershipPercentage(ownershipPct)
                .documentStoredPath(storedPath)
                .documentFileName(fileName)
                .documentContentType("application/pdf")
                .documentFileSize((long) pdfBytes.length)
                .note(note)
                .rejectionReason(rejectionReason)
                .terminationReason(terminationReason)
                .createdBy(creator)
                .verifiedBy(status == ContractStatus.ACTIVE || status == ContractStatus.EXPIRED ? verifier : null)
                .verifiedAt(status == ContractStatus.ACTIVE || status == ContractStatus.EXPIRED ? LocalDateTime.now().minusDays(2) : null)
                .build());

        contractHistoryRepository.save(ContractHistory.builder()
                .contract(contract)
                .action("CREATE")
                .fromStatus(null)
                .toStatus(ContractStatus.DRAFT.name())
                .detail("Khởi tạo hợp đồng DEMO " + code + " cho căn hộ " + apt.getApartmentCode())
                .actor(creator)
                .build());

        if (status != ContractStatus.DRAFT) {
            contractHistoryRepository.save(ContractHistory.builder()
                    .contract(contract)
                    .action(status == ContractStatus.ACTIVE ? "VERIFY" : "UPDATE_STATUS")
                    .fromStatus(ContractStatus.DRAFT.name())
                    .toStatus(status.name())
                    .reason(rejectionReason)
                    .detail("Trạng thái DEMO hiện tại: " + status.name())
                    .actor(verifier != null ? verifier : creator)
                    .build());
        }
    }

    private void seedDemoBuildingDocuments(User manager) {
        if (buildingDocumentRepository.count() > 0) {
            return;
        }
        record DocSpec(String fileName, String title, String category, String description, String summary, boolean published) {}
        List<DocSpec> specs = List.of(
                new DocSpec("demo-noi-quy-toa-a.pdf",
                        "[DEMO] Nội quy quản lý & sử dụng nhà chung cư Tòa A",
                        "REGULATION",
                        "Quy định giờ giấc sinh hoạt, giữ gìn vệ sinh, an ninh và trật tự khu vực công cộng.",
                        "Giờ yên tĩnh 22:00-06:00; giữ sạch hành lang và thang máy; tuân thủ phân loại rác và kiểm soát thẻ từ ra vào.",
                        true),
                new DocSpec("demo-quy-dinh-pccc.pdf",
                        "[DEMO] Quy trình phòng cháy chữa cháy & thoát nạn Tòa A",
                        "REGULATION",
                        "Hướng dẫn sử dụng bình chữa cháy, chuông báo cháy và lối thoát hiểm theo từng tầng.",
                        "Không để vật cản tại cầu thang bộ thoát hiểm; gọi ngay Bảo vệ hoặc 114 khi phát hiện khói/cháy.",
                        true),
                new DocSpec("demo-huong-dan-homehub.pdf",
                        "[DEMO] Hướng dẫn cư dân sử dụng HomeHub & thanh toán hóa đơn",
                        "GUIDE",
                        "Tài liệu hướng dẫn tra cứu hóa đơn, gửi phản ánh AI và theo dõi chỉ số điện nước.",
                        "Hóa đơn phát hành đầu tháng, hạn thanh toán 15 ngày, hỗ trợ chuyển khoản và thanh toán một phần.",
                        true),
                new DocSpec("demo-mau-dang-ky-cu-tru.pdf",
                        "[DEMO] Biểu mẫu đăng ký cư trú, tạm trú & cấp thẻ xe",
                        "FORM",
                        "Mẫu kê khai thông tin thành viên gia đình, người thuê và đăng ký phương tiện tầng hầm.",
                        "Cư dân có thể nộp trực tiếp qua mục Căn hộ & Hợp đồng hoặc tại quầy lễ tân Ban quản lý.",
                        true),
                new DocSpec("demo-quy-dinh-thi-cong.pdf",
                        "[DEMO] Quy định sửa chữa, thi công nội thất căn hộ",
                        "NOTICE",
                        "Khung giờ thi công cho phép 08:00-11:30 và 13:30-17:30 từ Thứ 2 đến Thứ 6.",
                        "Mọi hoạt động khoan đục, vận chuyển vật liệu qua thang hàng cần đăng ký trước 48 giờ với Ban quản lý.",
                        true),
                new DocSpec("demo-du-thao-dien-tap-pccc.pdf",
                        "[DEMO Nội bộ] Kế hoạch diễn tập PCCC định kỳ Quý tới",
                        "NOTICE",
                        "Bản dự thảo kế hoạch diễn tập nội bộ chưa công bố cho cư dân.",
                        "Tài liệu nội bộ Ban quản lý.",
                        false)
        );

        for (DocSpec s : specs) {
            byte[] pdf = createDemoPdfBytes("HOMEHUB - " + s.category(), s.title() + "\n\n" + s.description() + "\n\n" + s.summary());
            String storedPath = fileStorageService.ensurePrivateDemoFile("residency", s.fileName(), pdf);
            buildingDocumentRepository.save(BuildingDocument.builder()
                    .title(s.title())
                    .category(s.category())
                    .description(s.description())
                    .contentSummary(s.summary())
                    .fileName(s.fileName())
                    .storedPath(storedPath)
                    .contentType("application/pdf")
                    .fileSize(pdf.length)
                    .published(s.published())
                    .uploadedBy(manager)
                    .build());
        }
    }

    private void seedDemoMaintenance(Building buildingA, User manager, User tech1, User tech2) {
        BuildingAsset elv1 = ensureAsset("ELV-A01", "Thang máy khách số 01 - Tòa A", "ELEVATOR", buildingA,
                "Hành lang lõi thang máy Tòa A", "SN-ELV-2024-01", "ACTIVE", LocalDate.now().minusYears(2),
                "Tải trọng 1000kg (13 người), phục vụ tầng B1 - Tầng 12");
        BuildingAsset elv2 = ensureAsset("ELV-A02", "Thang máy khách số 02 - Tòa A", "ELEVATOR", buildingA,
                "Hành lang lõi thang máy Tòa A", "SN-ELV-2024-02", "ACTIVE", LocalDate.now().minusYears(2),
                "Kiểm định an toàn định kỳ hàng năm");
        BuildingAsset pump = ensureAsset("PUMP-B01", "Cụm máy bơm cấp nước tăng áp số 01", "WATER_PUMP", buildingA,
                "Phòng kỹ thuật tầng hầm B1", "SN-PUMP-2024-11", "ACTIVE", LocalDate.now().minusMonths(18),
                "Bơm biến tần cung cấp nước tầng 01 - 12");
        BuildingAsset fire = ensureAsset("FIRE-SYS-01", "Tủ trung tâm báo cháy & bơm chữa cháy", "FIRE_SAFETY", buildingA,
                "Phòng trực kỹ thuật PCCC tầng 01", "SN-FIRE-2024-05", "ACTIVE", LocalDate.now().minusYears(2),
                "Hệ thống báo cháy địa chỉ toàn Tòa A");
        BuildingAsset gen = ensureAsset("GEN-B01", "Máy phát điện dự phòng 450kVA", "GENERATOR", buildingA,
                "Trạm máy phát khu A - Hầm B1", "SN-GEN-2024-09", "ACTIVE", LocalDate.now().minusMonths(20),
                "Chạy tải dự phòng tự động ATS khi mất điện lưới");
        BuildingAsset hvac = ensureAsset("HVAC-ROOF-01", "Quạt tăng áp cầu thang thoát hiểm", "HVAC", buildingA,
                "Sân thượng mái Tòa A", "SN-HVAC-2024-03", "MAINTENANCE", LocalDate.now().minusYears(2),
                "Đang hiệu chỉnh dây curoa và cảm biến chênh áp");

        MaintenanceSchedule s1 = ensureSchedule(elv1, "Bảo dưỡng định kỳ thang máy số 01",
                "Kiểm tra cáp tải, ray dẫn hướng, phanh hãm và cứu hộ tự động ARD", 30,
                LocalDate.now().plusDays(5), tech1, LocalDateTime.now().minusDays(25));
        MaintenanceSchedule s2 = ensureSchedule(elv2, "Kiểm tra rung lắc & phanh tầng 08 thang máy số 02",
                "Hiệu chỉnh cảm biến dừng tầng và kiểm tra guốc trượt theo phản ánh cư dân", 30,
                LocalDate.now().plusDays(1), tech1, LocalDateTime.now().minusDays(29));
        MaintenanceSchedule s3 = ensureSchedule(pump, "Bảo trì cụm bơm cấp nước tầng 1-12",
                "Kiểm tra áp suất bình tích áp, phớt bơm và tủ điều khiển biến tần", 45,
                LocalDate.now().minusDays(2), tech2, LocalDateTime.now().minusDays(47));
        MaintenanceSchedule s4 = ensureSchedule(fire, "Kiểm định bình cứu hỏa & đầu báo khói hành lang",
                "Thử chuông, còi, đầu báo nhiệt/khói toàn bộ 12 tầng", 30,
                LocalDate.now().plusDays(10), tech1, LocalDateTime.now().minusDays(20));
        MaintenanceSchedule s5 = ensureSchedule(gen, "Chạy thử không tải máy phát điện 450kVA",
                "Kiểm tra mức dầu bôi trơn, nước làm mát và ắc quy khởi động ATS", 14,
                LocalDate.now().plusDays(3), tech2, LocalDateTime.now().minusDays(11));
        MaintenanceSchedule s6 = ensureSchedule(hvac, "Thay dây curoa & cân chỉnh quạt tăng áp",
                "Xử lý tiếng ồn vòng bi và kiểm tra lưu lượng gió cầu thang bộ", 60,
                LocalDate.now().plusDays(2), tech2, LocalDateTime.now().minusDays(58));

        if (maintenanceLogRepository.count() == 0) {
            maintenanceLogRepository.save(MaintenanceLog.builder()
                    .asset(elv1).schedule(s1).performedBy(tech1).performedAt(LocalDateTime.now().minusDays(25))
                    .result("COMPLETED").cost(new BigDecimal("1800000"))
                    .summary("Đã tra dầu ray, kiểm tra hộp số và test hệ thống liên lạc khẩn cấp ổn định.").build());
            maintenanceLogRepository.save(MaintenanceLog.builder()
                    .asset(pump).schedule(s3).performedBy(tech2).performedAt(LocalDateTime.now().minusDays(18))
                    .result("COMPLETED").cost(new BigDecimal("950000"))
                    .summary("Thay gioăng phớt bơm số 2, áp lực đường ống ổn định ở 4.2 bar.").build());
            maintenanceLogRepository.save(MaintenanceLog.builder()
                    .asset(fire).schedule(s4).performedBy(tech1).performedAt(LocalDateTime.now().minusDays(12))
                    .result("COMPLETED").cost(new BigDecimal("1200000"))
                    .summary("Test 100% đầu báo khói hành lang 12 tầng và kiểm tra áp suất bình chữa cháy.").build());
            maintenanceLogRepository.save(MaintenanceLog.builder()
                    .asset(gen).schedule(s5).performedBy(tech2).performedAt(LocalDateTime.now().minusDays(7))
                    .result("COMPLETED").cost(new BigDecimal("650000"))
                    .summary("Chạy thử ATS 15 phút, điện áp ổn định 380V/220V.").build());
            maintenanceLogRepository.save(MaintenanceLog.builder()
                    .asset(hvac).schedule(s6).performedBy(tech2).performedAt(LocalDateTime.now().minusDays(2))
                    .result("ISSUE_FOUND").cost(new BigDecimal("2150000"))
                    .summary("Phát hiện dây curoa mòn và vòng bi kêu nhẹ, đã đặt linh kiện thay thế hoàn tất trong tuần.").build());
        }
    }

    private BuildingAsset ensureAsset(String code, String name, String category, Building building,
                                      String location, String serial, String status, LocalDate installedDate, String note) {
        if (assetRepository.existsByCodeIgnoreCase(code)) {
            return assetRepository.findAll().stream()
                    .filter(a -> code.equalsIgnoreCase(a.getCode()))
                    .findFirst().orElseThrow();
        }
        return assetRepository.save(BuildingAsset.builder()
                .code(code).name(name).category(category).building(building)
                .location(location).serialNumber(serial).status(status)
                .installedDate(installedDate).note(note).build());
    }

    private MaintenanceSchedule ensureSchedule(BuildingAsset asset, String title, String desc, int freqDays,
                                               LocalDate nextDueDate, User tech, LocalDateTime lastCompletedAt) {
        return scheduleRepository.findAllWithDetailsOrderByNextDueDate().stream()
                .filter(s -> s.getAsset().getId().equals(asset.getId()) && s.getTitle().equals(title))
                .findFirst()
                .orElseGet(() -> scheduleRepository.save(MaintenanceSchedule.builder()
                        .asset(asset).title(title).description(desc).frequencyDays(freqDays)
                        .nextDueDate(nextDueDate).assignedTechnician(tech).active(true)
                        .lastCompletedAt(lastCompletedAt).build()));
    }

    private void seedDemoUtilityTariffsPeriodsAndReadings(
            Map<String, Apartment> aptMap,
            User manager,
            User accountant,
            User tech1
    ) {
        YearMonth currentYm = YearMonth.now();
        LocalDate demoEffStart = LocalDate.of(currentYm.getYear() - 1, 1, 1);

        UtilityTariff elecTariff = ensureTariff(
                "DEMO-ELEC-2026",
                "[DEMO] Biểu giá điện sinh hoạt bậc thang",
                UtilityType.ELECTRICITY,
                TariffPricingMethod.TIERED,
                null,
                new BigDecimal("8.00"),
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                demoEffStart,
                List.of(
                        tierSpec(1, "Bậc 1 (0 - 50 kWh)", "0", "50", "1806"),
                        tierSpec(2, "Bậc 2 (50 - 100 kWh)", "50", "100", "1866"),
                        tierSpec(3, "Bậc 3 (100 - 200 kWh)", "100", "200", "2167"),
                        tierSpec(4, "Bậc 4 (Trên 200 kWh)", "200", null, "2729")
                ),
                accountant
        );

        UtilityTariff waterTariff = ensureTariff(
                "DEMO-WATER-2026",
                "[DEMO] Biểu giá nước sinh hoạt bậc thang",
                UtilityType.WATER,
                TariffPricingMethod.TIERED,
                null,
                new BigDecimal("5.00"),
                new BigDecimal("10.00"),
                BigDecimal.ZERO,
                demoEffStart,
                List.of(
                        tierSpec(1, "Bậc 1 (0 - 10 m³)", "0", "10", "8500"),
                        tierSpec(2, "Bậc 2 (10 - 20 m³)", "10", "20", "9900"),
                        tierSpec(3, "Bậc 3 (Trên 20 m³)", "20", null, "16000")
                ),
                accountant
        );

        String elecSampleImg = fileStorageService.ensurePublicDemoImage(
                "demo-meter-elec.png", createMeterSamplePng("A1301 kWh", "01428"));
        String waterSampleImg = fileStorageService.ensurePublicDemoImage(
                "demo-meter-water.png", createMeterSamplePng("A1301 m3", "00086"));

        List<Apartment> allApartments = new ArrayList<>(aptMap.values());
        YearMonth[] months = {currentYm.minusMonths(2), currentYm.minusMonths(1), currentYm};

        for (int mIdx = 0; mIdx < months.length; mIdx++) {
            YearMonth ym = months[mIdx];
            UtilityPeriodStatus pStatus = mIdx < 2 ? UtilityPeriodStatus.CLOSED : UtilityPeriodStatus.OPEN;

            UtilityBillingPeriod elecPeriod = ensurePeriod(UtilityType.ELECTRICITY, ym, pStatus, allApartments.size(), manager, tech1);
            UtilityBillingPeriod waterPeriod = ensurePeriod(UtilityType.WATER, ym, pStatus, allApartments.size(), manager, tech1);

            for (int aIdx = 0; aIdx < allApartments.size(); aIdx++) {
                Apartment apt = allApartments.get(aIdx);
                // Keep unoccupied A0501 unrecorded at 0 in current month for clean E2E AI scan verification
                boolean keepEmptyForE2e = "A0501".equals(apt.getApartmentCode());

                seedMeterReadingForPeriod(apt, elecPeriod, UtilityType.ELECTRICITY, ym, mIdx, aIdx,
                        keepEmptyForE2e, elecTariff, elecSampleImg, accountant, tech1);
                seedMeterReadingForPeriod(apt, waterPeriod, UtilityType.WATER, ym, mIdx, aIdx,
                        keepEmptyForE2e, waterTariff, waterSampleImg, accountant, tech1);
            }
        }

        ensureMinimumDemoAnomalies(currentYm, UtilityType.ELECTRICITY, elecSampleImg);
        ensureMinimumDemoAnomalies(currentYm, UtilityType.WATER, waterSampleImg);
    }

    private void ensureMinimumDemoAnomalies(YearMonth currentYm, UtilityType type, String sampleImgUrl) {
        List<UtilityMeterReading> periodRows = readingRepository.findByPeriodWithApartment(
                currentYm.getYear(), currentYm.getMonthValue(), type);
        long existingAnomalies = periodRows.stream()
                .filter(r -> r.getStatus() == UtilityReadingStatus.ANOMALY)
                .count();
        if (existingAnomalies >= 6) {
            return;
        }
        boolean isElec = type == UtilityType.ELECTRICITY;
        BigDecimal[] spikes = isElec
                ? new BigDecimal[]{new BigDecimal("540"), new BigDecimal("680"), new BigDecimal("790"), new BigDecimal("920"), new BigDecimal("610"), new BigDecimal("730")}
                : new BigDecimal[]{new BigDecimal("48"), new BigDecimal("58"), new BigDecimal("72"), new BigDecimal("86"), new BigDecimal("54"), new BigDecimal("64")};
        int idx = 0;
        for (UtilityMeterReading r : periodRows) {
            if (existingAnomalies >= 6) break;
            if (r.getStatus() == UtilityReadingStatus.PENDING_CONFIRMATION
                    && r.getNote() != null && r.getNote().startsWith("[DEMO]")) {
                BigDecimal spike = spikes[idx % spikes.length];
                BigDecimal prev = r.getPreviousIndex() != null ? r.getPreviousIndex() : BigDecimal.ZERO;
                BigDecimal curr = prev.add(spike);
                r.setCurrentIndex(curr);
                r.setConsumption(spike);
                r.setStatus(UtilityReadingStatus.ANOMALY);
                r.setAnomalyFlag(true);
                r.setAnomalyReason(String.format("Tiêu thụ tăng đột biến (%s %s so với mức trung bình các kỳ trước)",
                        spike.toPlainString(), isElec ? "kWh" : "m³"));
                r.setAiDetectedIndex(curr);
                r.setAiDetectedUtilityType(type);
                r.setAiConfidence(new BigDecimal("0.9200"));
                r.setAiMethod("DEMO_SEED");
                r.setAiImageQuality("CLEAR");
                if (r.getMeterImageUrl() == null) {
                    r.setMeterImageUrl(sampleImgUrl);
                }
                r.setNote("[DEMO] Cần kiểm tra rò rỉ hoặc thiết bị công suất cao trước khi xác nhận");
                readingRepository.save(r);
                existingAnomalies++;
                idx++;
            }
        }
    }

    private UtilityTariff ensureTariff(
            String code,
            String name,
            UtilityType utilityType,
            TariffPricingMethod method,
            BigDecimal fixedPrice,
            BigDecimal vatPercent,
            BigDecimal surchargePercent,
            BigDecimal surchargeFixed,
            LocalDate effFrom,
            List<UtilityTariffTier> tierTemplates,
            User actor
    ) {
        if (tariffRepository.existsByCodeIgnoreCase(code)) {
            return tariffRepository.findAllWithTiersOrderByEffective().stream()
                    .filter(t -> code.equalsIgnoreCase(t.getCode()))
                    .findFirst().orElseThrow();
        }
        UtilityTariff tariff = UtilityTariff.builder()
                .code(code)
                .name(name)
                .utilityType(utilityType)
                .pricingMethod(method)
                .fixedUnitPrice(fixedPrice)
                .vatPercent(vatPercent)
                .surchargePercent(surchargePercent)
                .surchargeFixed(surchargeFixed)
                .effectiveFrom(effFrom)
                .active(true)
                .description("[DEMO] Biểu giá mẫu phục vụ tính toán điện/nước môi trường phát triển.")
                .createdBy(actor)
                .updatedBy(actor)
                .build();
        for (UtilityTariffTier template : tierTemplates) {
            template.setTariff(tariff);
            tariff.getTiers().add(template);
        }
        tariff = tariffRepository.save(tariff);

        tariffHistoryRepository.save(UtilityTariffHistory.builder()
                .tariffId(tariff.getId())
                .tariffCode(tariff.getCode())
                .action("CREATE")
                .snapshotJson("{\"code\":\"" + tariff.getCode() + "\",\"utilityType\":\"" + utilityType.name() + "\"}")
                .changedBy(actor)
                .changedByName(actor.getFullName())
                .note("[DEMO] Khởi tạo biểu giá mẫu mặc định")
                .build());
        return tariff;
    }

    private UtilityTariffTier tierSpec(int order, String label, String min, String max, String price) {
        return UtilityTariffTier.builder()
                .tierOrder(order)
                .label(label)
                .minUnits(new BigDecimal(min))
                .maxUnits(max != null ? new BigDecimal(max) : null)
                .unitPrice(new BigDecimal(price))
                .build();
    }

    private UtilityBillingPeriod ensurePeriod(UtilityType type, YearMonth ym, UtilityPeriodStatus status,
                                              int totalApts, User creator, User assignee) {
        return periodRepository.findByUtilityTypeAndBillingYearAndBillingMonth(type, ym.getYear(), ym.getMonthValue())
                .orElseGet(() -> periodRepository.save(UtilityBillingPeriod.builder()
                        .utilityType(type)
                        .billingYear(ym.getYear())
                        .billingMonth(ym.getMonthValue())
                        .startDate(ym.atDay(1))
                        .endDate(ym.atEndOfMonth())
                        .reminderAt(ym.atDay(Math.max(1, ym.lengthOfMonth() - 3)).atTime(8, 0))
                        .lockAt(ym.atEndOfMonth().atTime(23, 59))
                        .assignedUser(assignee)
                        .status(status)
                        .totalApartments(totalApts)
                        .autoGenerated(false)
                        .note("[DEMO] Kỳ ghi chỉ số " + (type == UtilityType.ELECTRICITY ? "Điện" : "Nước") + " tháng " + ym.getMonthValue() + "/" + ym.getYear())
                        .createdBy(creator)
                        .build()));
    }

    private void seedMeterReadingForPeriod(
            Apartment apt,
            UtilityBillingPeriod period,
            UtilityType type,
            YearMonth ym,
            int mIdx,
            int aIdx,
            boolean keepEmpty,
            UtilityTariff tariff,
            String sampleImgUrl,
            User accountant,
            User tech1
    ) {
        if (readingRepository.findByApartmentIdAndUtilityTypeAndBillingYearAndBillingMonth(
                apt.getId(), type, ym.getYear(), ym.getMonthValue()).isPresent()) {
            return;
        }
        if (keepEmpty) {
            if (mIdx == 2) {
                readingRepository.save(UtilityMeterReading.builder()
                        .apartment(apt)
                        .period(period)
                        .utilityType(type)
                        .billingYear(ym.getYear())
                        .billingMonth(ym.getMonthValue())
                        .previousIndex(BigDecimal.ZERO)
                        .consumption(BigDecimal.ZERO)
                        .status(UtilityReadingStatus.NOT_RECORDED)
                        .assignedTechnician(tech1)
                        .note("[DEMO] Căn hộ trống - chờ kiểm tra đồng hồ")
                        .build());
            }
            return;
        }

        boolean isElec = type == UtilityType.ELECTRICITY;
        boolean emptyStatus = apt.getStatus() != ApartmentStatus.OCCUPIED;
        BigDecimal baseStart = isElec
                ? BigDecimal.valueOf(1000L + aIdx * 25L)
                : BigDecimal.valueOf(60L + aIdx * 3L);
        BigDecimal monthlyStep = emptyStatus
                ? BigDecimal.ZERO
                : (isElec ? BigDecimal.valueOf(125L + ((aIdx * 17L) % 140L)) : BigDecimal.valueOf(10L + (aIdx % 11)));

        BigDecimal prevIdx = baseStart.add(monthlyStep.multiply(BigDecimal.valueOf(mIdx)));
        BigDecimal consumption = monthlyStep;
        BigDecimal currIdx = prevIdx.add(consumption);

        if (mIdx < 2) {
            UtilityDtos.CostCalculationDto calc = tariffService.calculateCost(consumption, tariff);
            readingRepository.save(UtilityMeterReading.builder()
                    .apartment(apt)
                    .period(period)
                    .utilityType(type)
                    .billingYear(ym.getYear())
                    .billingMonth(ym.getMonthValue())
                    .previousIndex(prevIdx)
                    .currentIndex(currIdx)
                    .consumption(consumption)
                    .status(UtilityReadingStatus.BILLED)
                    .meterImageUrl("A1301".equals(apt.getApartmentCode()) ? sampleImgUrl : null)
                    .aiDetectedIndex("A1301".equals(apt.getApartmentCode()) ? currIdx : null)
                    .aiDetectedUtilityType("A1301".equals(apt.getApartmentCode()) ? type : null)
                    .aiConfidence("A1301".equals(apt.getApartmentCode()) ? new BigDecimal("0.9650") : null)
                    .aiMethod("A1301".equals(apt.getApartmentCode()) ? "DEMO_SEED" : null)
                    .aiImageQuality("CLEAR")
                    .recordedBy(tech1)
                    .recordedAt(ym.atDay(26).atTime(10, 0))
                    .confirmedBy(accountant)
                    .confirmedAt(ym.atDay(27).atTime(14, 0))
                    .assignedTechnician(tech1)
                    .tariffId(tariff.getId())
                    .tariffCodeSnapshot(tariff.getCode())
                    .tariffBreakdownJson(calc.getBreakdownJson())
                    .calculatedSubtotal(calc.getSubtotal())
                    .calculatedVatAmount(calc.getVatAmount())
                    .calculatedSurchargeAmount(calc.getSurchargeAmount())
                    .calculatedTotalAmount(calc.getTotalAmount())
                    .billedAt(ym.atDay(28).atTime(9, 0))
                    .note("[DEMO] Dữ liệu chỉ số kỳ trước đã chốt")
                    .build());
            return;
        }

        // Current period (M0): mix of CONFIRMED, PENDING_CONFIRMATION, ANOMALY, NOT_RECORDED
        if (aIdx % 6 == 5) {
            readingRepository.save(UtilityMeterReading.builder()
                    .apartment(apt)
                    .period(period)
                    .utilityType(type)
                    .billingYear(ym.getYear())
                    .billingMonth(ym.getMonthValue())
                    .previousIndex(prevIdx)
                    .consumption(BigDecimal.ZERO)
                    .status(UtilityReadingStatus.NOT_RECORDED)
                    .assignedTechnician(tech1)
                    .note("[DEMO] Chờ kỹ thuật viên ghi nhận")
                    .build());
        } else if (Set.of(3, 7, 11, 15, 19, 23, 27, 31).contains(aIdx)) {
            BigDecimal[] elecSpikes = {new BigDecimal("520"), new BigDecimal("640"), new BigDecimal("780"), new BigDecimal("910")};
            BigDecimal[] waterSpikes = {new BigDecimal("48"), new BigDecimal("56"), new BigDecimal("72"), new BigDecimal("88")};
            BigDecimal spikeConsumption = isElec
                    ? elecSpikes[(aIdx / 4) % elecSpikes.length]
                    : waterSpikes[(aIdx / 4) % waterSpikes.length];
            BigDecimal anomalyCurr = prevIdx.add(spikeConsumption);
            readingRepository.save(UtilityMeterReading.builder()
                    .apartment(apt)
                    .period(period)
                    .utilityType(type)
                    .billingYear(ym.getYear())
                    .billingMonth(ym.getMonthValue())
                    .previousIndex(prevIdx)
                    .currentIndex(anomalyCurr)
                    .consumption(spikeConsumption)
                    .status(UtilityReadingStatus.ANOMALY)
                    .meterImageUrl(sampleImgUrl)
                    .aiDetectedIndex(anomalyCurr)
                    .aiDetectedUtilityType(type)
                    .aiConfidence(new BigDecimal("0.9100"))
                    .aiMethod("DEMO_SEED")
                    .aiImageQuality("CLEAR")
                    .anomalyFlag(true)
                    .anomalyReason("Tiêu thụ tăng cao bất thường so với trung bình các kỳ trước ("
                            + spikeConsumption.toPlainString() + (isElec ? " kWh" : " m³") + ")")
                    .recordedBy(tech1)
                    .recordedAt(LocalDateTime.now().minusDays(1))
                    .assignedTechnician(tech1)
                    .note("[DEMO] Cần kiểm tra rò rỉ trước khi xác nhận")
                    .build());
        } else if (aIdx % 3 == 1 || "A1301".equals(apt.getApartmentCode())) {
            readingRepository.save(UtilityMeterReading.builder()
                    .apartment(apt)
                    .period(period)
                    .utilityType(type)
                    .billingYear(ym.getYear())
                    .billingMonth(ym.getMonthValue())
                    .previousIndex(prevIdx)
                    .currentIndex(currIdx)
                    .consumption(consumption)
                    .status(UtilityReadingStatus.PENDING_CONFIRMATION)
                    .meterImageUrl(sampleImgUrl)
                    .aiDetectedIndex(currIdx)
                    .aiDetectedUtilityType(type)
                    .aiConfidence(new BigDecimal("0.9500"))
                    .aiMethod("DEMO_SEED")
                    .aiImageQuality("CLEAR")
                    .recordedBy(tech1)
                    .recordedAt(LocalDateTime.now().minusHours(6))
                    .assignedTechnician(tech1)
                    .note("[DEMO] Đã ghi nhận chờ kế toán xác nhận")
                    .build());
        } else {
            UtilityDtos.CostCalculationDto calc = tariffService.calculateCost(consumption, tariff);
            readingRepository.save(UtilityMeterReading.builder()
                    .apartment(apt)
                    .period(period)
                    .utilityType(type)
                    .billingYear(ym.getYear())
                    .billingMonth(ym.getMonthValue())
                    .previousIndex(prevIdx)
                    .currentIndex(currIdx)
                    .consumption(consumption)
                    .status(UtilityReadingStatus.CONFIRMED)
                    .meterImageUrl(sampleImgUrl)
                    .recordedBy(tech1)
                    .recordedAt(LocalDateTime.now().minusDays(1))
                    .confirmedBy(accountant)
                    .confirmedAt(LocalDateTime.now().minusHours(2))
                    .assignedTechnician(tech1)
                    .tariffId(tariff.getId())
                    .tariffCodeSnapshot(tariff.getCode())
                    .tariffBreakdownJson(calc.getBreakdownJson())
                    .calculatedSubtotal(calc.getSubtotal())
                    .calculatedVatAmount(calc.getVatAmount())
                    .calculatedSurchargeAmount(calc.getSurchargeAmount())
                    .calculatedTotalAmount(calc.getTotalAmount())
                    .note("[DEMO] Đã xác nhận chờ lập hóa đơn")
                    .build());
        }
    }

    private void seedDemoComplaintAttachments(User manager, User tech1, User tech2) {
        if (attachmentRepository.count() > 0) {
            return;
        }
        String waterImg = fileStorageService.ensurePublicDemoImage("demo-complaint-water.png",
                createComplaintSamplePng("DEMO: Van khoa nuoc A1301", new Color(14, 116, 144)));
        String elvImg = fileStorageService.ensurePublicDemoImage("demo-complaint-elevator.png",
                createComplaintSamplePng("DEMO: Thang may so 2 - T8", new Color(217, 119, 6)));
        String beforeImg = fileStorageService.ensurePublicDemoImage("demo-complaint-before.png",
                createComplaintSamplePng("DEMO: Truoc sua chua", new Color(180, 83, 9)));
        String afterImg = fileStorageService.ensurePublicDemoImage("demo-complaint-after.png",
                createComplaintSamplePng("DEMO: Sau nghiem thu", new Color(22, 163, 74)));

        attachIfComplaintExists("PA-2026-001", manager, AttachmentStage.REPORT, waterImg, "demo-complaint-water.png");
        attachIfComplaintExists("PA-2026-002", manager, AttachmentStage.REPORT, elvImg, "demo-complaint-elevator.png");
        attachIfComplaintExists("PA-2026-007", tech1, AttachmentStage.BEFORE_FIX, beforeImg, "demo-complaint-before.png");
        attachIfComplaintExists("PA-2026-012", tech1, AttachmentStage.BEFORE_FIX, beforeImg, "demo-complaint-before.png");
        attachIfComplaintExists("PA-2026-012", tech1, AttachmentStage.AFTER_FIX, afterImg, "demo-complaint-after.png");
        attachIfComplaintExists("PA-2026-013", tech2, AttachmentStage.AFTER_FIX, afterImg, "demo-complaint-after.png");
    }

    private void attachIfComplaintExists(String code, User uploader, AttachmentStage stage, String url, String fileName) {
        complaintRepository.searchComplaints(code, null, null, null, null, null, org.springframework.data.domain.PageRequest.of(0, 5))
                .getContent()
                .stream()
                .filter(c -> code.equalsIgnoreCase(c.getCode()))
                .findFirst()
                .ifPresent(complaint -> attachmentRepository.save(ComplaintAttachment.builder()
                        .complaint(complaint)
                        .uploadedBy(uploader)
                        .attachmentStage(stage)
                        .fileUrl(url)
                        .fileName(fileName)
                        .fileType("image/png")
                        .fileSize(2048L)
                        .build()));
    }

    private byte[] createDemoPdfBytes(String heading, String bodyText) {
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Document document = new Document(PageSize.A4, 48, 48, 48, 48);
            PdfWriter.getInstance(document, baos);
            document.open();
            Font titleFont = new Font(Font.HELVETICA, 14, Font.BOLD);
            Font bodyFont = new Font(Font.HELVETICA, 11, Font.NORMAL);
            document.add(new Paragraph(heading, titleFont));
            document.add(new Paragraph(" "));
            document.add(new Paragraph(bodyText, bodyFont));
            document.close();
            return baos.toByteArray();
        } catch (Exception ex) {
            throw new IllegalStateException("Cannot build demo PDF bytes", ex);
        }
    }

    private byte[] createMeterSamplePng(String header, String digits) {
        BufferedImage img = new BufferedImage(360, 180, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(new Color(241, 245, 249));
        g.fillRect(0, 0, 360, 180);
        g.setColor(new Color(15, 23, 42));
        g.fillRoundRect(25, 45, 310, 95, 14, 14);
        g.setColor(new Color(14, 165, 233));
        g.drawString("HOMEHUB DEMO METER · " + header, 28, 32);
        g.setColor(new Color(74, 222, 128));
        g.setFont(new java.awt.Font("Monospaced", java.awt.Font.BOLD, 34));
        g.drawString(digits, 85, 105);
        g.dispose();
        return encodePng(img);
    }

    private byte[] createComplaintSamplePng(String title, Color accent) {
        BufferedImage img = new BufferedImage(360, 200, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(new Color(248, 250, 252));
        g.fillRect(0, 0, 360, 200);
        g.setColor(accent);
        g.fillRect(0, 0, 360, 44);
        g.setColor(Color.WHITE);
        g.setFont(new java.awt.Font("SansSerif", java.awt.Font.BOLD, 14));
        g.drawString("HOMEHUB BUILDINGCARE", 18, 27);
        g.setColor(new Color(30, 41, 59));
        g.drawString(title, 20, 105);
        g.setColor(new Color(100, 116, 139));
        g.setFont(new java.awt.Font("SansSerif", java.awt.Font.PLAIN, 12));
        g.drawString("Anh minh hoa du lieu nghiep vu DEMO", 20, 135);
        g.dispose();
        return encodePng(img);
    }

    private byte[] encodePng(BufferedImage img) {
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            ImageIO.write(img, "png", baos);
            return baos.toByteArray();
        } catch (Exception ex) {
            throw new IllegalStateException("Cannot encode demo PNG", ex);
        }
    }

    private void seedDemoInspections(Building buildingA, User manager, User tech1, User tech2) {
        if (inspectionRequestRepository.count() > 0) {
            return;
        }
        Floor floor2 = floorRepository.findByBuildingIdOrderByFloorNumberAsc(buildingA.getId())
                .stream().filter(f -> f.getFloorNumber() == 2).findFirst().orElse(null);
        Floor floor3 = floorRepository.findByBuildingIdOrderByFloorNumberAsc(buildingA.getId())
                .stream().filter(f -> f.getFloorNumber() == 3).findFirst().orElse(null);
        List<BuildingAsset> allAssets = assetRepository.findAllWithBuildingOrderByCode();
        BuildingAsset gen = allAssets.stream().filter(a -> "GEN-B01".equals(a.getCode())).findFirst().orElse(null);
        BuildingAsset hvac = allAssets.stream().filter(a -> "HVAC-ROOF-01".equals(a.getCode())).findFirst().orElse(null);
        BuildingAsset pump = allAssets.stream().filter(a -> "PUMP-B01".equals(a.getCode())).findFirst().orElse(null);
        BuildingAsset elv = allAssets.stream().filter(a -> "ELV-A01".equals(a.getCode())).findFirst().orElse(null);

        String sampleUrl = fileStorageService.ensurePublicDemoImage(
                "demo-inspection-evidence.png",
                createComplaintSamplePng("Nghiem thu ky thuat DEMO", new Color(14, 116, 144))
        );

        // 1. Lighting repair on Floor 2 Commercial -> PENDING_APPROVAL
        InspectionRequest req1 = inspectionRequestRepository.save(InspectionRequest.builder()
                .requestCode("INSP-202612-1001")
                .title("Sửa chữa hệ thống đèn chiếu sáng hành lang Tầng 2")
                .workType(InspectionWorkType.LIGHTING_REPAIR)
                .floor(floor2)
                .locationDetail("Tầng 2 - Khu mua sắm thương mại (Hành lang Đông)")
                .assignedTechnician(tech1)
                .workCompletedAt(LocalDateTime.now().minusHours(5))
                .requestedAt(LocalDateTime.now().minusHours(4))
                .executionSummary("Đã thay thế 6 bộ driver LED và cân chỉnh lại công tắc line B2.")
                .evidenceImagesJson("[\"" + sampleUrl + "\"]")
                .status(InspectionStatus.PENDING_APPROVAL)
                .reworkRound(1)
                .createdBy(tech1)
                .build());
        seedChecklistAndAiForDemo(req1, tech1, manager, sampleUrl, false, "PASS");

        // 2. Electrical maintenance -> NEEDS_REWORK
        InspectionRequest req2 = inspectionRequestRepository.save(InspectionRequest.builder()
                .requestCode("INSP-202612-1002")
                .title("Bảo trì tủ điện và máy phát điện dự phòng 450kVA")
                .workType(InspectionWorkType.ELECTRICAL_MAINTENANCE)
                .asset(gen)
                .locationDetail("Phòng máy phát điện Tầng hầm B1")
                .assignedTechnician(tech2)
                .inspector(manager)
                .workCompletedAt(LocalDateTime.now().minusDays(1))
                .requestedAt(LocalDateTime.now().minusHours(20))
                .executionSummary("Đã kiểm tra điện áp 3 pha, vệ sinh thanh cái và thử tải không tải 15 phút.")
                .evidenceImagesJson("[\"" + sampleUrl + "\"]")
                .status(InspectionStatus.NEEDS_REWORK)
                .reworkRound(2)
                .reworkReason("Đầu cos pha C còn dấu hiệu lỏng nhẹ, cần siết lại lực và bổ sung ảnh chụp nhiệt.")
                .createdBy(tech2)
                .build());
        seedChecklistAndAiForDemo(req2, tech2, manager, sampleUrl, true, "NEEDS_REWORK");

        // 3. Ventilation repair on Floor 3 Commercial -> INSPECTION_IN_PROGRESS
        InspectionRequest req3 = inspectionRequestRepository.save(InspectionRequest.builder()
                .requestCode("INSP-202612-1003")
                .title("Sửa chữa thiết bị thông gió & quạt tăng áp Tầng 3")
                .workType(InspectionWorkType.VENTILATION_REPAIR)
                .asset(hvac)
                .floor(floor3)
                .locationDetail("Tầng 3 - Khu thương mại & phòng kỹ thuật")
                .assignedTechnician(tech1)
                .workCompletedAt(LocalDateTime.now().minusHours(2))
                .requestedAt(LocalDateTime.now().minusHours(1))
                .executionSummary("Đã thay dây curoa và căn chỉnh lại độ căng puly quạt tăng áp.")
                .evidenceImagesJson("[]")
                .status(InspectionStatus.INSPECTION_IN_PROGRESS)
                .reworkRound(1)
                .createdBy(tech1)
                .build());
        inspectionChecklistRepository.save(InspectionChecklistItem.builder()
                .inspectionRequest(req3).itemOrder(1)
                .criteriaName("Kiểm tra lưu lượng gió và độ ồn vận hành")
                .requirementDescription("Quạt chạy êm, không rung lắc hay tiếng ồn bất thường")
                .mandatory(true).result(ChecklistItemResult.PASS).note("Độ ồn đạt 58dB").aiGenerated(true).build());
        inspectionChecklistRepository.save(InspectionChecklistItem.builder()
                .inspectionRequest(req3).itemOrder(2)
                .criteriaName("Kiểm tra an toàn điện và tủ điều khiển")
                .requirementDescription("Rơ-le bảo vệ và dây tín hiệu đấu nối chắc chắn")
                .mandatory(true).result(ChecklistItemResult.PENDING).aiGenerated(true).build());
        inspectionHistoryRepository.save(InspectionHistory.builder()
                .inspectionRequest(req3).roundNumber(1).action("CREATE_REQUEST")
                .toStatus(InspectionStatus.INSPECTION_IN_PROGRESS).actor(tech1)
                .note("Tạo yêu cầu nghiệm thu sửa chữa thông gió Tầng 3").build());

        // 4. Plumbing maintenance -> APPROVED
        InspectionRequest req4 = inspectionRequestRepository.save(InspectionRequest.builder()
                .requestCode("INSP-202612-1004")
                .title("Bảo trì cụm máy bơm cấp nước tăng áp số 01")
                .workType(InspectionWorkType.PLUMBING_MAINTENANCE)
                .asset(pump)
                .locationDetail("Phòng bơm nước Tầng hầm B1")
                .assignedTechnician(tech2)
                .inspector(manager)
                .workCompletedAt(LocalDateTime.now().minusDays(2))
                .requestedAt(LocalDateTime.now().minusDays(2))
                .executionSummary("Đã thay gioăng mặt bích và hiệu chỉnh rơ-le áp lực 4.2 bar.")
                .evidenceImagesJson("[\"" + sampleUrl + "\"]")
                .status(InspectionStatus.APPROVED)
                .reworkRound(1)
                .createdBy(tech2)
                .build());
        seedChecklistAndAiForDemo(req4, tech2, manager, sampleUrl, false, "APPROVED");

        // 5. Elevator maintenance -> PENDING_APPROVAL
        InspectionRequest req5 = inspectionRequestRepository.save(InspectionRequest.builder()
                .requestCode("INSP-202612-1005")
                .title("Nghiệm thu bảo dưỡng định kỳ Thang máy khách số 01")
                .workType(InspectionWorkType.ELEVATOR_MAINTENANCE)
                .asset(elv)
                .locationDetail("Sảnh thang máy Tòa A")
                .assignedTechnician(tech1)
                .workCompletedAt(LocalDateTime.now().minusHours(6))
                .requestedAt(LocalDateTime.now().minusHours(5))
                .executionSummary("Đã hiệu chỉnh phanh tầng, bôi trơn ray dẫn hướng và test chuông cứu hộ.")
                .evidenceImagesJson("[\"" + sampleUrl + "\"]")
                .status(InspectionStatus.PENDING_APPROVAL)
                .reworkRound(1)
                .createdBy(tech1)
                .build());
        seedChecklistAndAiForDemo(req5, tech1, manager, sampleUrl, false, "PASS");
    }

    private void seedChecklistAndAiForDemo(
            InspectionRequest req,
            User tech,
            User manager,
            String sampleUrl,
            boolean hasFailItem,
            String recordDecision) {
        inspectionChecklistRepository.save(InspectionChecklistItem.builder()
                .inspectionRequest(req).itemOrder(1)
                .criteriaName("Kiểm tra vận hành ổn định sau sửa chữa")
                .requirementDescription("Thiết bị/hệ thống hoạt động đúng thông số thiết kế")
                .mandatory(true).result(ChecklistItemResult.PASS)
                .note("Đã đo kiểm thực tế đạt chuẩn").evidenceImageUrl(sampleUrl).aiGenerated(true).build());
        inspectionChecklistRepository.save(InspectionChecklistItem.builder()
                .inspectionRequest(req).itemOrder(2)
                .criteriaName("Kiểm tra kết nối điện và an toàn kỹ thuật")
                .requirementDescription("Đầu nối chắc chắn, không phát nhiệt hay rò rỉ")
                .mandatory(true)
                .result(hasFailItem ? ChecklistItemResult.FAIL : ChecklistItemResult.PASS)
                .note(hasFailItem ? "Phát hiện đầu cos pha C lỏng nhẹ" : "Tiếp xúc tốt, an toàn")
                .remediationSuggestion("Siết lại lực đầu cos và kiểm tra bằng camera nhiệt")
                .aiGenerated(true).build());
        inspectionChecklistRepository.save(InspectionChecklistItem.builder()
                .inspectionRequest(req).itemOrder(3)
                .criteriaName("Kiểm tra vệ sinh và bàn giao khu vực")
                .requirementDescription("Thu dọn sạch sẽ vật tư thừa sau thi công")
                .mandatory(true).result(ChecklistItemResult.PASS)
                .note("Khu vực sạch sẽ").aiGenerated(true).build());

        InspectionSuggestedDecision suggested = hasFailItem
                ? InspectionSuggestedDecision.NEEDS_REWORK
                : InspectionSuggestedDecision.PASS;
        InspectionRiskLevel risk = hasFailItem ? InspectionRiskLevel.HIGH : InspectionRiskLevel.LOW;

        inspectionAiAnalysisRepository.save(InspectionAiAnalysis.builder()
                .inspectionRequest(req)
                .roundNumber(req.getReworkRound())
                .overallAssessment(hasFailItem
                        ? "Phát hiện 1 hạng mục không đạt về kết nối điện pha C và thiếu ảnh chụp minh chứng lỗi."
                        : "Toàn bộ 3/3 hạng mục kiểm tra đều đạt yêu cầu kỹ thuật, đủ minh chứng.")
                .completionPercentage(100)
                .passedItemsJson("[\"Kiểm tra vận hành ổn định sau sửa chữa\",\"Kiểm tra vệ sinh và bàn giao khu vực\"]")
                .failedItemsJson(hasFailItem ? "[\"Kiểm tra kết nối điện và an toàn kỹ thuật\"]" : "[]")
                .missingEvidenceJson(hasFailItem ? "[\"Hạng mục không đạt chưa có ảnh chụp nhiệt\"]" : "[]")
                .riskLevel(risk)
                .issuesJson(hasFailItem ? "[\"Đầu cos pha C lỏng nhẹ có nguy cơ phát nhiệt\"]" : "[]")
                .recommendationsJson(hasFailItem
                        ? "[\"Siết lại lực đầu cos pha C và chụp ảnh xác nhận lại\"]"
                        : "[\"Đủ điều kiện trình Manager phê duyệt nghiệm thu\"]")
                .suggestedDecision(suggested)
                .summary(hasFailItem
                        ? "Cần khắc phục đầu cos pha C trước khi nghiệm thu."
                        : "Hoàn thành 100% tiêu chí đạt yêu cầu.")
                .aiGenerated(false)
                .modelName("DEMO_SEED")
                .build());

        acceptanceRecordRepository.save(AcceptanceRecord.builder()
                .inspectionRequest(req)
                .recordCode("BB-" + req.getRequestCode() + "-R" + req.getReworkRound())
                .roundNumber(req.getReworkRound())
                .title("Biên bản nghiệm thu: " + req.getTitle())
                .content("Mã yêu cầu: " + req.getRequestCode() + "\nCông việc: " + req.getTitle()
                        + "\nNội dung thực hiện: " + req.getExecutionSummary())
                .aiOverallComment(hasFailItem ? "Cần khắc phục đầu cos pha C." : "Đạt 100% tiêu chí nghiệm thu.")
                .aiRecommendations(hasFailItem ? "Siết lại đầu cos và kiểm tra lại." : "Đề xuất phê duyệt.")
                .aiSuggestedDecision(suggested)
                .decision("APPROVED".equals(recordDecision) ? "APPROVED"
                        : ("NEEDS_REWORK".equals(recordDecision) ? "NEEDS_REWORK" : "DRAFT"))
                .preparedBy(tech)
                .approvedBy("APPROVED".equals(recordDecision) ? manager : null)
                .approvedAt("APPROVED".equals(recordDecision) ? LocalDateTime.now().minusDays(1) : null)
                .build());

        inspectionHistoryRepository.save(InspectionHistory.builder()
                .inspectionRequest(req).roundNumber(req.getReworkRound()).action("CREATE_REQUEST")
                .toStatus(req.getStatus()).actor(tech)
                .note("Khởi tạo hồ sơ kiểm tra & nghiệm thu").build());
    }

    private void seedDemoTechnicianWorkforce(User tech1, User tech2) {
        TechnicianTeam elecTeam = ensureTeam("TEAM-ELEC", "Nhóm Kỹ thuật Điện", TechnicianSpecialty.ELECTRICAL,
                "Phụ trách hệ thống điện trung/hạ thế, chiếu sáng và máy phát dự phòng", tech1);
        TechnicianTeam plumbTeam = ensureTeam("TEAM-PLUMB", "Nhóm Kỹ thuật Nước", TechnicianSpecialty.PLUMBING,
                "Phụ trách cấp thoát nước, trạm bơm tăng áp và xử lý rò rỉ", tech2);
        TechnicianTeam hvacTeam = ensureTeam("TEAM-HVAC", "Nhóm Điều hòa & Thông gió", TechnicianSpecialty.HVAC,
                "Phụ trách Chiller, AHU, FCU và quạt thông gió tòa nhà", null);
        TechnicianTeam equipTeam = ensureTeam("TEAM-EQUIP", "Nhóm Thiết bị & Bảo trì", TechnicianSpecialty.EQUIPMENT,
                "Phụ trách thang máy, PCCC và bảo trì cơ điện tổng hợp", null);

        Role techRole = roleRepository.findByCode(RoleCode.TECHNICIAN).orElse(null);
        if (techRole == null) return;

        ensureTechProfile(tech1, "TECH-001", TechnicianSpecialty.ELECTRICAL, elecTeam,
                "Điện công nghiệp,Chiếu sáng LED,Máy phát điện,An toàn điện",
                TechnicianWorkStatus.AVAILABLE, TechnicianShift.MORNING, 5);
        ensureTechProfile(tech2, "TECH-002", TechnicianSpecialty.PLUMBING, plumbTeam,
                "Cấp thoát nước,Máy bơm tăng áp,Xử lý rò rỉ",
                TechnicianWorkStatus.AVAILABLE, TechnicianShift.FULL_DAY, 5);

        record TechSpec(String username, String fullName, String email, String phone, String code,
                        TechnicianSpecialty specialty, TechnicianTeam team, String skills,
                        TechnicianWorkStatus status, TechnicianShift shift) {}

        List<TechSpec> extras = List.of(
                new TechSpec("tech3", "Nguyễn Văn Hùng", "tech3@buildingcare.vn", "0901000013", "TECH-003",
                        TechnicianSpecialty.HVAC, hvacTeam, "Điều hòa trung tâm,AHU/FCU,Thông gió", TechnicianWorkStatus.AVAILABLE, TechnicianShift.MORNING),
                new TechSpec("tech4", "Trần Quốc Bảo", "tech4@buildingcare.vn", "0901000014", "TECH-004",
                        TechnicianSpecialty.HVAC, hvacTeam, "Chiller,Cooling Tower,Điện lạnh", TechnicianWorkStatus.AVAILABLE, TechnicianShift.AFTERNOON),
                new TechSpec("tech5", "Lê Minh Tuấn", "tech5@buildingcare.vn", "0901000015", "TECH-005",
                        TechnicianSpecialty.EQUIPMENT, equipTeam, "Thang máy,PCCC,Kiểm định an toàn", TechnicianWorkStatus.AVAILABLE, TechnicianShift.FULL_DAY),
                new TechSpec("tech6", "Phạm Đức Thắng", "tech6@buildingcare.vn", "0901000016", "TECH-006",
                        TechnicianSpecialty.ELECTRICAL, elecTeam, "Tủ điện,UPS,Chiếu sáng,Điện nhẹ", TechnicianWorkStatus.BUSY, TechnicianShift.AFTERNOON),
                new TechSpec("tech7", "Vũ Hoàng Nam", "tech7@buildingcare.vn", "0901000017", "TECH-007",
                        TechnicianSpecialty.PLUMBING, plumbTeam, "Ống nước trục đứng,Van áp lực,Bơm chìm", TechnicianWorkStatus.AVAILABLE, TechnicianShift.NIGHT),
                new TechSpec("tech8", "Đặng Công Minh", "tech8@buildingcare.vn", "0901000018", "TECH-008",
                        TechnicianSpecialty.GENERAL_MAINTENANCE, equipTeam, "Bảo trì tổng hợp,Cơ khí,Sơn sửa", TechnicianWorkStatus.AVAILABLE, TechnicianShift.FULL_DAY),
                new TechSpec("tech9", "Bùi Quang Hải", "tech9@buildingcare.vn", "0901000019", "TECH-009",
                        TechnicianSpecialty.EQUIPMENT, equipTeam, "PCCC,Bơm chữa cháy,Cảm biến khói", TechnicianWorkStatus.ON_LEAVE, TechnicianShift.MORNING),
                new TechSpec("tech10", "Ngô Thành Đạt", "tech10@buildingcare.vn", "0901000020", "TECH-010",
                        TechnicianSpecialty.GENERAL_MAINTENANCE, elecTeam, "Điện dân dụng,Nước,Bảo trì căn hộ", TechnicianWorkStatus.SUSPENDED, TechnicianShift.AFTERNOON)
        );

        for (TechSpec s : extras) {
            User u = userRepository.findByUsernameWithRoles(s.username())
                    .or(() -> userRepository.findByEmailWithRoles(s.email()))
                    .orElseGet(() -> {
                        User created = User.builder()
                                .username(s.username())
                                .passwordHash(passwordEncoder.encode("1"))
                                .fullName(s.fullName())
                                .email(s.email())
                                .phone(s.phone())
                                .status(UserStatus.ACTIVE)
                                .build();
                        created.getUserRoles().add(UserRole.builder().user(created).role(techRole).build());
                        return userRepository.save(created);
                    });
            ensureTechProfile(u, s.code(), s.specialty(), s.team(), s.skills(), s.status(), s.shift(), 5);
        }
    }

    private TechnicianTeam ensureTeam(String code, String name, TechnicianSpecialty specialty, String desc, User lead) {
        return technicianTeamRepository.findByCode(code).orElseGet(() -> technicianTeamRepository.save(
                TechnicianTeam.builder()
                        .code(code)
                        .name(name)
                        .specialty(specialty)
                        .description(desc)
                        .leadTechnician(lead)
                        .active(true)
                        .build()));
    }

    private void ensureTechProfile(User user, String empCode, TechnicianSpecialty specialty,
                                   TechnicianTeam team, String skillsCsv,
                                   TechnicianWorkStatus status, TechnicianShift shift, int maxTasks) {
        if (technicianProfileRepository.findByUserId(user.getId()).isPresent()
                || technicianProfileRepository.existsByEmployeeCode(empCode)) {
            return;
        }
        technicianProfileRepository.save(TechnicianProfile.builder()
                .user(user)
                .employeeCode(empCode)
                .primarySpecialty(specialty)
                .team(team)
                .skillsCsv(skillsCsv)
                .workStatus(status)
                .shift(shift)
                .maxConcurrentTasks(maxTasks)
                .build());
    }
}
