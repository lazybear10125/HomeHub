package com.buildingcare.config;

import com.buildingcare.entity.*;
import com.buildingcare.entity.enums.*;
import com.buildingcare.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.env.Environment;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Arrays;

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
    private final PasswordEncoder passwordEncoder;
    private final ObjectProvider<DemoDataSeeder> demoDataSeederProvider;
    private final Environment environment;

    @Value("${app.seed.enabled:false}")
    private boolean seedEnabled;

    @Value("${app.seed.default-password:}")
    private String seedDefaultPassword;

    @Value("${app.bootstrap-admin.username:}")
    private String bootstrapAdminUsername;

    @Value("${app.bootstrap-admin.password:}")
    private String bootstrapAdminPassword;

    @Value("${app.bootstrap-admin.email:admin@buildingcare.local}")
    private String bootstrapAdminEmail;

    @Override
    @Transactional
    public void run(String... args) {
        seedReferenceData();
        bootstrapAdminIfConfigured();
        boolean isProd = Arrays.stream(environment.getActiveProfiles())
                .anyMatch(p -> "prod".equalsIgnoreCase(p) || "production".equalsIgnoreCase(p));
        if (isProd) {
            log.info("Skipping demo seed data because production profile is active.");
            return;
        }
        if (seedEnabled && seedDefaultPassword != null && !seedDefaultPassword.isBlank()) {
            DemoDataSeeder seeder = demoDataSeederProvider.getIfAvailable();
            if (seeder != null) {
                seeder.seedIfNeeded(seedDefaultPassword);
            }
        }
    }

    private void bootstrapAdminIfConfigured() {
        if (bootstrapAdminUsername == null || bootstrapAdminUsername.isBlank()
                || bootstrapAdminPassword == null || bootstrapAdminPassword.isBlank()) {
            return;
        }
        String username = bootstrapAdminUsername.trim();
        if (userRepository.findByUsernameWithRoles(username).isPresent()) {
            return;
        }
        Role adminRole = roleRepository.findByCode(RoleCode.ADMIN)
                .orElseThrow(() -> new IllegalStateException("ADMIN role missing"));
        User admin = User.builder()
                .username(username)
                .passwordHash(passwordEncoder.encode(bootstrapAdminPassword))
                .fullName("Quản trị viên hệ thống")
                .email(bootstrapAdminEmail != null && !bootstrapAdminEmail.isBlank()
                        ? bootstrapAdminEmail.trim().toLowerCase()
                        : null)
                .status(UserStatus.ACTIVE)
                .build();
        admin.getUserRoles().add(UserRole.builder().user(admin).role(adminRole).build());
        userRepository.save(admin);
        log.info("Bootstrapped initial ADMIN account '{}' from environment variables.", username);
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

        ensureSetting("BUILDING_NAME", "BuildingCare Residence — Tòa A", "Tên tòa nhà hiển thị trên hệ thống");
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
