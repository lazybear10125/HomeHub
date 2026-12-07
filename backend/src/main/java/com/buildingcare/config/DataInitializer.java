package com.buildingcare.config;

import com.buildingcare.entity.*;
import com.buildingcare.entity.enums.*;
import com.buildingcare.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

@Slf4j
@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private final RoleRepository roleRepository;
    private final UserRepository userRepository;
    private final ComplaintCategoryRepository categoryRepository;
    private final FeeTypeRepository feeTypeRepository;
    private final SystemSettingRepository settingRepository;
    private final PaymentAccountRepository paymentAccountRepository;
    private final FloorRepository floorRepository;
    private final ApartmentRepository apartmentRepository;
    private final ResidentRepository residentRepository;
    private final ApartmentResidentRepository apartmentResidentRepository;
    private final VehicleRepository vehicleRepository;
    private final ComplaintRepository complaintRepository;
    private final ComplaintStatusHistoryRepository statusHistoryRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.seed.enabled:false}")
    private boolean seedEnabled;

    @Value("${app.seed.default-password:}")
    private String seedDefaultPassword;

    @Override
    @Transactional
    public void run(String... args) {
        seedReferenceData();
        if (seedEnabled && seedDefaultPassword != null && !seedDefaultPassword.isBlank()) {
            seedDemoData();
        }
    }

    public void seedReferenceData() {
        ensureRole(RoleCode.ADMIN, "Quản trị hệ thống", "Toàn quyền quản trị tài khoản, vai trò, cấu hình và nhật ký");
        ensureRole(RoleCode.MANAGER, "Ban quản lý", "Quản lý tầng, căn hộ, cư dân, phương tiện, phản ánh và thông báo");
        ensureRole(RoleCode.ACCOUNTANT, "Kế toán", "Quản lý biểu phí, hóa đơn, thanh toán, công nợ và báo cáo tài chính");
        ensureRole(RoleCode.TECHNICIAN, "Nhân viên kỹ thuật", "Tiếp nhận và xử lý sự cố, phản ánh được phân công");
        ensureRole(RoleCode.RESIDENT, "Cư dân", "Xem căn hộ, hóa đơn, thanh toán, phản ánh và thông báo cá nhân");

        ensureCategory("TECHNICAL", "Kỹ thuật", "Sự cố thang máy, cửa, thiết bị tòa nhà, kết cấu căn hộ");
        ensureCategory("CLEANING", "Vệ sinh", "Vệ sinh hành lang, khu vực chung, thu gom rác thải");
        ensureCategory("SECURITY", "An ninh", "Camera, thẻ từ, kiểm soát ra vào, trật tự khu vực chung");
        ensureCategory("ENVIRONMENT", "Môi trường", "Tiếng ồn, mùi hôi, cây xanh, côn trùng");
        ensureCategory("UTILITIES", "Điện nước", "Mất điện, rò rỉ nước, chiếu sáng, cấp thoát nước");
        ensureCategory("OTHER", "Dịch vụ khác", "Các yêu cầu và phản ánh dịch vụ khác");

        ensureFee("MANAGEMENT_FEE", "Phí quản lý chung cư", "m2", CalculationMethod.PER_SQM, "12000.00", FeeCategory.MANAGEMENT);
        ensureFee("MOTORBIKE_PARKING", "Phí gửi xe máy", "xe/tháng", CalculationMethod.PER_VEHICLE, "120000.00", FeeCategory.MOTORBIKE_PARKING);
        ensureFee("CAR_PARKING", "Phí gửi ô tô", "xe/tháng", CalculationMethod.PER_VEHICLE, "1200000.00", FeeCategory.CAR_PARKING);
        ensureFee("ELECTRICITY", "Phí điện sinh hoạt", "kWh", CalculationMethod.USAGE, "3000.00", FeeCategory.ELECTRICITY);
        ensureFee("WATER", "Phí nước sinh hoạt", "m3", CalculationMethod.USAGE, "18000.00", FeeCategory.WATER);
        ensureFee("CLEANING_SERVICE", "Phí vệ sinh công cộng", "căn hộ/tháng", CalculationMethod.FIXED, "50000.00", FeeCategory.OTHER);

        ensureSetting("BUILDING_NAME", "BuildingCare Residence", "Tên tòa nhà hiển thị trên hệ thống");
        ensureSetting("BUILDING_ADDRESS", "128 Nguyễn Văn Cừ, Quận Long Biên, Hà Nội", "Địa chỉ tòa nhà");
        ensureSetting("ALLOW_PARTIAL_PAYMENT", "true", "Cho phép thanh toán một phần hóa đơn");
        ensureSetting("INVOICE_DUE_DAYS", "15", "Số ngày hạn thanh toán mặc định kể từ ngày lập hóa đơn");
        ensureSetting("MAX_UPLOAD_SIZE_MB", "5", "Dung lượng tối đa của mỗi tệp đính kèm (MB)");

        if (paymentAccountRepository.count() == 0) {
            paymentAccountRepository.save(PaymentAccount.builder()
                    .bankName("Vietcombank")
                    .bankCode("VCB")
                    .accountNumber("1029384756")
                    .accountHolder("BAN QUAN LY BUILDINGCARE")
                    .qrTemplateUrl("https://img.vietqr.io/image/VCB-1029384756-compact2.png")
                    .active(true)
                    .build());
        }
    }

    private void seedDemoData() {
        if (userRepository.count() > 0) {
            return;
        }
        log.info("Seeding demo BuildingCare dataset...");

        User admin = createUser("admin", "Nguyễn Quản Trị", "admin@buildingcare.vn", "0901000001", Set.of(RoleCode.ADMIN));
        createUser("manager", "Trần Ban Quản Lý", "manager@buildingcare.vn", "0901000002", Set.of(RoleCode.MANAGER));
        createUser("accountant", "Lê Kế Toán", "accountant@buildingcare.vn", "0901000003", Set.of(RoleCode.ACCOUNTANT));
        createUser("tech1", "Phạm Kỹ Thuật", "tech1@buildingcare.vn", "0901000004", Set.of(RoleCode.TECHNICIAN));
        createUser("tech2", "Hoàng Bảo Trì", "tech2@buildingcare.vn", "0901000005", Set.of(RoleCode.TECHNICIAN));
        User resUser1 = createUser("resident1", "Nguyễn Văn An", "resident1@buildingcare.vn", "0902000001", Set.of(RoleCode.RESIDENT));
        User resUser2 = createUser("resident2", "Trần Thị Bình", "resident2@buildingcare.vn", "0902000002", Set.of(RoleCode.RESIDENT));

        Floor f1 = floorRepository.save(Floor.builder().floorNumber(1).name("Tầng 1").description("Tầng thương mại và căn hộ").build());
        Floor f2 = floorRepository.save(Floor.builder().floorNumber(2).name("Tầng 2").description("Tầng căn hộ tiêu chuẩn").build());
        Floor f3 = floorRepository.save(Floor.builder().floorNumber(3).name("Tầng 3").description("Tầng căn hộ cao cấp").build());

        Apartment a101 = apartmentRepository.save(Apartment.builder().floor(f1).apartmentCode("A101").area(new BigDecimal("68.50")).roomCount(2).status(ApartmentStatus.OCCUPIED).build());
        Apartment a102 = apartmentRepository.save(Apartment.builder().floor(f1).apartmentCode("A102").area(new BigDecimal("72.00")).roomCount(2).status(ApartmentStatus.EMPTY).build());
        Apartment a201 = apartmentRepository.save(Apartment.builder().floor(f2).apartmentCode("A201").area(new BigDecimal("85.00")).roomCount(3).status(ApartmentStatus.OCCUPIED).build());
        apartmentRepository.save(Apartment.builder().floor(f2).apartmentCode("A202").area(new BigDecimal("75.00")).roomCount(2).status(ApartmentStatus.EMPTY).build());
        apartmentRepository.save(Apartment.builder().floor(f3).apartmentCode("A301").area(new BigDecimal("110.00")).roomCount(3).status(ApartmentStatus.MAINTENANCE).build());

        Resident r1 = residentRepository.save(Resident.builder()
                .user(resUser1).fullName("Nguyễn Văn An").idCardNumber("001090001122")
                .phone("0902000001").email("resident1@buildingcare.vn").gender("Nam").hometown("Hà Nội").build());
        Resident r2 = residentRepository.save(Resident.builder()
                .user(resUser2).fullName("Trần Thị Bình").idCardNumber("001092003344")
                .phone("0902000002").email("resident2@buildingcare.vn").gender("Nữ").hometown("Hải Phòng").build());

        apartmentResidentRepository.save(ApartmentResident.builder()
                .apartment(a101).resident(r1).relationshipType(RelationshipType.OWNER)
                .startDate(LocalDate.now().minusMonths(6)).primaryResident(true).active(true).build());
        apartmentResidentRepository.save(ApartmentResident.builder()
                .apartment(a201).resident(r2).relationshipType(RelationshipType.TENANT)
                .startDate(LocalDate.now().minusMonths(3)).primaryResident(true).active(true).build());

        vehicleRepository.save(Vehicle.builder()
                .apartment(a101).resident(r1).vehicleType(VehicleType.MOTORBIKE)
                .licensePlate("29H1-12345").brand("Honda").model("SH 150i").color("Đen")
                .status(VehicleStatus.ACTIVE).registeredAt(LocalDate.now().minusMonths(5)).build());
        vehicleRepository.save(Vehicle.builder()
                .apartment(a201).resident(r2).vehicleType(VehicleType.CAR)
                .licensePlate("30A-67890").brand("Toyota").model("Camry").color("Trắng")
                .status(VehicleStatus.ACTIVE).registeredAt(LocalDate.now().minusMonths(2)).build());

        ComplaintCategory utilCat = categoryRepository.findByCode("UTILITIES").orElseThrow();
        Complaint c1 = complaintRepository.save(Complaint.builder()
                .code("PA-DEMO-001").apartment(a101).resident(r1).category(utilCat)
                .title("Rò rỉ nước tại van khóa nhà tắm")
                .description("Van nước bồn rửa bị rò rỉ nhẹ từ tối qua, cần kỹ thuật kiểm tra.")
                .locationDetail("Phòng tắm chính căn hộ A101")
                .priority(ComplaintPriority.HIGH)
                .status(ComplaintStatus.PENDING)
                .build());
        statusHistoryRepository.save(ComplaintStatusHistory.builder()
                .complaint(c1).fromStatus(null).toStatus(ComplaintStatus.PENDING)
                .changedBy(resUser1).note("Cư dân gửi phản ánh").build());

        log.info("Demo seed completed (admin/manager/accountant/tech1/tech2/resident1/resident2).");
    }

    private User createUser(String username, String fullName, String email, String phone, Set<RoleCode> roles) {
        User user = User.builder()
                .username(username)
                .passwordHash(passwordEncoder.encode(seedDefaultPassword))
                .fullName(fullName)
                .email(email)
                .phone(phone)
                .status(UserStatus.ACTIVE)
                .build();
        for (RoleCode code : roles) {
            Role role = roleRepository.findByCode(code).orElseThrow();
            user.getUserRoles().add(UserRole.builder().user(user).role(role).build());
        }
        return userRepository.save(user);
    }

    private void ensureRole(RoleCode code, String name, String desc) {
        if (roleRepository.findByCode(code).isEmpty()) {
            roleRepository.save(Role.builder().code(code).name(name).description(desc).build());
        }
    }

    private void ensureCategory(String code, String name, String desc) {
        if (categoryRepository.findByCode(code).isEmpty()) {
            categoryRepository.save(ComplaintCategory.builder().code(code).name(name).description(desc).active(true).build());
        }
    }

    private void ensureFee(String code, String name, String unit, CalculationMethod method, String price, FeeCategory category) {
        if (feeTypeRepository.findByCode(code).isEmpty()) {
            feeTypeRepository.save(FeeType.builder()
                    .code(code).name(name).unit(unit).calculationMethod(method)
                    .defaultUnitPrice(new BigDecimal(price)).category(category).active(true).build());
        }
    }

    private void ensureSetting(String key, String value, String desc) {
        if (settingRepository.findBySettingKey(key).isEmpty()) {
            settingRepository.save(SystemSetting.builder().settingKey(key).settingValue(value).description(desc).build());
        }
    }
}
