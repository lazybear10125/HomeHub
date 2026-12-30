package com.buildingcare.config;

import com.buildingcare.entity.*;
import com.buildingcare.entity.enums.*;
import com.buildingcare.repository.*;
import com.buildingcare.service.BuildingService;
import com.buildingcare.security.JwtService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.*;

/**
 * Idempotent realistic seed dataset for BuildingCare (dev/test environments only).
 * Creates Building A with 12 floors x 5 apartments = 60 structured units (A1301..A1205),
 * multi-role accounts, owners/tenants/members, vehicles, invoices/payments, complaints,
 * announcements, notifications, and residency verification requests.
 */
@Slf4j
@Component
@Profile("!prod & !production & !render")
@RequiredArgsConstructor
public class DemoDataSeeder {

    private final RoleRepository roleRepository;
    private final UserRepository userRepository;
    private final BuildingRepository buildingRepository;
    private final FloorRepository floorRepository;
    private final ApartmentRepository apartmentRepository;
    private final ResidentRepository residentRepository;
    private final ApartmentOwnerRepository apartmentOwnerRepository;
    private final ApartmentResidentRepository apartmentResidentRepository;
    private final ResidencyRequestRepository residencyRequestRepository;
    private final ResidencyRelationshipLogRepository logRepository;
    private final ResidentInvitationRepository invitationRepository;
    private final VehicleRepository vehicleRepository;
    private final FeeTypeRepository feeTypeRepository;
    private final InvoiceRepository invoiceRepository;
    private final PaymentRepository paymentRepository;
    private final ComplaintCategoryRepository categoryRepository;
    private final ComplaintRepository complaintRepository;
    private final ComplaintAssignmentRepository assignmentRepository;
    private final ComplaintStatusHistoryRepository statusHistoryRepository;
    private final ComplaintCommentRepository commentRepository;
    private final ComplaintRatingRepository ratingRepository;
    private final AnnouncementRepository announcementRepository;
    private final NotificationRepository notificationRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private DemoOperationsSeeder demoOperationsSeeder;

    @Transactional
    public void seedIfNeeded(String rawPassword) {
        log.info("Running idempotent DemoDataSeeder (Tòa A: 12 tầng x 5 căn hộ = 60 căn)...");

        // 1. Staff & Resident Login Accounts (all 5 roles, BCrypt hashed)
        User admin = ensureUser("admin", "Nguyễn Quản Trị", "admin@buildingcare.vn", "0901000001", rawPassword, Set.of(RoleCode.ADMIN));
        User manager = ensureUser("manager", "Trần Ban Quản Lý", "manager@buildingcare.vn", "0901000002", rawPassword, Set.of(RoleCode.MANAGER));
        User accountant = ensureUser("accountant", "Lê Kế Toán", "accountant@buildingcare.vn", "0901000003", rawPassword, Set.of(RoleCode.ACCOUNTANT));
        User tech1 = ensureUser("tech1", "Phạm Kỹ Thuật", "tech1@buildingcare.vn", "0901000004", rawPassword, Set.of(RoleCode.TECHNICIAN));
        User tech2 = ensureUser("tech2", "Hoàng Bảo Trì", "tech2@buildingcare.vn", "0901000005", rawPassword, Set.of(RoleCode.TECHNICIAN));

        // 24 Resident login accounts + 16 non-login resident profiles
        List<User> resUsers = new ArrayList<>();
        String[][] residentUserSpecs = {
                {"resident1", "Nguyễn Văn An", "resident1@buildingcare.vn", "0902000001", "Nam", "1986-04-12", "Hà Nội", "001086001001"},
                {"resident2", "Trần Thị Bình", "resident2@buildingcare.vn", "0902000002", "Nữ", "1991-09-23", "Hải Phòng", "031191002002"},
                {"resident3", "Lê Minh Cường", "resident3@buildingcare.vn", "0902000003", "Nam", "1984-01-18", "Nam Định", "036084003003"},
                {"resident4", "Phạm Thu Dung", "resident4@buildingcare.vn", "0902000004", "Nữ", "1987-06-05", "Hưng Yên", "033187004004"},
                {"resident5", "Vũ Đức Em", "resident5@buildingcare.vn", "0902000005", "Nam", "1980-11-30", "Thái Bình", "034080005005"},
                {"resident6", "Đặng Ngọc Giang", "resident6@buildingcare.vn", "0902000006", "Nữ", "1989-02-14", "Bắc Ninh", "027189006006"},
                {"resident7", "Hoàng Quốc Hải", "resident7@buildingcare.vn", "0902000007", "Nam", "1994-07-08", "Thanh Hóa", "038094007007"},
                {"resident8", "Bùi Phương Hoa", "resident8@buildingcare.vn", "0902000008", "Nữ", "1996-12-19", "Nghệ An", "040196008008"},
                {"resident9", "Đỗ Tuấn Hưng", "resident9@buildingcare.vn", "0902000009", "Nam", "1978-03-27", "Hà Nội", "001078009009"},
                {"resident10", "Ngô Khánh Linh", "resident10@buildingcare.vn", "0902000010", "Nữ", "1990-08-15", "Quảng Ninh", "022190010010"},
                {"resident11", "Trịnh Gia Minh", "resident11@buildingcare.vn", "0902000011", "Nam", "1985-05-22", "Hải Dương", "030085011011"},
                {"resident12", "Lý Hồng Nhung", "resident12@buildingcare.vn", "0902000012", "Nữ", "1995-10-03", "Phú Thọ", "025195012012"},
                {"resident13", "Phan Thanh Phong", "resident13@buildingcare.vn", "0902000013", "Nam", "1982-07-11", "Đà Nẵng", "048082013013"},
                {"resident14", "Tạ Thị Quyên", "resident14@buildingcare.vn", "0902000014", "Nữ", "1992-01-29", "Vĩnh Phúc", "026192014014"},
                {"resident15", "Cao Xuân Sơn", "resident15@buildingcare.vn", "0902000015", "Nam", "1988-09-09", "Hà Nam", "035088015015"},
                {"resident16", "Đinh Mai Trang", "resident16@buildingcare.vn", "0902000016", "Nữ", "1993-04-04", "Ninh Bình", "037193016016"},
                {"resident17", "Mai Quang Trung", "resident17@buildingcare.vn", "0902000017", "Nam", "1979-12-01", "Hà Nội", "001079017017"},
                {"resident18", "Chu Bảo Uyên", "resident18@buildingcare.vn", "0902000018", "Nữ", "1990-06-24", "Lạng Sơn", "020190018018"},
                {"resident19", "Nguyễn Hữu Vinh", "resident19@buildingcare.vn", "0902000019", "Nam", "1997-03-17", "Bắc Giang", "024097019019"},
                {"resident20", "Phùng Thảo Vy", "resident20@buildingcare.vn", "0902000020", "Nữ", "1995-08-28", "Thái Nguyên", "019195020020"},
                {"resident21", "Kiều Anh Vũ", "resident21@buildingcare.vn", "0902000021", "Nam", "1992-11-11", "Hòa Bình", "017092021021"},
                {"resident22", "Tống Minh Yến", "resident22@buildingcare.vn", "0902000022", "Nữ", "1987-02-07", "Hà Nội", "001187022022"},
                {"resident23", "Đào Nhật Hoàng", "resident23@buildingcare.vn", "0902000023", "Nam", "1983-05-19", "Nam Định", "036083023023"},
                {"resident24", "Lương Hải Yến", "resident24@buildingcare.vn", "0902000024", "Nữ", "1991-12-30", "Hải Phòng", "031191024024"}
        };
        List<Resident> residents = new ArrayList<>();
        for (String[] spec : residentUserSpecs) {
            User u = ensureUser(spec[0], spec[1], spec[2], spec[3], rawPassword, Set.of(RoleCode.RESIDENT));
            resUsers.add(u);
            residents.add(ensureResident(u, spec[1], spec[2], spec[3], spec[4],
                    LocalDate.parse(spec[5]), spec[6], spec[7]));
        }

        // Additional family/co-residing resident profiles (no login user yet or offline profiles)
        String[][] extraResidentSpecs = {
                {"Nguyễn Thị Lan", "lan.nguyen@buildingcare.vn", "0903000025", "Nữ", "1988-05-14", "Hà Nội", "001188025025"},
                {"Nguyễn Minh Khôi", "khoi.nguyen@buildingcare.vn", "0903000026", "Nam", "2008-09-02", "Hà Nội", "001208026026"},
                {"Đỗ Thị Thanh Hà", "ha.do@buildingcare.vn", "0903000027", "Nữ", "1981-01-20", "Hà Nội", "001181027027"},
                {"Đỗ Gia Bảo", "bao.do@buildingcare.vn", "0903000028", "Nam", "2007-04-18", "Hà Nội", "001207028028"},
                {"Đỗ Gia Hân", "han.do@buildingcare.vn", "0903000029", "Nữ", "2011-08-25", "Hà Nội", "001311029029"},
                {"Hoàng Thị Phương", "phuong.hoang@buildingcare.vn", "0903000030", "Nữ", "1995-03-11", "Thanh Hóa", "038195030030"},
                {"Trịnh Văn Thành", "thanh.trinh@buildingcare.vn", "0903000031", "Nam", "1960-07-05", "Hải Dương", "030060031031"},
                {"Nguyễn Thị Mai", "mai.nguyen@buildingcare.vn", "0903000032", "Nữ", "1964-11-22", "Hải Dương", "030164032032"},
                {"Vũ Hoàng Nam", "nam.vu@buildingcare.vn", "0903000033", "Nam", "1998-06-15", "Thái Bình", "034098033033"},
                {"Phạm Minh Đức", "duc.pham@buildingcare.vn", "0903000034", "Nam", "1990-10-08", "Hưng Yên", "033090034034"},
                {"Lê Thảo Chi", "chi.le@buildingcare.vn", "0903000035", "Nữ", "1996-02-27", "Nam Định", "036196035035"},
                {"Trần Văn Hùng", "hung.tran@buildingcare.vn", "0903000036", "Nam", "1989-12-03", "Hải Phòng", "031089036036"}
        };
        List<Resident> familyResidents = new ArrayList<>();
        for (String[] spec : extraResidentSpecs) {
            familyResidents.add(ensureResident(null, spec[0], spec[1], spec[2], spec[3],
                    LocalDate.parse(spec[4]), spec[5], spec[6]));
        }

        // 2. Building A: Mixed-use 16 Floors
        // Floors 1-4: COMMERCIAL (Khu thương mại & giải trí, Floor 3 = Smart HVAC AI, 0 residential apartments)
        // Floors 5-16: RESIDENTIAL (12 residential floors x 5 apartments = 60 apartments A0501 .. A1605)
        Building buildingA = ensureBuilding("A", "Tòa A",
                "128 Nguyễn Văn Cừ, Quận Long Biên, Hà Nội",
                "Tổ hợp Thương mại & Cư dân 16 tầng: Tầng 1–4 Khu thương mại & giải trí, Tầng 5–16 Khu căn hộ cư dân (60 căn)");

        for (int floorNum = 1; floorNum < FloorZoneType.MIN_RESIDENTIAL_FLOOR; floorNum++) {
            String fName = String.format("Tầng %02d", floorNum);
            String fDesc = BuildingZoneNormalizer.defaultCommercialDescription(floorNum);
            ensureFloor(buildingA, floorNum, fName, fDesc);
        }

        Map<String, Apartment> aptMap = new LinkedHashMap<>();
        Set<String> maintenanceCodes = Set.of("A1505", "A0904", "A1105");
        for (int floorNum = FloorZoneType.MIN_RESIDENTIAL_FLOOR; floorNum <= 16; floorNum++) {
            String fName = String.format("Tầng %02d", floorNum);
            String fDesc = floorNum >= 13
                    ? String.format("Tầng %02d — Khu căn hộ cao cấp view sông & toàn cảnh", floorNum)
                    : String.format("Tầng %02d — Khu căn hộ cư dân tiêu chuẩn", floorNum);
            Floor floor = ensureFloor(buildingA, floorNum, fName, fDesc);

            for (int unit = 1; unit <= 5; unit++) {
                String unitStr = String.format("%02d", unit);
                String code = BuildingService.generateApartmentCode("A", floorNum, unitStr);
                BigDecimal area = computeVariedArea(floorNum, unit);
                int bedrooms = switch (unit) {
                    case 1 -> 1;
                    case 5 -> 3;
                    default -> 2;
                };
                String aptDesc = buildApartmentDescription(unit, bedrooms, floorNum);
                ApartmentStatus initialStatus = maintenanceCodes.contains(code)
                        ? ApartmentStatus.MAINTENANCE
                        : ApartmentStatus.EMPTY;
                Apartment apt = ensureApartment(buildingA, floor, floorNum, unitStr, code, area, bedrooms, initialStatus, aptDesc);
                aptMap.put(code, apt);
            }
        }

        // 3. Ownerships & Residencies (diverse owners, co-owners, multi-apt, tenants, members, history, empty)
        Resident r1 = residents.get(0);   // resident1: owns A1301 (residing), A0501 (empty, non-residing), A0805 (leased)
        Resident r2 = residents.get(1);   // resident2: owns A0702 (leased), rents A1401
        Resident r3 = residents.get(2);   // resident3: co-owner 50% A1402
        Resident r4 = residents.get(3);   // resident4: co-owner 50% A1402
        Resident r5 = residents.get(4);   // resident5: co-owner 60% A0603, sole 100% A1101 (non-residing)
        Resident r6 = residents.get(5);   // resident6: co-owner 40% A0603 (non-residing)
        Resident r7 = residents.get(6);   // resident7: active tenant A0702
        Resident r8 = residents.get(7);   // resident8: active tenant A1603
        Resident r9 = residents.get(8);   // resident9: sole owner + family A1501
        Resident r10 = residents.get(9);  // resident10: co-owner 70% A1003
        Resident r11 = residents.get(10); // resident11: co-owner 30% A1003 (non-residing)
        Resident r12 = residents.get(11); // resident12: active tenant A0805
        Resident r13 = residents.get(12); // resident13: sole owner A1604 (previous tenant expired -> EMPTY!)
        Resident r14 = residents.get(13); // resident14: sole owner A1601
        Resident r15 = residents.get(14); // resident15: sole owner A0502
        Resident r16 = residents.get(15); // resident16: sole owner A0601
        Resident r17 = residents.get(16); // resident17: sole owner A0901 (leased to r23)
        Resident r18 = residents.get(17); // resident18: sole owner A1002 (offline intake approved!)
        // resident19, 20, 21, 22 intentionally have PENDING / REJECTED / NEED_MORE_INFO / OFFLINE PENDING requests (no active access yet!)
        Resident r23 = residents.get(22); // resident23: active tenant A0901
        Resident r24 = residents.get(23); // resident24: sole owner A1205 (multi-member)

        // Core verified relationships + multi-member + multi-owner
        ensureOwner(aptMap.get("A1301"), r1, OwnershipType.SOLE, "100.00", "GCN-A0101-01", LocalDate.now().minusMonths(18), true, manager);
        ensureActiveResidency(aptMap.get("A1301"), r1, RelationshipType.OWNER, LocalDate.now().minusMonths(18), null, true, null, null, manager);
        ensureActiveResidency(aptMap.get("A1301"), familyResidents.get(0), RelationshipType.MEMBER, LocalDate.now().minusMonths(18), null, false, null, null, manager);
        ensureActiveResidency(aptMap.get("A1301"), familyResidents.get(1), RelationshipType.MEMBER, LocalDate.now().minusMonths(18), null, false, null, null, manager);

        // A0501: owned by resident1, NO residents (EMPTY!)
        ensureOwner(aptMap.get("A0501"), r1, OwnershipType.SOLE, "100.00", "GCN-A0501-01", LocalDate.now().minusMonths(10), true, manager);

        // A0805: owned by resident1 (non-residing), leased to resident12
        ensureOwner(aptMap.get("A0805"), r1, OwnershipType.SOLE, "100.00", "GCN-A0805-01", LocalDate.now().minusMonths(14), true, manager);
        ensureActiveResidency(aptMap.get("A0805"), r12, RelationshipType.TENANT, LocalDate.now().minusMonths(4), LocalDate.now().plusMonths(8), true, r1.getFullName(), r1.getPhone(), manager);

        // A1401: owned by resident14 (second apt), leased to resident2
        ensureOwner(aptMap.get("A1401"), r14, OwnershipType.SOLE, "100.00", "GCN-A0201-14", LocalDate.now().minusMonths(20), true, manager);
        ensureActiveResidency(aptMap.get("A1401"), r2, RelationshipType.TENANT, LocalDate.now().minusMonths(3), LocalDate.now().plusMonths(9), true, r14.getFullName(), r14.getPhone(), manager);

        // A0702: owned by resident2 (non-residing), historical EXPIRED tenant + active tenant resident7
        ensureOwner(aptMap.get("A0702"), r2, OwnershipType.SOLE, "100.00", "GCN-A0702-02", LocalDate.now().minusMonths(22), true, manager);
        ensureHistoricalResidency(aptMap.get("A0702"), familyResidents.get(11), RelationshipType.TENANT,
                LocalDate.now().minusMonths(18), LocalDate.now().minusMonths(6), ResidencyStatus.EXPIRED,
                r2.getFullName(), r2.getPhone(), "Hợp đồng thuê kỳ trước đã hết hạn", manager);
        ensureActiveResidency(aptMap.get("A0702"), r7, RelationshipType.TENANT, LocalDate.now().minusMonths(5), LocalDate.now().plusMonths(7), true, r2.getFullName(), r2.getPhone(), manager);
        ensureActiveResidency(aptMap.get("A0702"), familyResidents.get(5), RelationshipType.MEMBER, LocalDate.now().minusMonths(5), null, false, null, null, manager);

        // A1402: Co-owners 50% + 50%
        ensureOwner(aptMap.get("A1402"), r3, OwnershipType.CO_OWNER, "50.00", "GCN-A0202-A", LocalDate.now().minusMonths(15), true, manager);
        ensureOwner(aptMap.get("A1402"), r4, OwnershipType.CO_OWNER, "50.00", "GCN-A0202-B", LocalDate.now().minusMonths(15), true, manager);
        ensureActiveResidency(aptMap.get("A1402"), r3, RelationshipType.OWNER, LocalDate.now().minusMonths(15), null, true, null, null, manager);
        ensureActiveResidency(aptMap.get("A1402"), r4, RelationshipType.OWNER, LocalDate.now().minusMonths(15), null, false, null, null, manager);

        // A0603: Co-owners 60% + 40% (r6 non-residing) + A1101 sole owner r5 (non-residing -> EMPTY)
        ensureOwner(aptMap.get("A0603"), r5, OwnershipType.CO_OWNER, "60.00", "GCN-A0603-A", LocalDate.now().minusMonths(12), true, manager);
        ensureOwner(aptMap.get("A0603"), r6, OwnershipType.CO_OWNER, "40.00", "GCN-A0603-B", LocalDate.now().minusMonths(12), true, manager);
        ensureActiveResidency(aptMap.get("A0603"), r5, RelationshipType.OWNER, LocalDate.now().minusMonths(12), null, true, null, null, manager);
        ensureActiveResidency(aptMap.get("A0603"), familyResidents.get(8), RelationshipType.MEMBER, LocalDate.now().minusMonths(12), null, false, null, null, manager);
        ensureOwner(aptMap.get("A1101"), r5, OwnershipType.SOLE, "100.00", "GCN-A1101-05", LocalDate.now().minusMonths(8), true, manager);

        // A1501: 4 family members
        ensureOwner(aptMap.get("A1501"), r9, OwnershipType.SOLE, "100.00", "GCN-A0301-09", LocalDate.now().minusMonths(24), true, manager);
        ensureActiveResidency(aptMap.get("A1501"), r9, RelationshipType.OWNER, LocalDate.now().minusMonths(24), null, true, null, null, manager);
        ensureActiveResidency(aptMap.get("A1501"), familyResidents.get(2), RelationshipType.MEMBER, LocalDate.now().minusMonths(24), null, false, null, null, manager);
        ensureActiveResidency(aptMap.get("A1501"), familyResidents.get(3), RelationshipType.MEMBER, LocalDate.now().minusMonths(24), null, false, null, null, manager);
        ensureActiveResidency(aptMap.get("A1501"), familyResidents.get(4), RelationshipType.MEMBER, LocalDate.now().minusMonths(24), null, false, null, null, manager);

        // A1502: historical ENDED residency + new tenant
        ensureOwner(aptMap.get("A1502"), r13, OwnershipType.SOLE, "100.00", "GCN-A0302-13", LocalDate.now().minusMonths(20), true, manager);
        ensureHistoricalResidency(aptMap.get("A1502"), familyResidents.get(9), RelationshipType.TENANT,
                LocalDate.now().minusMonths(14), LocalDate.now().minusMonths(4), ResidencyStatus.ENDED,
                r13.getFullName(), r13.getPhone(), "Đã bàn giao trả phòng đúng hạn", manager);
        ensureActiveResidency(aptMap.get("A1502"), familyResidents.get(10), RelationshipType.TENANT, LocalDate.now().minusMonths(3), LocalDate.now().plusMonths(9), true, r13.getFullName(), r13.getPhone(), manager);

        // A1604: owner r13, historical EXPIRED tenancy, currently EMPTY
        ensureOwner(aptMap.get("A1604"), r13, OwnershipType.SOLE, "100.00", "GCN-A0404-13", LocalDate.now().minusMonths(16), true, manager);
        ensureHistoricalResidency(aptMap.get("A1604"), familyResidents.get(10), RelationshipType.TENANT,
                LocalDate.now().minusMonths(15), LocalDate.now().minusMonths(3), ResidencyStatus.EXPIRED,
                r13.getFullName(), r13.getPhone(), "Hợp đồng thuê trước đã hết hạn", manager);

        // Remaining featured apartments across floors 1..12
        ensureOwner(aptMap.get("A1601"), r14, OwnershipType.SOLE, "100.00", "GCN-A0401-14", LocalDate.now().minusMonths(11), true, manager);
        ensureActiveResidency(aptMap.get("A1601"), r14, RelationshipType.OWNER, LocalDate.now().minusMonths(11), null, true, null, null, manager);

        ensureOwner(aptMap.get("A1603"), r15, OwnershipType.SOLE, "100.00", "GCN-A0403-15", LocalDate.now().minusMonths(10), true, manager);
        ensureActiveResidency(aptMap.get("A1603"), r8, RelationshipType.TENANT, LocalDate.now().minusMonths(6), LocalDate.now().plusMonths(6), true, r15.getFullName(), r15.getPhone(), manager);

        ensureOwner(aptMap.get("A0502"), r15, OwnershipType.SOLE, "100.00", "GCN-A0502-15", LocalDate.now().minusMonths(19), true, manager);
        ensureActiveResidency(aptMap.get("A0502"), r15, RelationshipType.OWNER, LocalDate.now().minusMonths(19), null, true, null, null, manager);

        ensureOwner(aptMap.get("A0601"), r16, OwnershipType.SOLE, "100.00", "GCN-A0601-16", LocalDate.now().minusMonths(17), true, manager);
        ensureActiveResidency(aptMap.get("A0601"), r16, RelationshipType.OWNER, LocalDate.now().minusMonths(17), null, true, null, null, manager);

        ensureOwner(aptMap.get("A0901"), r17, OwnershipType.SOLE, "100.00", "GCN-A0901-17", LocalDate.now().minusMonths(15), true, manager);
        ensureActiveResidency(aptMap.get("A0901"), r23, RelationshipType.TENANT, LocalDate.now().minusMonths(2), LocalDate.now().plusMonths(10), true, r17.getFullName(), r17.getPhone(), manager);

        ensureOwner(aptMap.get("A1002"), r18, OwnershipType.SOLE, "100.00", "GCN-A1002-18", LocalDate.now().minusMonths(1), true, manager);
        ensureActiveResidency(aptMap.get("A1002"), r18, RelationshipType.OWNER, LocalDate.now().minusMonths(1), null, true, null, null, manager);

        ensureOwner(aptMap.get("A1003"), r10, OwnershipType.CO_OWNER, "70.00", "GCN-A1003-A", LocalDate.now().minusMonths(9), true, manager);
        ensureOwner(aptMap.get("A1003"), r11, OwnershipType.CO_OWNER, "30.00", "GCN-A1003-B", LocalDate.now().minusMonths(9), true, manager);
        ensureActiveResidency(aptMap.get("A1003"), r10, RelationshipType.OWNER, LocalDate.now().minusMonths(9), null, true, null, null, manager);

        ensureOwner(aptMap.get("A1205"), r24, OwnershipType.SOLE, "100.00", "GCN-A1205-24", LocalDate.now().minusMonths(14), true, manager);
        ensureActiveResidency(aptMap.get("A1205"), r24, RelationshipType.OWNER, LocalDate.now().minusMonths(14), null, true, null, null, manager);
        ensureActiveResidency(aptMap.get("A1205"), familyResidents.get(6), RelationshipType.MEMBER, LocalDate.now().minusMonths(14), null, false, null, null, manager);
        ensureActiveResidency(aptMap.get("A1205"), familyResidents.get(7), RelationshipType.MEMBER, LocalDate.now().minusMonths(14), null, false, null, null, manager);

        // Additional occupied apartments across all floors for rich realistic 60-unit distribution
        String[] extraOccupiedCodes = {
                "A1302", "A1303", "A1403", "A1503", "A1602", "A0503", "A0602", "A0701",
                "A0703", "A0801", "A0802", "A0902", "A1001", "A1103", "A1201", "A1202"
        };
        Resident[] poolOwners = {r3, r4, r6, r9, r10, r14, r15, r16, r17, r23, r24, r3, r4, r16, r17, r24};
        for (int i = 0; i < extraOccupiedCodes.length; i++) {
            Apartment apt = aptMap.get(extraOccupiedCodes[i]);
            Resident owner = poolOwners[i % poolOwners.length];
            ensureOwner(apt, owner, OwnershipType.SOLE, "100.00", "GCN-" + extraOccupiedCodes[i], LocalDate.now().minusMonths(6 + i % 10), true, manager);
            ensureActiveResidency(apt, owner, RelationshipType.OWNER, LocalDate.now().minusMonths(6 + i % 10), null, true, null, null, manager);
        }

        // Extra owner-without-resident EMPTY apartments (to vary empty vs owned-empty)
        ensureOwner(aptMap.get("A1305"), r17, OwnershipType.SOLE, "100.00", "GCN-A0105-17", LocalDate.now().minusMonths(4), true, manager);
        ensureOwner(aptMap.get("A0804"), r16, OwnershipType.SOLE, "100.00", "GCN-A0804-16", LocalDate.now().minusMonths(5), true, manager);

        // Sync every apartment status cleanly (MAINTENANCE kept, OCCUPIED iff active residents > 0 else EMPTY)
        for (Apartment apt : aptMap.values()) {
            if (apt.getStatus() != ApartmentStatus.MAINTENANCE) {
                boolean hasRes = apartmentResidentRepository.existsByApartmentIdAndActiveTrue(apt.getId());
                ApartmentStatus target = hasRes ? ApartmentStatus.OCCUPIED : ApartmentStatus.EMPTY;
                if (apt.getStatus() != target) {
                    apt.setStatus(target);
                    apartmentRepository.save(apt);
                }
            }
        }

        // 4. Vehicles (MOTORBIKE, CAR, OTHER/xe đạp điện; multiple vehicles per unit, some inactive)
        ensureVehicle(aptMap.get("A1301"), r1, VehicleType.CAR, "30K-112.01", "Mazda", "CX-5", "Đỏ", VehicleStatus.ACTIVE, "Xe ô tô gia đình");
        ensureVehicle(aptMap.get("A1301"), r1, VehicleType.MOTORBIKE, "29H1-10101", "Honda", "SH 150i", "Đen", VehicleStatus.ACTIVE, "Xe máy chính chủ");
        ensureVehicle(aptMap.get("A1301"), familyResidents.get(0), VehicleType.OTHER, "XD-A0101-01", "VinFast", "Klara S", "Trắng", VehicleStatus.ACTIVE, "Xe đạp điện của vợ");
        ensureVehicle(aptMap.get("A1401"), r2, VehicleType.CAR, "30A-678.90", "Toyota", "Camry", "Trắng", VehicleStatus.ACTIVE, "Ô tô người thuê A1401");
        ensureVehicle(aptMap.get("A1402"), r3, VehicleType.MOTORBIKE, "29B2-20201", "Honda", "Air Blade", "Xanh", VehicleStatus.ACTIVE, null);
        ensureVehicle(aptMap.get("A1402"), r4, VehicleType.MOTORBIKE, "29B2-20202", "Vespa", "Sprint", "Vàng", VehicleStatus.ACTIVE, null);
        ensureVehicle(aptMap.get("A1501"), r9, VehicleType.CAR, "30H-301.88", "Hyundai", "Tucson", "Bạc", VehicleStatus.ACTIVE, null);
        ensureVehicle(aptMap.get("A1501"), familyResidents.get(2), VehicleType.MOTORBIKE, "29C1-30102", "Honda", "Lead", "Đỏ", VehicleStatus.ACTIVE, null);
        ensureVehicle(aptMap.get("A1501"), familyResidents.get(3), VehicleType.OTHER, "XD-A0301-01", "Pega", "Cap-A", "Xanh", VehicleStatus.ACTIVE, "Xe đạp điện học sinh");
        ensureVehicle(aptMap.get("A1502"), familyResidents.get(10), VehicleType.MOTORBIKE, "29D1-30201", "Yamaha", "Grande", "Trắng", VehicleStatus.ACTIVE, null);
        ensureVehicle(aptMap.get("A1601"), r14, VehicleType.MOTORBIKE, "29E1-40101", "Honda", "Vision", "Xám", VehicleStatus.ACTIVE, null);
        ensureVehicle(aptMap.get("A1603"), r8, VehicleType.MOTORBIKE, "29F1-40301", "Honda", "SH Mode", "Trắng", VehicleStatus.ACTIVE, null);
        ensureVehicle(aptMap.get("A0502"), r15, VehicleType.CAR, "30G-502.15", "Kia", "Seltos", "Cam", VehicleStatus.ACTIVE, null);
        ensureVehicle(aptMap.get("A0601"), r16, VehicleType.CAR, "30K-601.16", "VinFast", "VF8", "Xanh rêu", VehicleStatus.ACTIVE, null);
        ensureVehicle(aptMap.get("A0601"), r16, VehicleType.MOTORBIKE, "29H2-60102", "Honda", "Winner X", "Đen", VehicleStatus.INACTIVE, "Đã bán xe cũ");
        ensureVehicle(aptMap.get("A0603"), r5, VehicleType.MOTORBIKE, "29H1-60301", "Yamaha", "Exciter", "Xanh GP", VehicleStatus.ACTIVE, null);
        ensureVehicle(aptMap.get("A0702"), r7, VehicleType.MOTORBIKE, "29B1-70201", "Honda", "Wave Alpha", "Đen", VehicleStatus.ACTIVE, null);
        ensureVehicle(aptMap.get("A0702"), familyResidents.get(5), VehicleType.OTHER, "XD-A0702-01", "VinFast", "Evo200", "Vàng", VehicleStatus.ACTIVE, "Xe đạp điện");
        ensureVehicle(aptMap.get("A0805"), r12, VehicleType.CAR, "30L-805.12", "Honda", "CR-V", "Đen", VehicleStatus.ACTIVE, null);
        ensureVehicle(aptMap.get("A0805"), r12, VehicleType.MOTORBIKE, "29K1-80502", "Piaggio", "Liberty", "Trắng", VehicleStatus.ACTIVE, null);
        ensureVehicle(aptMap.get("A0901"), r23, VehicleType.MOTORBIKE, "29L1-90101", "Honda", "SH 125i", "Xám", VehicleStatus.ACTIVE, null);
        ensureVehicle(aptMap.get("A1002"), r18, VehicleType.MOTORBIKE, "29M1-10021", "Honda", "Vision", "Đỏ", VehicleStatus.ACTIVE, null);
        ensureVehicle(aptMap.get("A1003"), r10, VehicleType.CAR, "30K-103.70", "Toyota", "Corolla Cross", "Xám", VehicleStatus.ACTIVE, null);
        ensureVehicle(aptMap.get("A1201"), r17, VehicleType.MOTORBIKE, "29C1-12011", "Honda", "Lead", "Xanh", VehicleStatus.ACTIVE, null);
        ensureVehicle(aptMap.get("A1205"), r24, VehicleType.CAR, "30H-120.55", "Mercedes", "C200", "Đen", VehicleStatus.ACTIVE, null);
        ensureVehicle(aptMap.get("A1205"), familyResidents.get(6), VehicleType.MOTORBIKE, "29H1-12052", "Honda", "Air Blade", "Đen", VehicleStatus.ACTIVE, null);
        ensureVehicle(aptMap.get("A1205"), familyResidents.get(7), VehicleType.OTHER, "XD-A1205-03", "Yadea", "Xmen", "Đỏ", VehicleStatus.ACTIVE, "Xe đạp điện");

        // 5. Invoices & Consistent Payments across 3 months (M-2, M-1, M0)
        FeeType mgmtFee = feeTypeRepository.findByCode("MANAGEMENT_FEE").orElseThrow();
        FeeType motoFee = feeTypeRepository.findByCode("MOTORBIKE_PARKING").orElseThrow();
        FeeType carFee = feeTypeRepository.findByCode("CAR_PARKING").orElseThrow();
        FeeType cleanFee = feeTypeRepository.findByCode("CLEANING_SERVICE").orElseThrow();
        FeeType waterFee = feeTypeRepository.findByCode("WATER").orElseThrow();

        List<Apartment> billedApartments = List.of(
                aptMap.get("A1301"), aptMap.get("A1302"), aptMap.get("A1401"), aptMap.get("A1402"),
                aptMap.get("A1501"), aptMap.get("A1502"), aptMap.get("A1601"), aptMap.get("A1603"),
                aptMap.get("A0502"), aptMap.get("A0601"), aptMap.get("A0603"), aptMap.get("A0702"),
                aptMap.get("A0801"), aptMap.get("A0805"), aptMap.get("A0901"), aptMap.get("A1001"),
                aptMap.get("A1002"), aptMap.get("A1003"), aptMap.get("A1103"), aptMap.get("A1201"),
                aptMap.get("A1202"), aptMap.get("A1205")
        );

        YearMonth currentYm = YearMonth.now();
        YearMonth[] periods = {currentYm.minusMonths(2), currentYm.minusMonths(1), currentYm};
        int invSeq = 1;
        int paySeq = 1;

        for (int pIdx = 0; pIdx < periods.length; pIdx++) {
            YearMonth ym = periods[pIdx];
            LocalDate dueDate = pIdx < 2 ? ym.atDay(15) : ym.atEndOfMonth();

            for (int aIdx = 0; aIdx < billedApartments.size(); aIdx++) {
                Apartment apt = billedApartments.get(aIdx);
                String invCode = String.format("HD-%d%02d-%s", ym.getYear(), ym.getMonthValue(), apt.getApartmentCode());
                if (invoiceRepository.findByApartmentIdAndBillingYearAndBillingMonth(apt.getId(), ym.getYear(), ym.getMonthValue()).isPresent()
                        || invoiceRepository.existsByInvoiceCode(invCode)) {
                    invSeq++;
                    continue;
                }

                Invoice inv = buildMonthlyInvoice(apt, invCode, ym, dueDate, accountant,
                        mgmtFee, motoFee, carFee, cleanFee, waterFee, aIdx + pIdx * 3);

                // Determine realistic settlement scenario:
                // M-2: mostly PAID (bank/cash), a1Idx=4 OVERDUE with REJECTED attempt, aIdx=9 OVERDUE
                // M-1: even PAID, aIdx % 5 == 1 PARTIALLY_PAID, aIdx % 7 == 0 OVERDUE
                // M0: 35% PAID, 25% PARTIALLY_PAID, others UNPAID (some with PENDING payment!)
                if (pIdx == 0) {
                    if (aIdx == 4 || aIdx == 9) {
                        inv.setStatus(InvoiceStatus.OVERDUE);
                        inv.setPaidAmount(BigDecimal.ZERO);
                        inv.setRemainingAmount(inv.getTotalAmount());
                        inv = invoiceRepository.save(inv);
                        if (aIdx == 4) {
                            createPayment(inv, String.format("TT-%05d", paySeq++), inv.getTotalAmount(),
                                    PaymentMethod.BANK_TRANSFER, PaymentStatus.REJECTED,
                                    "TX-REJ-" + ym.getMonthValue() + "-" + apt.getApartmentCode(),
                                    "Sai nội dung chuyển khoản / chưa nhận được tiền",
                                    accountant, accountant, ym.atDay(16).atTime(10, 0), null);
                        }
                    } else {
                        PaymentMethod method = aIdx % 3 == 0 ? PaymentMethod.CASH : PaymentMethod.BANK_TRANSFER;
                        inv.setStatus(InvoiceStatus.PAID);
                        inv.setPaidAmount(inv.getTotalAmount());
                        inv.setRemainingAmount(BigDecimal.ZERO);
                        inv = invoiceRepository.save(inv);
                        createPayment(inv, String.format("TT-%05d", paySeq++), inv.getTotalAmount(),
                                method, PaymentStatus.CONFIRMED,
                                "TX-OK-" + invCode, null,
                                accountant, accountant, ym.atDay(10).atTime(14, 15), ym.atDay(10).atTime(15, 0));
                    }
                } else if (pIdx == 1) {
                    if (aIdx % 7 == 0) {
                        inv.setStatus(InvoiceStatus.OVERDUE);
                        inv.setPaidAmount(BigDecimal.ZERO);
                        inv.setRemainingAmount(inv.getTotalAmount());
                        invoiceRepository.save(inv);
                    } else if (aIdx % 5 == 1) {
                        BigDecimal half = inv.getTotalAmount().divide(new BigDecimal("2"), 0, RoundingMode.HALF_UP);
                        inv.setStatus(InvoiceStatus.PARTIALLY_PAID);
                        inv.setPaidAmount(half);
                        inv.setRemainingAmount(inv.getTotalAmount().subtract(half));
                        inv = invoiceRepository.save(inv);
                        createPayment(inv, String.format("TT-%05d", paySeq++), half,
                                PaymentMethod.BANK_TRANSFER, PaymentStatus.CONFIRMED,
                                "TX-PART-" + invCode, null,
                                accountant, accountant, ym.atDay(12).atTime(9, 30), ym.atDay(12).atTime(11, 0));
                    } else {
                        PaymentMethod method = aIdx % 4 == 0 ? PaymentMethod.CASH : PaymentMethod.BANK_TRANSFER;
                        inv.setStatus(InvoiceStatus.PAID);
                        inv.setPaidAmount(inv.getTotalAmount());
                        inv.setRemainingAmount(BigDecimal.ZERO);
                        inv = invoiceRepository.save(inv);
                        createPayment(inv, String.format("TT-%05d", paySeq++), inv.getTotalAmount(),
                                method, PaymentStatus.CONFIRMED,
                                "TX-OK-" + invCode, null,
                                accountant, accountant, ym.atDay(11).atTime(16, 20), ym.atDay(11).atTime(17, 0));
                    }
                } else {
                    if (aIdx < 7) {
                        PaymentMethod method = aIdx % 2 == 0 ? PaymentMethod.BANK_TRANSFER : PaymentMethod.CASH;
                        inv.setStatus(InvoiceStatus.PAID);
                        inv.setPaidAmount(inv.getTotalAmount());
                        inv.setRemainingAmount(BigDecimal.ZERO);
                        inv = invoiceRepository.save(inv);
                        createPayment(inv, String.format("TT-%05d", paySeq++), inv.getTotalAmount(),
                                method, PaymentStatus.CONFIRMED,
                                "TX-OK-" + invCode, null,
                                accountant, accountant, LocalDateTime.now().minusDays(2), LocalDateTime.now().minusDays(2).plusHours(1));
                    } else if (aIdx < 12) {
                        BigDecimal part = inv.getTotalAmount().multiply(new BigDecimal("0.60")).setScale(0, RoundingMode.HALF_UP);
                        inv.setStatus(InvoiceStatus.PARTIALLY_PAID);
                        inv.setPaidAmount(part);
                        inv.setRemainingAmount(inv.getTotalAmount().subtract(part));
                        inv = invoiceRepository.save(inv);
                        createPayment(inv, String.format("TT-%05d", paySeq++), part,
                                PaymentMethod.CASH, PaymentStatus.CONFIRMED,
                                "TX-CASH-" + invCode, null,
                                accountant, accountant, LocalDateTime.now().minusDays(1), LocalDateTime.now().minusDays(1).plusMinutes(15));
                    } else {
                        inv.setStatus(InvoiceStatus.UNPAID);
                        inv.setPaidAmount(BigDecimal.ZERO);
                        inv.setRemainingAmount(inv.getTotalAmount());
                        inv = invoiceRepository.save(inv);
                        if (aIdx % 3 == 0) {
                            createPayment(inv, String.format("TT-%05d", paySeq++), inv.getTotalAmount(),
                                    PaymentMethod.BANK_TRANSFER, PaymentStatus.PENDING,
                                    "TX-PEND-" + invCode, null,
                                    accountant, null, LocalDateTime.now().minusHours(5), null);
                        }
                    }
                }
                invSeq++;
            }
        }

        // 6. Complaints covering ALL 8 statuses + assignments + history + comments + ratings
        ComplaintCategory catTech = categoryRepository.findByCode("TECHNICAL").orElseThrow();
        ComplaintCategory catClean = categoryRepository.findByCode("CLEANING").orElseThrow();
        ComplaintCategory catSec = categoryRepository.findByCode("SECURITY").orElseThrow();
        ComplaintCategory catEnv = categoryRepository.findByCode("ENVIRONMENT").orElseThrow();
        ComplaintCategory catUtil = categoryRepository.findByCode("UTILITIES").orElseThrow();

        seedComplaint("PA-2026-001", aptMap.get("A1301"), r1, catUtil,
                "Rò rỉ nước tại van khóa nhà tắm",
                "Van khóa tổng dưới chậu rửa có dấu hiệu rỉ nước liên tục từ tối qua.",
                "Phòng tắm chính A1301", ComplaintPriority.HIGH, ComplaintStatus.PENDING,
                null, null, null, null, null, null, r1.getUser(), manager, 0);

        seedComplaint("PA-2026-002", aptMap.get("A0805"), r12, catTech,
                "Thang máy số 2 rung lắc khi dừng tầng 8",
                "Thang máy khách số 2 phát tiếng kêu nhẹ và rung khi hãm phanh tầng 8.",
                "Sảnh thang máy tầng 08", ComplaintPriority.URGENT, ComplaintStatus.PENDING,
                null, null, null, null, null, null, r12.getUser(), manager, 0);

        seedComplaint("PA-2026-003", aptMap.get("A1401"), r2, catUtil,
                "Bóng đèn LED hành lang tầng 02 bị nhấp nháy",
                "Đèn khu vực trước cửa căn A1401 - A1403 chập chờn gây tối vào buổi tối.",
                "Hành lang tầng 02", ComplaintPriority.MEDIUM, ComplaintStatus.CONFIRMED,
                null, null, null, null, null, null, r2.getUser(), manager, 0);

        seedComplaint("PA-2026-004", aptMap.get("A0601"), r16, catClean,
                "Hành lang tầng 06 có mùi từ phòng thu gom rác",
                "Cửa phòng rác tầng 06 chưa khít, cần vệ sinh khử mùi và kiểm tra gioăng cửa.",
                "Phòng kỹ thuật rác tầng 06", ComplaintPriority.MEDIUM, ComplaintStatus.CONFIRMED,
                null, null, null, null, null, null, r16.getUser(), manager, 0);

        seedComplaint("PA-2026-005", aptMap.get("A1501"), r9, catTech,
                "Khóa từ cửa chính sảnh Tòa A phản hồi chậm",
                "Thẻ từ cư dân quẹt tại cửa sảnh chính cần chạm 2-3 lần mới mở.",
                "Sảnh chính tầng 01 Tòa A", ComplaintPriority.HIGH, ComplaintStatus.ASSIGNED,
                tech1, null, null, null, null, null, r9.getUser(), manager, 0);

        seedComplaint("PA-2026-006", aptMap.get("A0702"), r7, catUtil,
                "Áp lực nước nóng khu vực bếp yếu",
                "Từ 19h đến 21h áp lực nước sinh hoạt tại căn A0702 giảm rõ rệt.",
                "Khu bếp căn A0702", ComplaintPriority.MEDIUM, ComplaintStatus.ASSIGNED,
                tech2, null, null, null, null, null, r7.getUser(), manager, 0);

        seedComplaint("PA-2026-007", aptMap.get("A1402"), r3, catTech,
                "Chuông cửa màn hình intercom mất âm thanh",
                "Khách bấm chuông dưới sảnh nhưng loa trong nhà chỉ có hình, không nghe tiếng.",
                "Cửa vào căn A1402", ComplaintPriority.MEDIUM, ComplaintStatus.IN_PROGRESS,
                tech1, null, "Đang kiểm tra bo mạch intercom tầng 02", null, null, null, r3.getUser(), manager, 0);

        seedComplaint("PA-2026-008", aptMap.get("A0502"), r15, catUtil,
                "Nhảy aptomat nhánh điều hòa phòng khách",
                "Mỗi khi bật 2 máy lạnh cùng lúc aptomat nhánh tự ngắt.",
                "Tủ điện căn A0502", ComplaintPriority.HIGH, ComplaintStatus.IN_PROGRESS,
                tech2, null, "Đã đo tải và chuẩn bị thay CB 32A mới", null, null, null, r15.getUser(), manager, 0);

        seedComplaint("PA-2026-009", aptMap.get("A1205"), r24, catEnv,
                "Tiếng ồn thi công khoan cắt ngoài giờ quy định",
                "Có tiếng khoan vào khung giờ nghỉ trưa 12h30 tại khu vực tầng 11-12.",
                "Tầng 12 Tòa A", ComplaintPriority.HIGH, ComplaintStatus.IN_PROGRESS,
                tech1, null, "Bảo vệ & kỹ thuật đã kiểm tra nhắc nhở nhà thầu", null, null, null, r24.getUser(), manager, 0);

        seedComplaint("PA-2026-010", aptMap.get("A1603"), r8, catUtil,
                "Đã thay gioăng ống thoát sàn ban công",
                "Kỹ thuật viên đã xử lý chống thấm và thay phễu thoát sàn, nhờ cư dân theo dõi thêm sau mưa.",
                "Ban công A1603", ComplaintPriority.MEDIUM, ComplaintStatus.WAITING_RESIDENT,
                tech2, null, "Đã thay phễu thoát sàn và bơm keo chống thấm", null, null, null, r8.getUser(), manager, 0);

        seedComplaint("PA-2026-011", aptMap.get("A1003"), r10, catSec,
                "Cập nhật nhận diện biển số barrier hầm B1",
                "Camera làn xe vào đôi khi nhận chậm biển số 30K-103.70 vào buổi tối.",
                "Cổng barrier hầm B1", ComplaintPriority.LOW, ComplaintStatus.WAITING_RESIDENT,
                tech1, null, "Đã lau ống kính và hiệu chỉnh lại góc camera làn 1", null, null, null, r10.getUser(), manager, 0);

        seedComplaint("PA-2026-012", aptMap.get("A1601"), r14, catTech,
                "Sửa tay co thủy lực cửa thoát hiểm tầng 04",
                "Cửa thoát hiểm đóng không hết do tay co thủy lực bị xì dầu.",
                "Cửa thoát hiểm thang bộ tầng 04", ComplaintPriority.HIGH, ComplaintStatus.RESOLVED,
                tech1, "Đã thay mới tay co thủy lực đạt chuẩn PCCC.", "Thay thế linh kiện hoàn tất.", 5,
                "Kỹ thuật viên xử lý nhanh trong ngày, cửa đóng êm.", null, r14.getUser(), manager, 5);

        seedComplaint("PA-2026-013", aptMap.get("A0603"), r5, catClean,
                "Trần thạch cao sảnh thang máy tầng 06 bị ố nước",
                "Khu vực trước cửa thang máy có vết ố nhỏ do đọng sương ống lạnh.",
                "Sảnh thang máy tầng 06", ComplaintPriority.MEDIUM, ComplaintStatus.RESOLVED,
                tech2, "Đã bọc lại bảo ôn ống đồng và sơn dặm trần sạch sẽ.", "Hoàn thành vệ sinh & sơn dặm.", 4,
                "Sạch sẽ, thẩm mỹ tốt.", null, r5.getUser(), manager, 4);

        seedComplaint("PA-2026-014", aptMap.get("A0901"), r23, catTech,
                "Thay bóng đèn chiếu sáng lối đi tầng hầm B1",
                "Hai bóng tuýp LED khu vực cột B08 bị cháy tối.",
                "Tầng hầm B1 - Cột B08", ComplaintPriority.LOW, ComplaintStatus.CLOSED,
                tech1, "Đã thay 2 bộ bóng LED 18W và kiểm tra nguồn.", "Nghiệm thu xong.", 5,
                "Rất hài lòng với tốc độ tiếp nhận.", null, r23.getUser(), manager, 5);

        seedComplaint("PA-2026-015", aptMap.get("A1002"), r18, catUtil,
                "Kiểm tra đồng hồ nước căn hộ A1002",
                "Đề nghị kiểm tra lại chỉ số nước tháng vừa qua.",
                "Hộp kỹ thuật tầng 10", ComplaintPriority.LOW, ComplaintStatus.CLOSED,
                tech2, "Đã đối chiếu đồng hồ và hướng dẫn cư dân theo dõi chỉ số.", "Đóng hồ sơ sau xác nhận của cư dân.", 5,
                "Kỹ thuật hỗ trợ nhiệt tình, giải thích rõ ràng.", null, r18.getUser(), manager, 5);

        seedComplaint("PA-2026-016", aptMap.get("A1302"), residents.get(2), catEnv,
                "Đề nghị lắp thêm xích đu riêng tại hành lang tầng 01",
                "Gia đình muốn đặt thêm ghế xích đu ngoài hành lang chung trước cửa.",
                "Hành lang chung tầng 01", ComplaintPriority.LOW, ComplaintStatus.REJECTED,
                null, null, null, null, null,
                "Hành lang là lối thoát nạn chung theo quy định PCCC, không được phép đặt vật dụng cố định.", r3.getUser(), manager, 0);

        // 7. Announcements & Notifications
        ensureAnnouncement(
                "Thông báo thu phí quản lý & dịch vụ tháng " + currentYm.getMonthValue() + "/" + currentYm.getYear(),
                "Ban quản lý Tòa A thông báo hóa đơn phí quản lý, gửi xe và dịch vụ tháng "
                        + currentYm.getMonthValue() + "/" + currentYm.getYear()
                        + " đã được phát hành. Quý cư dân vui lòng kiểm tra chi tiết và thanh toán trước ngày cuối tháng.",
                AnnouncementTargetType.ALL_RESIDENTS, null, null, AnnouncementType.BILLING, manager);
        ensureAnnouncement(
                "Lịch bảo trì định kỳ hệ thống thang máy Tòa A",
                "Từ 09:00 đến 11:30 Thứ Bảy tuần này, đội kỹ thuật sẽ bảo trì luân phiên thang máy số 1 và số 2. Trong thời gian này, thang hàng vẫn hoạt động bình thường.",
                AnnouncementTargetType.ALL_RESIDENTS, null, null, AnnouncementType.MAINTENANCE, manager);
        ensureAnnouncement(
                "Kế hoạch tổng vệ sinh & phun khử khuẩn khu vực công cộng",
                "Ban quản lý phối hợp đơn vị vệ sinh thực hiện tổng vệ sinh sảnh, hành lang 12 tầng và tầng hầm vào Chủ Nhật từ 08:00 - 16:00.",
                AnnouncementTargetType.ALL_RESIDENTS, null, null, AnnouncementType.GENERAL, manager);
        ensureAnnouncement(
                "Thông báo tạm ngưng cấp nước bảo trì bể chứa mái Tòa A",
                "Để súc rửa định kỳ bể nước sạch trên mái, nguồn nước sinh hoạt toàn Tòa A sẽ tạm ngưng từ 13:30 đến 16:00 ngày 20 trong tháng. Quý cư dân vui lòng tích trữ nước trước khung giờ trên.",
                AnnouncementTargetType.ALL_RESIDENTS, null, null, AnnouncementType.URGENT, manager);
        ensureAnnouncement(
                "Nhắc kiểm tra hộp kỹ thuật định kỳ căn hộ A1301",
                "Đề nghị chủ hộ A1301 sắp xếp thời gian để kỹ thuật viên kiểm tra định kỳ hệ thống van khóa nước theo phản ánh PA-2026-001.",
                AnnouncementTargetType.APARTMENT, null, aptMap.get("A1301"), AnnouncementType.MAINTENANCE, manager);
        ensureAnnouncement(
                "Thông báo gia hạn hợp đồng thuê & xác minh cư trú A1401",
                "Hồ sơ cư trú căn hộ A1401 đã được Ban quản lý lưu hồ sơ định kỳ. Mọi thay đổi thành viên xin vui lòng cập nhật qua cổng cư dân.",
                AnnouncementTargetType.APARTMENT, null, aptMap.get("A1401"), AnnouncementType.GENERAL, manager);

        // Personal notifications
        ensureNotification(resUsers.get(0), "Hóa đơn tháng mới căn hộ A1301", "Hóa đơn dịch vụ tháng hiện tại đã được phát hành trên hệ thống.", NotificationType.INVOICE, "APARTMENT", aptMap.get("A1301").getId(), false);
        ensureNotification(resUsers.get(0), "Thông báo bảo trì thang máy Tòa A", "Lịch bảo trì định kỳ từ 09:00 - 11:30 Thứ Bảy tuần này.", NotificationType.ANNOUNCEMENT, "BUILDING", buildingA.getId(), true);
        ensureNotification(resUsers.get(1), "Hồ sơ thuê căn hộ A1401 đã được duyệt", "Ban quản lý đã xác minh quyền cư trú (TENANT) tại căn hộ A1401.", NotificationType.RESIDENCY, "APARTMENT", aptMap.get("A1401").getId(), true);
        ensureNotification(resUsers.get(11), "Phản ánh PA-2026-002 đã tiếp nhận", "Ban quản lý đã ghi nhận phản ánh về thang máy số 2 tầng 08.", NotificationType.COMPLAINT, "APARTMENT", aptMap.get("A0805").getId(), false);

        // 8. Residency Requests (PENDING OWNER, APPROVED TENANT/MEMBER, REJECTED, NEED_MORE_INFO, OFFLINE PENDING & APPROVED)
        ensureResidencyRequest(r19UserOrRes(residents.get(18)), aptMap.get("A1102"), ResidencyRequestType.OWNERSHIP,
                RelationshipType.OWNER, ResidencyRequestStatus.PENDING, RegistrationChannel.ONLINE, resUsers.get(18),
                true, OwnershipType.SOLE, new BigDecimal("100.00"), "HDMB-A1102-2026",
                null, null, null, LocalDate.now().minusDays(2), null,
                "Đang chờ Ban quản lý xác minh hợp đồng mua bán căn A1102", null, null, null);

        ensureResidencyRequest(r2, aptMap.get("A1401"), ResidencyRequestType.TENANCY,
                RelationshipType.TENANT, ResidencyRequestStatus.APPROVED, RegistrationChannel.ONLINE, resUsers.get(1),
                false, null, null, null,
                r14.getFullName(), r14.getPhone(), null, LocalDate.now().minusMonths(3), LocalDate.now().plusMonths(9),
                "Hợp đồng thuê 12 tháng đã được duyệt", null, manager, LocalDateTime.now().minusMonths(3));

        ensureResidencyRequest(familyResidents.get(0), aptMap.get("A1301"), ResidencyRequestType.FAMILY_MEMBER,
                RelationshipType.MEMBER, ResidencyRequestStatus.APPROVED, RegistrationChannel.ONLINE, resUsers.get(0),
                false, null, null, null,
                null, null, r1.getFullName(), LocalDate.now().minusMonths(18), null,
                "Thành viên gia đình được chủ hộ Nguyễn Văn An bảo lãnh", null, manager, LocalDateTime.now().minusMonths(18));

        ensureResidencyRequest(residents.get(19), aptMap.get("A1004"), ResidencyRequestType.OWNERSHIP,
                RelationshipType.OWNER, ResidencyRequestStatus.REJECTED, RegistrationChannel.ONLINE, resUsers.get(19),
                true, OwnershipType.SOLE, new BigDecimal("100.00"), "GCN-THIEU-01",
                null, null, null, LocalDate.now().minusDays(7), null,
                "Đăng ký sở hữu căn A1004",
                "Giấy chứng nhận/HĐMB tải lên thiếu trang xác nhận số căn hộ và chữ ký công chứng.",
                manager, LocalDateTime.now().minusDays(5));

        ensureResidencyRequest(residents.get(20), aptMap.get("A1204"), ResidencyRequestType.TENANCY,
                RelationshipType.TENANT, ResidencyRequestStatus.NEED_MORE_INFO, RegistrationChannel.ONLINE, resUsers.get(20),
                false, null, null, null,
                "Chủ căn hộ A1204", "0909111222", null, LocalDate.now().minusDays(3), LocalDate.now().plusMonths(12),
                "Thuê dài hạn căn A1204",
                "Vui lòng tải lên thêm trang phụ lục có đầy đủ chữ ký hai bên và mặt sau CCCD.",
                manager, LocalDateTime.now().minusDays(1));

        // OFFLINE intake: PENDING (walk-in on A0903) + APPROVED (walk-in on A1002)
        ensureResidencyRequest(residents.get(21), aptMap.get("A0903"), ResidencyRequestType.OWNERSHIP,
                RelationshipType.OWNER, ResidencyRequestStatus.PENDING, RegistrationChannel.OFFLINE, manager,
                true, OwnershipType.SOLE, new BigDecimal("100.00"), "GCN-OFF-A0903",
                null, null, null, LocalDate.now(), null,
                "Tiếp nhận trực tiếp tại văn phòng BQL, đang đối chiếu hồ sơ gốc", null, null, null);

        ensureResidencyRequest(r18, aptMap.get("A1002"), ResidencyRequestType.OWNERSHIP,
                RelationshipType.OWNER, ResidencyRequestStatus.APPROVED, RegistrationChannel.OFFLINE, manager,
                true, OwnershipType.SOLE, new BigDecimal("100.00"), "GCN-OFF-A1002",
                null, null, null, LocalDate.now().minusMonths(1), null,
                "Cư dân đăng ký trực tiếp tại quầy lễ tân BQL và đã được phê duyệt", null, manager, LocalDateTime.now().minusDays(28));

        // Invitations
        ensureInvitation(aptMap.get("A0502"), resUsers.get(14), null, "Lê Bảo Ngọc", "ngoc.le@buildingcare.vn", "0904555666", RelationshipType.MEMBER, InvitationStatus.PENDING);

        if (demoOperationsSeeder != null) {
            demoOperationsSeeder.seedOperationsData(
                    buildingA, aptMap, residents, admin, manager, accountant, tech1, tech2);
        }

        log.info("DemoDataSeeder completed cleanly.");
    }

    private Resident r19UserOrRes(Resident r) {
        return r;
    }

    private User ensureUser(String username, String fullName, String email, String phone, String rawPassword, Set<RoleCode> roles) {
        return userRepository.findByUsernameWithRoles(username).orElseGet(() -> {
            User user = User.builder()
                    .username(username)
                    .passwordHash(passwordEncoder.encode(rawPassword))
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
        });
    }

    private Resident ensureResident(User user, String fullName, String email, String phone,
                                    String gender, LocalDate dob, String hometown, String idCard) {
        if (user != null) {
            Optional<Resident> byUser = residentRepository.findByUserIdAndDeletedAtIsNull(user.getId());
            if (byUser.isPresent()) {
                return byUser.get();
            }
        }
        if (idCard != null) {
            Optional<Resident> byId = residentRepository.findFirstByIdCardNumberAndDeletedAtIsNull(idCard);
            if (byId.isPresent()) {
                return byId.get();
            }
        }
        Optional<Resident> byPhone = residentRepository.findFirstByPhoneAndDeletedAtIsNull(phone);
        if (byPhone.isPresent()) {
            return byPhone.get();
        }
        return residentRepository.save(Resident.builder()
                .user(user)
                .fullName(fullName)
                .email(email)
                .phone(phone)
                .gender(gender)
                .dateOfBirth(dob)
                .hometown(hometown)
                .idCardNumber(idCard)
                .status("ACTIVE")
                .build());
    }

    private Building ensureBuilding(String code, String name, String address, String description) {
        return buildingRepository.findByCodeIgnoreCase(code)
                .orElseGet(() -> buildingRepository.save(Building.builder()
                        .code(code).name(name).address(address).description(description).status("ACTIVE").build()));
    }

    private Floor ensureFloor(Building building, int floorNumber, String name, String description) {
        FloorZoneType expectedZone = FloorZoneType.defaultZoneForFloor(floorNumber);
        return floorRepository.findByBuildingIdAndFloorNumber(building.getId(), floorNumber)
                .map(existing -> {
                    if (existing.getZoneType() != expectedZone) {
                        existing.setZoneType(expectedZone);
                        return floorRepository.save(existing);
                    }
                    return existing;
                })
                .orElseGet(() -> floorRepository.save(Floor.builder()
                        .building(building)
                        .floorNumber(floorNumber)
                        .name(name)
                        .description(description)
                        .zoneType(expectedZone)
                        .status("ACTIVE")
                        .build()));
    }

    private Apartment ensureApartment(Building building, Floor floor, int floorNum, String unitStr,
                                      String code, BigDecimal area, int roomCount, ApartmentStatus status, String note) {
        return apartmentRepository.findByApartmentCodeAndDeletedAtIsNull(code)
                .orElseGet(() -> apartmentRepository.findByBuildingIdAndFloorNumberAndApartmentNumberAndDeletedAtIsNull(
                                building.getId(), floorNum, unitStr)
                        .orElseGet(() -> apartmentRepository.save(Apartment.builder()
                                .building(building)
                                .floor(floor)
                                .floorNumber(floorNum)
                                .apartmentNumber(unitStr)
                                .apartmentCode(code)
                                .area(area)
                                .roomCount(roomCount)
                                .status(status)
                                .note(note)
                                .build())));
    }

    private BigDecimal computeVariedArea(int floorNum, int unit) {
        return switch (unit) {
            case 1 -> BigDecimal.valueOf(48.0 + (floorNum % 4) * 1.8).setScale(2, RoundingMode.HALF_UP);      // 48.0 - 53.4 m2 (1BR)
            case 2 -> BigDecimal.valueOf(64.5 + (floorNum % 5) * 2.1).setScale(2, RoundingMode.HALF_UP);      // 64.5 - 72.9 m2 (2BR)
            case 3 -> BigDecimal.valueOf(68.0 + (floorNum % 4) * 3.0).setScale(2, RoundingMode.HALF_UP);      // 68.0 - 77.0 m2 (2BR)
            case 4 -> BigDecimal.valueOf(74.0 + (floorNum % 3) * 2.5).setScale(2, RoundingMode.HALF_UP);      // 74.0 - 79.0 m2 (2BR Corner)
            default -> BigDecimal.valueOf(90.0 + (floorNum % 5) * 4.2).setScale(2, RoundingMode.HALF_UP);     // 90.0 - 106.8 m2 (3BR)
        };
    }

    private String buildApartmentDescription(int unit, int bedrooms, int floorNum) {
        int bathrooms = bedrooms == 1 ? 1 : 2;
        String view = switch (unit) {
            case 1 -> "Ban công thoáng hướng Đông Nam";
            case 2 -> "View nội khu công viên yên tĩnh";
            case 3 -> "Thiết kế hiện đại tối ưu ánh sáng";
            case 4 -> "Căn góc hai mặt thoáng";
            default -> "Căn hộ gia đình cao cấp phòng khách rộng";
        };
        return String.format("Loại: %d phòng ngủ · %d WC · Tầng %02d · %s", bedrooms, bathrooms, floorNum, view);
    }

    private void ensureOwner(Apartment apt, Resident resident, OwnershipType type, String pctStr,
                             String certNo, LocalDate startDate, boolean active, User approver) {
        if (apartmentOwnerRepository.existsByApartmentIdAndResidentIdAndActiveTrue(apt.getId(), resident.getId())) {
            return;
        }
        apartmentOwnerRepository.save(ApartmentOwner.builder()
                .apartment(apt)
                .resident(resident)
                .ownershipType(type)
                .ownershipPercentage(new BigDecimal(pctStr))
                .ownershipCertificateNo(certNo)
                .startDate(startDate)
                .verificationStatus("APPROVED")
                .active(active)
                .approvedBy(approver)
                .approvedAt(LocalDateTime.now().minusDays(1))
                .build());
    }

    private void ensureActiveResidency(Apartment apt, Resident resident, RelationshipType type,
                                       LocalDate startDate, LocalDate endDate, boolean primary,
                                       String landlordName, String landlordPhone, User approver) {
        if (apartmentResidentRepository.existsByApartmentIdAndResidentIdAndActiveTrue(apt.getId(), resident.getId())) {
            return;
        }
        apartmentResidentRepository.save(ApartmentResident.builder()
                .apartment(apt)
                .resident(resident)
                .relationshipType(type)
                .startDate(startDate)
                .endDate(endDate)
                .primaryResident(primary)
                .active(true)
                .status(ResidencyStatus.ACTIVE)
                .landlordName(landlordName)
                .landlordPhone(landlordPhone)
                .approvedBy(approver)
                .approvedAt(LocalDateTime.now().minusDays(1))
                .build());
    }

    private void ensureHistoricalResidency(Apartment apt, Resident resident, RelationshipType type,
                                           LocalDate startDate, LocalDate endDate, ResidencyStatus status,
                                           String landlordName, String landlordPhone, String note, User approver) {
        boolean alreadyHasHistory = apartmentResidentRepository.findHistoryByApartmentId(apt.getId()).stream()
                .anyMatch(ar -> ar.getResident().getId().equals(resident.getId()) && !ar.isActive());
        if (alreadyHasHistory) {
            return;
        }
        apartmentResidentRepository.save(ApartmentResident.builder()
                .apartment(apt)
                .resident(resident)
                .relationshipType(type)
                .startDate(startDate)
                .endDate(endDate)
                .primaryResident(false)
                .active(false)
                .status(status)
                .landlordName(landlordName)
                .landlordPhone(landlordPhone)
                .approvedBy(approver)
                .approvedAt(startDate.atStartOfDay())
                .note(note)
                .build());
    }

    private void ensureVehicle(Apartment apt, Resident owner, VehicleType type, String plate,
                               String brand, String model, String color, VehicleStatus status, String note) {
        if (vehicleRepository.existsByLicensePlateIgnoreCaseAndStatus(plate, VehicleStatus.ACTIVE)) {
            return;
        }
        boolean duplicateInactive = vehicleRepository.findByApartmentIdAndStatus(apt.getId(), VehicleStatus.INACTIVE)
                .stream().anyMatch(v -> v.getLicensePlate().equalsIgnoreCase(plate));
        if (duplicateInactive) {
            return;
        }
        vehicleRepository.save(Vehicle.builder()
                .apartment(apt)
                .resident(owner)
                .vehicleType(type)
                .licensePlate(plate)
                .brand(brand)
                .model(model)
                .color(color)
                .status(status)
                .registeredAt(LocalDate.now().minusMonths(4))
                .deactivatedAt(status == VehicleStatus.INACTIVE ? LocalDate.now().minusDays(10) : null)
                .note(note)
                .build());
    }

    private Invoice buildMonthlyInvoice(Apartment apt, String invCode, YearMonth ym, LocalDate dueDate, User creator,
                                        FeeType mgmtFee, FeeType motoFee, FeeType carFee, FeeType cleanFee, FeeType waterFee,
                                        int usageSeed) {
        Invoice inv = Invoice.builder()
                .invoiceCode(invCode)
                .apartment(apt)
                .billingMonth(ym.getMonthValue())
                .billingYear(ym.getYear())
                .dueDate(dueDate)
                .createdBy(creator)
                .note("Hóa đơn dịch vụ tháng " + String.format("%02d/%d", ym.getMonthValue(), ym.getYear()))
                .build();

        BigDecimal mgmtAmount = apt.getArea().multiply(mgmtFee.getDefaultUnitPrice()).setScale(2, RoundingMode.HALF_UP);
        inv.getItems().add(InvoiceItem.builder()
                .invoice(inv).feeType(mgmtFee).feeNameSnapshot(mgmtFee.getName())
                .unitSnapshot(mgmtFee.getUnit()).calculationMethodSnapshot(mgmtFee.getCalculationMethod())
                .quantity(apt.getArea()).unitPriceSnapshot(mgmtFee.getDefaultUnitPrice()).amount(mgmtAmount).build());

        long motoCount = vehicleRepository.countByApartmentIdAndVehicleTypeAndStatus(apt.getId(), VehicleType.MOTORBIKE, VehicleStatus.ACTIVE);
        if (motoCount > 0) {
            BigDecimal mAmt = motoFee.getDefaultUnitPrice().multiply(BigDecimal.valueOf(motoCount));
            inv.getItems().add(InvoiceItem.builder()
                    .invoice(inv).feeType(motoFee).feeNameSnapshot(motoFee.getName())
                    .unitSnapshot(motoFee.getUnit()).calculationMethodSnapshot(motoFee.getCalculationMethod())
                    .quantity(BigDecimal.valueOf(motoCount)).unitPriceSnapshot(motoFee.getDefaultUnitPrice()).amount(mAmt).build());
        }

        long carCount = vehicleRepository.countByApartmentIdAndVehicleTypeAndStatus(apt.getId(), VehicleType.CAR, VehicleStatus.ACTIVE);
        if (carCount > 0) {
            BigDecimal cAmt = carFee.getDefaultUnitPrice().multiply(BigDecimal.valueOf(carCount));
            inv.getItems().add(InvoiceItem.builder()
                    .invoice(inv).feeType(carFee).feeNameSnapshot(carFee.getName())
                    .unitSnapshot(carFee.getUnit()).calculationMethodSnapshot(carFee.getCalculationMethod())
                    .quantity(BigDecimal.valueOf(carCount)).unitPriceSnapshot(carFee.getDefaultUnitPrice()).amount(cAmt).build());
        }

        inv.getItems().add(InvoiceItem.builder()
                .invoice(inv).feeType(cleanFee).feeNameSnapshot(cleanFee.getName())
                .unitSnapshot(cleanFee.getUnit()).calculationMethodSnapshot(cleanFee.getCalculationMethod())
                .quantity(BigDecimal.ONE).unitPriceSnapshot(cleanFee.getDefaultUnitPrice()).amount(cleanFee.getDefaultUnitPrice()).build());

        BigDecimal waterQty = BigDecimal.valueOf(8 + (usageSeed % 10));
        BigDecimal wAmt = waterFee.getDefaultUnitPrice().multiply(waterQty);
        inv.getItems().add(InvoiceItem.builder()
                .invoice(inv).feeType(waterFee).feeNameSnapshot(waterFee.getName())
                .unitSnapshot(waterFee.getUnit()).calculationMethodSnapshot(waterFee.getCalculationMethod())
                .quantity(waterQty).unitPriceSnapshot(waterFee.getDefaultUnitPrice()).amount(wAmt).build());

        BigDecimal total = inv.getItems().stream()
                .map(InvoiceItem::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        inv.setTotalAmount(total);
        return inv;
    }

    private void createPayment(Invoice invoice, String paymentCode, BigDecimal amount, PaymentMethod method,
                               PaymentStatus status, String txRef, String rejectionReason,
                               User recordedBy, User confirmedBy, LocalDateTime paidAt, LocalDateTime confirmedAt) {
        if (paymentRepository.existsByPaymentCode(paymentCode) || paymentRepository.existsByTransactionReferenceIgnoreCase(txRef)) {
            return;
        }
        paymentRepository.save(Payment.builder()
                .paymentCode(paymentCode)
                .version(0L)
                .invoice(invoice)
                .apartment(invoice.getApartment())
                .amount(amount)
                .paymentMethod(method)
                .status(status)
                .transactionReference(txRef)
                .transferContent("THANH TOAN " + invoice.getInvoiceCode())
                .rejectionReason(rejectionReason)
                .recordedBy(recordedBy)
                .confirmedBy(confirmedBy)
                .paidAt(paidAt)
                .confirmedAt(confirmedAt)
                .note(status == PaymentStatus.CONFIRMED ? "Đã đối soát sổ phụ" : null)
                .build());
    }

    private void seedComplaint(String code, Apartment apt, Resident resident, ComplaintCategory cat,
                               String title, String description, String location,
                               ComplaintPriority priority, ComplaintStatus finalStatus,
                               User technician, String resolutionSummary, String commentText,
                               Integer ratingScore, String ratingFeedback, String rejectionReason,
                               User authorUser, User managerUser, int starUnused) {
        if (complaintRepository.existsByCode(code)) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        Complaint complaint = complaintRepository.save(Complaint.builder()
                .code(code)
                .apartment(apt)
                .resident(resident)
                .category(cat)
                .title(title)
                .description(description)
                .locationDetail(location)
                .priority(priority)
                .status(finalStatus)
                .rejectionReason(rejectionReason)
                .resolutionSummary(resolutionSummary)
                .dueDate(technician != null ? now.plusDays(2) : null)
                .resolvedAt(finalStatus == ComplaintStatus.RESOLVED || finalStatus == ComplaintStatus.CLOSED ? now.minusDays(1) : null)
                .closedAt(finalStatus == ComplaintStatus.CLOSED ? now.minusHours(12) : null)
                .build());

        statusHistoryRepository.save(ComplaintStatusHistory.builder()
                .complaint(complaint).fromStatus(null).toStatus(ComplaintStatus.PENDING)
                .changedBy(authorUser).note("Cư dân gửi phản ánh").build());

        if (finalStatus == ComplaintStatus.REJECTED) {
            statusHistoryRepository.save(ComplaintStatusHistory.builder()
                    .complaint(complaint).fromStatus(ComplaintStatus.PENDING).toStatus(ComplaintStatus.REJECTED)
                    .changedBy(managerUser).note(rejectionReason).build());
            return;
        }

        if (finalStatus != ComplaintStatus.PENDING) {
            statusHistoryRepository.save(ComplaintStatusHistory.builder()
                    .complaint(complaint).fromStatus(ComplaintStatus.PENDING).toStatus(ComplaintStatus.CONFIRMED)
                    .changedBy(managerUser).note("Ban quản lý tiếp nhận và xác nhận").build());
        }

        if (technician != null && finalStatus != ComplaintStatus.CONFIRMED) {
            AssignmentStatus aStatus = switch (finalStatus) {
                case ASSIGNED -> AssignmentStatus.ASSIGNED;
                case IN_PROGRESS, WAITING_RESIDENT -> AssignmentStatus.ACCEPTED;
                case RESOLVED, CLOSED -> AssignmentStatus.COMPLETED;
                default -> AssignmentStatus.ASSIGNED;
            };
            assignmentRepository.save(ComplaintAssignment.builder()
                    .complaint(complaint)
                    .technician(technician)
                    .assignedBy(managerUser)
                    .assignedAt(now.minusDays(3))
                    .acceptedAt(aStatus != AssignmentStatus.ASSIGNED ? now.minusDays(2) : null)
                    .dueDate(now.plusDays(1))
                    .current(true)
                    .status(aStatus)
                    .note("Phân công xử lý sự cố tại " + apt.getApartmentCode())
                    .build());

            statusHistoryRepository.save(ComplaintStatusHistory.builder()
                    .complaint(complaint).fromStatus(ComplaintStatus.CONFIRMED).toStatus(ComplaintStatus.ASSIGNED)
                    .changedBy(managerUser).note("Phân công kỹ thuật viên " + technician.getFullName()).build());

            if (finalStatus != ComplaintStatus.ASSIGNED) {
                statusHistoryRepository.save(ComplaintStatusHistory.builder()
                        .complaint(complaint).fromStatus(ComplaintStatus.ASSIGNED).toStatus(ComplaintStatus.IN_PROGRESS)
                        .changedBy(technician).note("Kỹ thuật viên đang kiểm tra thực tế").build());
            }
            if (finalStatus == ComplaintStatus.WAITING_RESIDENT) {
                statusHistoryRepository.save(ComplaintStatusHistory.builder()
                        .complaint(complaint).fromStatus(ComplaintStatus.IN_PROGRESS).toStatus(ComplaintStatus.WAITING_RESIDENT)
                        .changedBy(technician).note("Đã xử lý xong bước đầu, chờ cư dân xác nhận").build());
            }
            if (finalStatus == ComplaintStatus.RESOLVED || finalStatus == ComplaintStatus.CLOSED) {
                statusHistoryRepository.save(ComplaintStatusHistory.builder()
                        .complaint(complaint).fromStatus(ComplaintStatus.IN_PROGRESS).toStatus(ComplaintStatus.RESOLVED)
                        .changedBy(technician).note(resolutionSummary).build());
            }
            if (finalStatus == ComplaintStatus.CLOSED) {
                statusHistoryRepository.save(ComplaintStatusHistory.builder()
                        .complaint(complaint).fromStatus(ComplaintStatus.RESOLVED).toStatus(ComplaintStatus.CLOSED)
                        .changedBy(managerUser).note("Nghiệm thu và đóng phản ánh").build());
            }
            if (commentText != null) {
                commentRepository.save(ComplaintComment.builder()
                        .complaint(complaint).user(technician).content(commentText).build());
            }
        }

        if (ratingScore != null && (finalStatus == ComplaintStatus.RESOLVED || finalStatus == ComplaintStatus.CLOSED)) {
            ratingRepository.save(ComplaintRating.builder()
                    .complaint(complaint).resident(resident).rating(ratingScore).feedback(ratingFeedback).build());
        }
    }

    private void ensureAnnouncement(String title, String content, AnnouncementTargetType targetType,
                                    String targetRole, Apartment targetApt, AnnouncementType type, User creator) {
        if (announcementRepository.existsByTitle(title)) {
            return;
        }
        announcementRepository.save(Announcement.builder()
                .title(title)
                .content(content)
                .targetType(targetType)
                .targetRole(targetRole)
                .targetApartment(targetApt)
                .announcementType(type)
                .createdBy(creator)
                .publishedAt(LocalDateTime.now().minusHours(6))
                .build());
    }

    private void ensureNotification(User user, String title, String content, NotificationType type,
                                    String refType, Long refId, boolean read) {
        if (notificationRepository.existsByUserIdAndTitle(user.getId(), title)) {
            return;
        }
        notificationRepository.save(Notification.builder()
                .user(user)
                .title(title)
                .content(content)
                .type(type)
                .referenceType(refType)
                .referenceId(refId)
                .read(read)
                .readAt(read ? LocalDateTime.now().minusHours(2) : null)
                .build());
    }

    private void ensureResidencyRequest(Resident resident, Apartment apt, ResidencyRequestType reqType,
                                        RelationshipType relType, ResidencyRequestStatus status,
                                        RegistrationChannel channel, User createdBy, boolean alsoResiding,
                                        OwnershipType ownershipType, BigDecimal ownershipPct, String certNo,
                                        String landlordName, String landlordPhone, String sponsorName,
                                        LocalDate startDate, LocalDate endDate, String note,
                                        String rejectionReason, User reviewedBy, LocalDateTime reviewedAt) {
        if (requestRepositoryExists(resident.getId(), apt.getId(), reqType, status)) {
            return;
        }
        String dedupeKey = (status == ResidencyRequestStatus.PENDING || status == ResidencyRequestStatus.NEED_MORE_INFO)
                ? ResidencyRequest.buildDedupeKey(resident.getId(), apt.getId(), reqType)
                : null;
        ResidencyRequest rr = residencyRequestRepository.save(ResidencyRequest.builder()
                .resident(resident)
                .apartment(apt)
                .requestType(reqType)
                .relationshipType(relType)
                .status(status)
                .channel(channel)
                .createdBy(createdBy)
                .activeDedupeKey(dedupeKey)
                .alsoResiding(alsoResiding)
                .ownershipType(ownershipType)
                .ownershipPercentage(ownershipPct)
                .ownershipCertificateNo(certNo)
                .landlordName(landlordName)
                .landlordPhone(landlordPhone)
                .sponsorName(sponsorName)
                .startDate(startDate)
                .endDate(endDate)
                .idCardNumber(resident.getIdCardNumber())
                .note(note)
                .submittedAt(LocalDateTime.now().minusDays(2))
                .reviewedBy(reviewedBy)
                .reviewedAt(reviewedAt)
                .rejectionReason(rejectionReason)
                .build());

        logRepository.save(ResidencyRelationshipLog.builder()
                .apartment(apt)
                .resident(resident)
                .requestId(rr.getId())
                .relationCategory("REQUEST")
                .action(channel == RegistrationChannel.OFFLINE ? "OFFLINE_INTAKE_SUBMITTED" : "REQUEST_SUBMITTED")
                .fromStatus(null)
                .toStatus(ResidencyRequestStatus.PENDING.name())
                .reason(channel == RegistrationChannel.OFFLINE ? "Tiếp nhận trực tiếp tại văn phòng BQL" : null)
                .actorUser(createdBy)
                .details("Khởi tạo hồ sơ " + reqType.name() + " cho căn hộ " + apt.getApartmentCode())
                .build());

        if (status != ResidencyRequestStatus.PENDING) {
            String action = switch (status) {
                case APPROVED -> "REQUEST_APPROVED";
                case REJECTED -> "REQUEST_REJECTED";
                case NEED_MORE_INFO -> "REQUEST_MORE_INFO";
                default -> "REQUEST_UPDATED";
            };
            logRepository.save(ResidencyRelationshipLog.builder()
                    .apartment(apt)
                    .resident(resident)
                    .requestId(rr.getId())
                    .relationCategory("REQUEST")
                    .action(action)
                    .fromStatus(ResidencyRequestStatus.PENDING.name())
                    .toStatus(status.name())
                    .reason(rejectionReason)
                    .actorUser(reviewedBy)
                    .details(rejectionReason != null ? rejectionReason : "Đã phê duyệt hồ sơ " + apt.getApartmentCode())
                    .build());
        }
    }

    private boolean requestRepositoryExists(Long residentId, Long apartmentId,
                                            ResidencyRequestType type, ResidencyRequestStatus status) {
        return residencyRequestRepository.existsByResidentIdAndApartmentIdAndRequestTypeAndStatus(
                residentId, apartmentId, type, status);
    }

    private void ensureInvitation(Apartment apt, User invitedBy, Resident inviteeResident,
                                  String inviteeName, String inviteeEmail, String inviteePhone,
                                  RelationshipType relType, InvitationStatus status) {
        if (invitationRepository.existsByApartmentIdAndInviteePhone(apt.getId(), inviteePhone)) {
            return;
        }
        String tokenHash = jwtService.hashToken(jwtService.generateOpaqueRefreshToken());
        invitationRepository.save(ResidentInvitation.builder()
                .apartment(apt)
                .invitedByUser(invitedBy)
                .inviteeResident(inviteeResident)
                .inviteeName(inviteeName)
                .inviteeEmail(inviteeEmail)
                .inviteePhone(inviteePhone)
                .relationshipType(relType)
                .invitationTokenHash(tokenHash)
                .status(status)
                .startDate(LocalDate.now())
                .expiresAt(LocalDateTime.now().plusDays(7))
                .note("Lời mời thành viên gia đình tại căn hộ " + apt.getApartmentCode())
                .build());
    }
}
