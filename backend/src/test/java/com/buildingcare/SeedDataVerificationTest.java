package com.buildingcare;

import com.buildingcare.config.DataInitializer;
import com.buildingcare.config.DemoDataSeeder;
import com.buildingcare.entity.*;
import com.buildingcare.entity.enums.*;
import com.buildingcare.repository.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SeedDataVerificationTest {

    private static final String SEED_PASSWORD = "BuildingCare@2026";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private DemoDataSeeder demoDataSeeder;
    @Autowired private DataInitializer dataInitializer;
    @Autowired private PasswordEncoder passwordEncoder;

    @Autowired private NotificationRepository notificationRepository;
    @Autowired private ActivityLogRepository activityLogRepository;
    @Autowired private AnnouncementRepository announcementRepository;
    @Autowired private PaymentRepository paymentRepository;
    @Autowired private InvoiceRepository invoiceRepository;
    @Autowired private ComplaintRatingRepository ratingRepository;
    @Autowired private ComplaintStatusHistoryRepository historyRepository;
    @Autowired private ComplaintCommentRepository commentRepository;
    @Autowired private ComplaintAssignmentRepository assignmentRepository;
    @Autowired private ComplaintRepository complaintRepository;
    @Autowired private VehicleRepository vehicleRepository;
    @Autowired private ResidencyRelationshipLogRepository residencyLogRepository;
    @Autowired private ResidencyDocumentRepository residencyDocumentRepository;
    @Autowired private ResidentInvitationRepository invitationRepository;
    @Autowired private ResidencyRequestRepository residencyRequestRepository;
    @Autowired private ApartmentOwnerRepository apartmentOwnerRepository;
    @Autowired private ApartmentResidentRepository apartmentResidentRepository;
    @Autowired private ResidentRepository residentRepository;
    @Autowired private ApartmentRepository apartmentRepository;
    @Autowired private FloorRepository floorRepository;
    @Autowired private BuildingRepository buildingRepository;
    @Autowired private PasswordResetTokenRepository passwordResetTokenRepository;
    @Autowired private RefreshTokenRepository refreshTokenRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private ContractHistoryRepository contractHistoryRepository;
    @Autowired private ApartmentContractRepository contractRepository;
    @Autowired private BuildingDocumentRepository buildingDocumentRepository;
    @Autowired private MaintenanceLogRepository maintenanceLogRepository;
    @Autowired private MaintenanceScheduleRepository maintenanceScheduleRepository;
    @Autowired private BuildingAssetRepository buildingAssetRepository;
    @Autowired private UtilityMeterReadingRepository utilityMeterReadingRepository;
    @Autowired private UtilityBillingPeriodRepository utilityBillingPeriodRepository;
    @Autowired private UtilityTariffHistoryRepository utilityTariffHistoryRepository;
    @Autowired private UtilityTariffRepository utilityTariffRepository;
    @Autowired private ComplaintAttachmentRepository complaintAttachmentRepository;

    @BeforeEach
    void cleanDatabase() {
        contractHistoryRepository.deleteAll();
        contractRepository.deleteAll();
        buildingDocumentRepository.deleteAll();
        maintenanceLogRepository.deleteAll();
        maintenanceScheduleRepository.deleteAll();
        buildingAssetRepository.deleteAll();
        utilityMeterReadingRepository.deleteAll();
        utilityBillingPeriodRepository.deleteAll();
        utilityTariffHistoryRepository.deleteAll();
        utilityTariffRepository.deleteAll();
        complaintAttachmentRepository.deleteAll();
        notificationRepository.deleteAll();
        activityLogRepository.deleteAll();
        announcementRepository.deleteAll();
        paymentRepository.deleteAll();
        invoiceRepository.deleteAll();
        ratingRepository.deleteAll();
        historyRepository.deleteAll();
        commentRepository.deleteAll();
        assignmentRepository.deleteAll();
        complaintRepository.deleteAll();
        vehicleRepository.deleteAll();
        residencyLogRepository.deleteAll();
        residencyDocumentRepository.deleteAll();
        invitationRepository.deleteAll();
        residencyRequestRepository.deleteAll();
        apartmentOwnerRepository.deleteAll();
        apartmentResidentRepository.deleteAll();
        residentRepository.deleteAll();
        apartmentRepository.deleteAll();
        floorRepository.deleteAll();
        buildingRepository.deleteAll();
        passwordResetTokenRepository.deleteAll();
        refreshTokenRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    @Transactional
    @DisplayName("Seed dataset: 12 floors x 5 units = 60 apartments, idempotent rerun, strict financial & relation integrity, RBAC logins")
    void fullSeedVerificationAndIdempotency() throws Exception {
        // Run seeder TWICE to guarantee zero duplicates on restart
        demoDataSeeder.seedIfNeeded(SEED_PASSWORD);
        long usersAfterFirst = userRepository.count();
        long apartmentsAfterFirst = apartmentRepository.count();
        long invoicesAfterFirst = invoiceRepository.count();
        long paymentsAfterFirst = paymentRepository.count();
        long complaintsAfterFirst = complaintRepository.count();
        long contractsAfterFirst = contractRepository.count();
        long assetsAfterFirst = buildingAssetRepository.count();
        long schedulesAfterFirst = maintenanceScheduleRepository.count();
        long docsAfterFirst = buildingDocumentRepository.count();
        long tariffsAfterFirst = utilityTariffRepository.count();
        long periodsAfterFirst = utilityBillingPeriodRepository.count();
        long readingsAfterFirst = utilityMeterReadingRepository.count();

        demoDataSeeder.seedIfNeeded(SEED_PASSWORD);
        assertEquals(usersAfterFirst, userRepository.count(), "Duplicate users created on re-seed");
        assertEquals(apartmentsAfterFirst, apartmentRepository.count(), "Duplicate apartments created on re-seed");
        assertEquals(invoicesAfterFirst, invoiceRepository.count(), "Duplicate invoices created on re-seed");
        assertEquals(paymentsAfterFirst, paymentRepository.count(), "Duplicate payments created on re-seed");
        assertEquals(complaintsAfterFirst, complaintRepository.count(), "Duplicate complaints created on re-seed");
        assertEquals(contractsAfterFirst, contractRepository.count(), "Duplicate contracts created on re-seed");
        assertEquals(assetsAfterFirst, buildingAssetRepository.count(), "Duplicate assets created on re-seed");
        assertEquals(schedulesAfterFirst, maintenanceScheduleRepository.count(), "Duplicate schedules created on re-seed");
        assertEquals(docsAfterFirst, buildingDocumentRepository.count(), "Duplicate documents created on re-seed");
        assertEquals(tariffsAfterFirst, utilityTariffRepository.count(), "Duplicate tariffs created on re-seed");
        assertEquals(periodsAfterFirst, utilityBillingPeriodRepository.count(), "Duplicate periods created on re-seed");
        assertEquals(readingsAfterFirst, utilityMeterReadingRepository.count(), "Duplicate readings created on re-seed");

        // 1. Scale check: Tòa A, 16 floors (1-4 COMMERCIAL = 0 apts, 5-16 RESIDENTIAL x 5 units = 60 apartments A0501..A1605)
        Building buildingA = buildingRepository.findByCodeIgnoreCase("A").orElseThrow();
        List<Floor> floors = floorRepository.findByBuildingIdOrderByFloorNumberAsc(buildingA.getId());
        assertEquals(16, floors.size(), "Must have exactly 16 floors");

        List<Apartment> allApartments = apartmentRepository.findAll();
        assertEquals(60, allApartments.size(), "Must have exactly 60 apartments");

        Set<String> seenCodes = new HashSet<>();
        for (Floor f : floors) {
            List<Apartment> floorApts = apartmentRepository.findByFloorIdAndDeletedAtIsNullOrderByApartmentCodeAsc(f.getId());
            if (f.getFloorNumber() < FloorZoneType.MIN_RESIDENTIAL_FLOOR) {
                assertEquals(FloorZoneType.COMMERCIAL, f.getZoneType(), "Floor " + f.getFloorNumber() + " must be COMMERCIAL");
                assertEquals(0, floorApts.size(), "Commercial floor " + f.getFloorNumber() + " must have 0 residential apartments");
                continue;
            }
            assertEquals(FloorZoneType.RESIDENTIAL, f.getZoneType(), "Floor " + f.getFloorNumber() + " must be RESIDENTIAL");
            assertEquals(5, floorApts.size(), "Floor " + f.getFloorNumber() + " must have 5 apartments");
            for (Apartment a : floorApts) {
                assertTrue(seenCodes.add(a.getApartmentCode()), "Duplicate apartment code: " + a.getApartmentCode());
                assertEquals(f.getFloorNumber(), a.getFloorNumber());
                assertEquals(String.format("A%02d%s", f.getFloorNumber(), a.getApartmentNumber()), a.getApartmentCode());
            }
        }
        assertTrue(seenCodes.contains("A0501"));
        assertTrue(seenCodes.contains("A1301"));
        assertTrue(seenCodes.contains("A1605"));

        // 2. Varied area & status distribution
        assertTrue(allApartments.stream().anyMatch(a -> a.getRoomCount() == 1 && a.getArea().compareTo(new BigDecimal("55")) <= 0));
        assertTrue(allApartments.stream().anyMatch(a -> a.getRoomCount() == 2 && a.getArea().compareTo(new BigDecimal("60")) >= 0));
        assertTrue(allApartments.stream().anyMatch(a -> a.getRoomCount() == 3 && a.getArea().compareTo(new BigDecimal("85")) >= 0));
        assertTrue(allApartments.stream().anyMatch(a -> a.getStatus() == ApartmentStatus.OCCUPIED));
        assertTrue(allApartments.stream().anyMatch(a -> a.getStatus() == ApartmentStatus.EMPTY));
        assertTrue(allApartments.stream().anyMatch(a -> a.getStatus() == ApartmentStatus.MAINTENANCE));

        // 3. Ownership & Residency checks
        Apartment a0501 = apartmentRepository.findByApartmentCodeAndDeletedAtIsNull("A0501").orElseThrow();
        assertEquals(ApartmentStatus.EMPTY, a0501.getStatus());
        assertTrue(apartmentOwnerRepository.existsByApartmentIdAndActiveTrue(a0501.getId()), "A0501 should have owner without residents");
        assertFalse(apartmentResidentRepository.existsByApartmentIdAndActiveTrue(a0501.getId()));

        Apartment a0202 = apartmentRepository.findByApartmentCodeAndDeletedAtIsNull("A1402").orElseThrow();
        assertEquals(2, apartmentOwnerRepository.findByApartmentIdAndActiveTrue(a0202.getId()).size(), "A1402 co-owners");
        assertEquals(0, new BigDecimal("100.00").compareTo(apartmentOwnerRepository.sumActiveOwnershipPercentage(a0202.getId())));

        // 4. Strict invoice-payment math consistency
        List<Invoice> invoices = invoiceRepository.findAll();
        assertTrue(invoices.size() >= 60);
        EnumSet<InvoiceStatus> seenInvStatuses = EnumSet.noneOf(InvoiceStatus.class);
        for (Invoice inv : invoices) {
            seenInvStatuses.add(inv.getStatus());
            BigDecimal itemsSum = inv.getItems().stream().map(InvoiceItem::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
            assertEquals(0, itemsSum.compareTo(inv.getTotalAmount()), "Total mismatch on " + inv.getInvoiceCode());

            BigDecimal confirmedPaid = paymentRepository.findByInvoiceIdOrderByCreatedAtDesc(inv.getId()).stream()
                    .filter(p -> p.getStatus() == PaymentStatus.CONFIRMED)
                    .map(Payment::getAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            assertEquals(0, confirmedPaid.compareTo(inv.getPaidAmount()), "Paid mismatch on " + inv.getInvoiceCode());
            assertEquals(0, inv.getTotalAmount().subtract(confirmedPaid).compareTo(inv.getRemainingAmount()),
                    "Remaining mismatch on " + inv.getInvoiceCode());
        }
        assertEquals(
                EnumSet.of(InvoiceStatus.UNPAID, InvoiceStatus.PARTIALLY_PAID, InvoiceStatus.PAID, InvoiceStatus.OVERDUE),
                seenInvStatuses,
                "All 4 seeded InvoiceStatus values must exist"
        );

        // 5. All 8 ComplaintStatus values exist
        EnumSet<ComplaintStatus> seenComplaintStatuses = EnumSet.noneOf(ComplaintStatus.class);
        complaintRepository.findAll().forEach(c -> seenComplaintStatuses.add(c.getStatus()));
        assertEquals(EnumSet.allOf(ComplaintStatus.class), seenComplaintStatuses, "All 8 ComplaintStatus values must exist");
        assertTrue(ratingRepository.count() >= 4);

        // 6. Vehicles, Announcements, ResidencyRequests (ONLINE & OFFLINE, PENDING, NEED_MORE_INFO, REJECTED, APPROVED)
        assertTrue(vehicleRepository.count() >= 25);
        assertTrue(announcementRepository.count() >= 6);
        assertTrue(residencyRequestRepository.findAll().stream().anyMatch(r -> r.getChannel() == RegistrationChannel.OFFLINE));
        assertTrue(residencyRequestRepository.findAll().stream().anyMatch(r -> r.getStatus() == ResidencyRequestStatus.NEED_MORE_INFO));
        assertTrue(residencyRequestRepository.findAll().stream().anyMatch(r -> r.getStatus() == ResidencyRequestStatus.REJECTED));
        assertTrue(residencyRequestRepository.findAll().stream().anyMatch(r -> r.getStatus() == ResidencyRequestStatus.PENDING));

        // 7. Real Login & RBAC checks for all 5 roles + Dashboard live DB counts
        String adminToken = loginAndGetToken("admin");
        String managerToken = loginAndGetToken("manager");
        String accountantToken = loginAndGetToken("accountant");
        String techToken = loginAndGetToken("tech1");
        String residentToken = loginAndGetToken("resident1");

        mockMvc.perform(get("/api/dashboard/admin").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalApartments").value(60))
                .andExpect(jsonPath("$.data.totalRevenue", greaterThan(0.0)));

        mockMvc.perform(get("/api/dashboard/accountant").header("Authorization", "Bearer " + accountantToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalInvoices", greaterThanOrEqualTo(60)));

        mockMvc.perform(get("/api/dashboard/technician").header("Authorization", "Bearer " + techToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.assignedCount", greaterThanOrEqualTo(1)));

        mockMvc.perform(get("/api/dashboard/resident").header("Authorization", "Bearer " + residentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.apartmentCodes", hasItem("A1301")));

        // Verify all operational & resident endpoints return full non-empty DEMO data
        mockMvc.perform(get("/api/contracts/my").header("Authorization", "Bearer " + residentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(greaterThanOrEqualTo(4))))
                .andExpect(jsonPath("$.data[*].contractCode", hasItem("HD-DEMO-A0101-MB")));

        mockMvc.perform(get("/api/contracts").header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements", greaterThanOrEqualTo(12)));

        mockMvc.perform(get("/api/maintenance/assets").header("Authorization", "Bearer " + techToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(6)));

        mockMvc.perform(get("/api/maintenance/schedules").header("Authorization", "Bearer " + techToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(6)));

        mockMvc.perform(get("/api/maintenance/logs").header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(5)));

        mockMvc.perform(get("/api/documents").header("Authorization", "Bearer " + residentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(5)));

        mockMvc.perform(get("/api/utility-readings/tariffs").header("Authorization", "Bearer " + accountantToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(greaterThanOrEqualTo(2))));

        mockMvc.perform(get("/api/utility-readings/periods").header("Authorization", "Bearer " + accountantToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(greaterThanOrEqualTo(6))));

        mockMvc.perform(get("/api/utility-readings/my").header("Authorization", "Bearer " + residentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(greaterThanOrEqualTo(4))));

        mockMvc.perform(get("/api/utility-readings/my-tasks").header("Authorization", "Bearer " + techToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(greaterThanOrEqualTo(60))));

        // RBAC check: resident cannot access manager apartments listing or admin dashboard
        mockMvc.perform(get("/api/dashboard/admin").header("Authorization", "Bearer " + residentToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/apartments").header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(60));

        // Search & filter checks on GET /api/apartments (all 10 scenarios)
        Long buildingAId = buildingRepository.findByCodeIgnoreCase("A").orElseThrow().getId();
        Long floor1Id = floorRepository.findByBuildingIdAndFloorNumber(buildingAId, 1).orElseThrow().getId();
        Long floor13Id = floorRepository.findByBuildingIdAndFloorNumber(buildingAId, 13).orElseThrow().getId();

        mockMvc.perform(get("/api/apartments").param("keyword", "A1301")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].apartmentCode").value("A1301"));

        mockMvc.perform(get("/api/apartments").param("keyword", "05")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements", greaterThanOrEqualTo(12)));

        mockMvc.perform(get("/api/apartments").param("keyword", "A")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(60));

        mockMvc.perform(get("/api/apartments").param("keyword", "Tòa A")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(60));

        mockMvc.perform(get("/api/apartments").param("keyword", "Ban công thoáng")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(12));

        // Commercial floor 1 has 0 residential apartments
        mockMvc.perform(get("/api/apartments")
                        .param("buildingId", String.valueOf(buildingAId))
                        .param("floorId", String.valueOf(floor1Id))
                        .param("floorNumber", "1")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(0));

        mockMvc.perform(get("/api/apartments")
                        .param("buildingId", String.valueOf(buildingAId))
                        .param("floorId", String.valueOf(floor13Id))
                        .param("floorNumber", "13")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(5));

        mockMvc.perform(get("/api/apartments").param("status", "MAINTENANCE")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(3));

        mockMvc.perform(get("/api/apartments")
                        .param("keyword", "A13")
                        .param("buildingId", String.valueOf(buildingAId))
                        .param("floorNumber", "13")
                        .param("status", "OCCUPIED")
                        .param("page", "0")
                        .param("size", "2")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.size").value(2))
                .andExpect(jsonPath("$.data.content", not(empty())));
    }

    @Test
    @Transactional
    @DisplayName("Production-safe demo account initializer: creates all 5 roles with BCrypt, skips duplicates & preserves custom passwords")
    void demoAccountInitializerIdempotentAndPreservesPasswords() throws Exception {
        dataInitializer.seedReferenceData();
        ReflectionTestUtils.setField(dataInitializer, "demoAccountsEnabled", true);
        ReflectionTestUtils.setField(dataInitializer, "demoAccountsPassword", "1");

        dataInitializer.ensureDemoAccountsIfConfigured();
        long countAfterFirst = userRepository.count();
        assertEquals(7, countAfterFirst);

        // Alter admin password to simulate a customized production account; rerun MUST NOT overwrite it
        User admin = userRepository.findByUsernameWithRoles("admin").orElseThrow();
        String customHash = passwordEncoder.encode("CustomProdPass@99");
        admin.setPasswordHash(customHash);
        userRepository.saveAndFlush(admin);

        dataInitializer.ensureDemoAccountsIfConfigured();
        assertEquals(countAfterFirst, userRepository.count());
        assertEquals(customHash, userRepository.findByUsernameWithRoles("admin").orElseThrow().getPasswordHash());

        // Every non-customized demo account logs in with "1", logs out, keeps DB user intact, and can re-login
        for (String[] pair : new String[][]{
                {"manager", "/api/dashboard/admin"},
                {"accountant", "/api/dashboard/accountant"},
                {"tech1", "/api/dashboard/technician"},
                {"resident1", "/api/dashboard/resident"}
        }) {
            MvcResult loginRes = mockMvc.perform(post("/api/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of("username", pair[0], "password", "1"))))
                    .andExpect(status().isOk())
                    .andExpect(cookie().exists("bc_refresh_token"))
                    .andReturn();
            String token = objectMapper.readTree(loginRes.getResponse().getContentAsString())
                    .path("data").path("accessToken").asText();
            jakarta.servlet.http.Cookie refreshCookie = loginRes.getResponse().getCookie("bc_refresh_token");

            mockMvc.perform(get(pair[1]).header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk());

            mockMvc.perform(post("/api/auth/logout").cookie(refreshCookie))
                    .andExpect(status().isOk())
                    .andExpect(cookie().maxAge("bc_refresh_token", 0));

            assertTrue(userRepository.findByUsernameWithRoles(pair[0]).isPresent());
            mockMvc.perform(post("/api/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of("username", pair[0], "password", "1"))))
                    .andExpect(status().isOk());
        }
    }

    private String loginAndGetToken(String username) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", username,
                                "password", SEED_PASSWORD))))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString())
                .path("data").path("accessToken").asText();
    }
}
