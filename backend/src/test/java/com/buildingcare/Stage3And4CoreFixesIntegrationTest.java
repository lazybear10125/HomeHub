package com.buildingcare;

import com.buildingcare.config.PostgresSchemaHardener;
import com.buildingcare.entity.*;
import com.buildingcare.entity.enums.*;
import com.buildingcare.exception.BusinessException;
import com.buildingcare.repository.*;
import com.buildingcare.security.CustomUserDetails;
import com.buildingcare.security.JwtService;
import com.buildingcare.service.FileStorageService;
import com.buildingcare.service.NotificationService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpEntity;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:stage3_4_test;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_UPPER=false"
})
class Stage3And4CoreFixesIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;
    @Autowired private NotificationService notificationService;

    @Autowired private RoleRepository roleRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordResetTokenRepository passwordResetTokenRepository;
    @Autowired private RefreshTokenRepository refreshTokenRepository;
    @Autowired private BuildingRepository buildingRepository;
    @Autowired private FloorRepository floorRepository;
    @Autowired private ApartmentRepository apartmentRepository;
    @Autowired private ResidentRepository residentRepository;
    @Autowired private ApartmentOwnerRepository apartmentOwnerRepository;
    @Autowired private ApartmentResidentRepository apartmentResidentRepository;
    @Autowired private ResidencyRelationshipLogRepository relationshipLogRepository;
    @Autowired private ResidencyDocumentRepository residencyDocumentRepository;
    @Autowired private ResidencyRequestRepository residencyRequestRepository;
    @Autowired private ResidentInvitationRepository residentInvitationRepository;
    @Autowired private InvoiceRepository invoiceRepository;
    @Autowired private PaymentRepository paymentRepository;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private ActivityLogRepository activityLogRepository;
    @Autowired private ComplaintAttachmentRepository attachmentRepository;
    @Autowired private ComplaintStatusHistoryRepository historyRepository;
    @Autowired private ComplaintAssignmentRepository assignmentRepository;
    @Autowired private ComplaintRepository complaintRepository;

    private User adminUser;
    private User managerUser;
    private User accountantUser;
    private User techUser;
    private User residentUser;
    private Building buildingA;
    private Floor floor1;
    private Apartment apt101;
    private Resident resident1;

    @BeforeEach
    void setUp() {
        notificationRepository.deleteAll();
        activityLogRepository.deleteAll();
        passwordResetTokenRepository.deleteAll();
        refreshTokenRepository.deleteAll();
        paymentRepository.deleteAll();
        invoiceRepository.deleteAll();
        historyRepository.deleteAll();
        attachmentRepository.deleteAll();
        assignmentRepository.deleteAll();
        complaintRepository.deleteAll();
        residencyDocumentRepository.deleteAll();
        residencyRequestRepository.deleteAll();
        residentInvitationRepository.deleteAll();
        relationshipLogRepository.deleteAll();
        apartmentOwnerRepository.deleteAll();
        apartmentResidentRepository.deleteAll();
        residentRepository.deleteAll();
        apartmentRepository.deleteAll();
        floorRepository.deleteAll();
        buildingRepository.deleteAll();
        userRepository.deleteAll();

        adminUser = createUser("s34_adm", "0933000001", RoleCode.ADMIN);
        managerUser = createUser("s34_mgr", "0933000002", RoleCode.MANAGER);
        accountantUser = createUser("s34_acc", "0933000003", RoleCode.ACCOUNTANT);
        techUser = createUser("s34_tech", "0933000004", RoleCode.TECHNICIAN);
        residentUser = createUser("s34_res", "0933000005", RoleCode.RESIDENT);

        buildingA = buildingRepository.save(Building.builder().code("A").name("Tòa A").status("ACTIVE").build());
        floor1 = floorRepository.save(Floor.builder().building(buildingA).floorNumber(1).name("Tầng 1").status("ACTIVE").build());
        apt101 = apartmentRepository.save(Apartment.builder()
                .building(buildingA).floor(floor1).floorNumber(1).apartmentNumber("01").apartmentCode("A0101")
                .area(new BigDecimal("70.00")).roomCount(2).status(ApartmentStatus.OCCUPIED).build());

        resident1 = residentRepository.save(Resident.builder()
                .user(residentUser)
                .fullName("Nguyễn Cư Dân")
                .email(residentUser.getEmail())
                .phone(residentUser.getPhone())
                .idCardNumber(null) // Null CCCD intentionally to verify updateResident NPE fix
                .status("ACTIVE")
                .build());
        apartmentResidentRepository.save(ApartmentResident.builder()
                .apartment(apt101).resident(resident1)
                .relationshipType(RelationshipType.TENANT)
                .startDate(LocalDate.now().minusMonths(2))
                .primaryResident(true).active(true).build());
    }

    @Test
    @DisplayName("Magic bytes check rejects spoofed uploads and Cloudinary storage persists images and protected docs")
    void uploadHardeningAndCloudinaryPersistence() throws Exception {
        MockMultipartFile spoofedPng = new MockMultipartFile(
                "file", "evil.png", "image/png", "<script>alert(1)</script>".getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(multipart("/api/files/upload")
                        .file(spoofedPng)
                        .header("Authorization", "Bearer " + tokenFor(residentUser)))
                .andExpect(status().isBadRequest());

        byte[] realPngHeader = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x00};
        MockMultipartFile validPng = new MockMultipartFile("file", "photo.png", "image/png", realPngHeader);
        mockMvc.perform(multipart("/api/files/upload")
                        .file(validPng)
                        .header("Authorization", "Bearer " + tokenFor(residentUser)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.url", startsWith("/uploads/")));

        RestTemplate mockRestTemplate = mock(RestTemplate.class);
        when(mockRestTemplate.postForEntity(
                eq("https://api.cloudinary.com/v1_1/demo-cloud/auto/upload"),
                any(HttpEntity.class),
                eq(Map.class)))
                .thenReturn(ResponseEntity.ok(Map.of(
                        "public_id", "buildingcare-private/doc1",
                        "resource_type", "raw",
                        "secure_url", "https://res.cloudinary.com/demo-cloud/raw/upload/doc1.pdf")));
        when(mockRestTemplate.getForEntity(
                org.mockito.ArgumentMatchers.contains("/raw/download?"),
                eq(byte[].class)))
                .thenReturn(ResponseEntity.ok("%PDF-1.4 cloud content".getBytes(StandardCharsets.UTF_8)));

        FileStorageService cloudService = new FileStorageService() {
            @Override
            protected RestTemplate buildRestTemplate() {
                return mockRestTemplate;
            }
        };
        ReflectionTestUtils.setField(cloudService, "cloudinaryCloudName", "demo-cloud");
        ReflectionTestUtils.setField(cloudService, "cloudinaryApiKey", "key");
        ReflectionTestUtils.setField(cloudService, "cloudinaryApiSecret", "secret");
        ReflectionTestUtils.setField(cloudService, "maxSizeBytes", 5242880L);

        MockMultipartFile fakePdf = new MockMultipartFile("file", "contract.pdf", "application/pdf", "<html>not pdf</html>".getBytes());
        assertThrows(BusinessException.class, () -> cloudService.storeProtectedResidencyDocument(fakePdf));

        MockMultipartFile realPdf = new MockMultipartFile("file", "contract.pdf", "application/pdf", "%PDF-1.4 valid".getBytes());
        FileStorageService.StoredProtectedFile stored = cloudService.storeProtectedResidencyDocument(realPdf);
        assertEquals("cloudinary-auth://raw/buildingcare-private/doc1", stored.storedPath());

        Resource downloaded = cloudService.loadProtectedResidencyDocument(stored.storedPath());
        assertEquals("%PDF-1.4 cloud content", new String(downloaded.getInputStream().readAllBytes(), StandardCharsets.UTF_8));
    }

    @Test
    @DisplayName("PostgreSQL V1 migration parses cleanly and soft-deleted apartment codes can be recreated")
    void postgresMigrationAndSoftDeleteApartmentReuse() throws Exception {
        ClassPathResource pgSql = new ClassPathResource("db/migration/postgresql/V1__constraints_and_indexes.sql");
        String sql = pgSql.getContentAsString(StandardCharsets.UTF_8);
        List<String> statements = PostgresSchemaHardener.splitSqlStatements(sql);
        assertTrue(statements.stream().anyMatch(s -> s.contains("uk_apartments_code_active")));
        assertTrue(statements.stream().anyMatch(s -> s.contains("uk_complaint_assignments_current")));
        assertTrue(statements.stream().anyMatch(s -> s.contains("uk_vehicles_plate_active")));

        // Commercial floor (1-4) must be rejected when creating residential apartments
        mockMvc.perform(post("/api/apartments")
                        .header("Authorization", "Bearer " + tokenFor(adminUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "buildingId", buildingA.getId(),
                                "floorNumber", 3,
                                "apartmentNumber", "99",
                                "area", 65,
                                "roomCount", 2
                        ))))
                .andExpect(status().isBadRequest());

        // Floor zone policy: floor < 5 cannot be RESIDENTIAL, floor >= 5 cannot be COMMERCIAL
        mockMvc.perform(post("/api/floors")
                        .header("Authorization", "Bearer " + tokenFor(adminUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "buildingId", buildingA.getId(),
                                "floorNumber", 2,
                                "name", "Tầng 02",
                                "zoneType", "RESIDENTIAL"
                        ))))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post("/api/floors")
                        .header("Authorization", "Bearer " + tokenFor(adminUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "buildingId", buildingA.getId(),
                                "floorNumber", 18,
                                "name", "Tầng 18",
                                "zoneType", "COMMERCIAL"
                        ))))
                .andExpect(status().isBadRequest());

        MvcResult createdRes = mockMvc.perform(post("/api/apartments")
                        .header("Authorization", "Bearer " + tokenFor(adminUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "buildingId", buildingA.getId(),
                                "floorNumber", 5,
                                "apartmentNumber", "99",
                                "area", 65,
                                "roomCount", 2
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.apartmentCode").value("A0599"))
                .andReturn();
        long apt99Id = objectMapper.readTree(createdRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        mockMvc.perform(delete("/api/apartments/" + apt99Id)
                        .header("Authorization", "Bearer " + tokenFor(adminUser)))
                .andExpect(status().isOk());

        // Recreate exact same slot & code after soft delete
        mockMvc.perform(post("/api/apartments")
                        .header("Authorization", "Bearer " + tokenFor(adminUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "buildingId", buildingA.getId(),
                                "floorNumber", 5,
                                "apartmentNumber", "99",
                                "area", 72,
                                "roomCount", 2
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.apartmentCode").value("A0599"));
    }

    @Test
    @DisplayName("Read endpoint RBAC, ChangePassword policy, updateResident null CCCD, User-Resident sync, and OWNER assignment")
    void authorizationAndCoreUserResidentFlows() throws Exception {
        // RBAC checks
        mockMvc.perform(get("/api/buildings")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/payment-accounts")
                        .header("Authorization", "Bearer " + tokenFor(techUser)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/apartments/directory")
                        .header("Authorization", "Bearer " + tokenFor(techUser)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/payment-accounts")
                        .header("Authorization", "Bearer " + tokenFor(residentUser)))
                .andExpect(status().isOk());

        // ChangePassword enforces strong policy
        mockMvc.perform(post("/api/auth/change-password")
                        .header("Authorization", "Bearer " + tokenFor(residentUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "currentPassword", "SecretPass123",
                                "newPassword", "123456"
                        ))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/auth/change-password")
                        .header("Authorization", "Bearer " + tokenFor(residentUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "currentPassword", "SecretPass123",
                                "newPassword", "NewStrongPass123"
                        ))))
                .andExpect(status().isOk());

        // updateResident when existing DB resident has idCardNumber == null previously threw NPE -> now 200 OK
        mockMvc.perform(put("/api/residents/" + resident1.getId())
                        .header("Authorization", "Bearer " + tokenFor(managerUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", "Nguyễn Cư Dân Updated",
                                "idCardNumber", "079099000123",
                                "phone", "0933000005",
                                "email", residentUser.getEmail(),
                                "userId", residentUser.getId()
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.fullName").value("Nguyễn Cư Dân Updated"))
                .andExpect(jsonPath("$.data.idCardNumber").value("079099000123"));

        // Admin creates RESIDENT user -> Resident auto-created & synced on update/lock
        MvcResult userCreated = mockMvc.perform(post("/api/users")
                        .header("Authorization", "Bearer " + tokenFor(adminUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", "new_res_sync",
                                "password", "StrongPass123",
                                "fullName", "Cư Dân Mới",
                                "email", "new_res_sync@buildingcare.test",
                                "phone", "0933999888",
                                "roles", List.of("RESIDENT")
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        long syncedUserId = objectMapper.readTree(userCreated.getResponse().getContentAsString())
                .path("data").path("id").asLong();
        Resident syncedResident = residentRepository.findByUserIdAndDeletedAtIsNull(syncedUserId).orElseThrow();
        assertEquals("Cư Dân Mới", syncedResident.getFullName());

        mockMvc.perform(put("/api/users/" + syncedUserId)
                        .header("Authorization", "Bearer " + tokenFor(adminUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", "Cư Dân Đã Đồng Bộ",
                                "email", "new_res_sync@buildingcare.test",
                                "phone", "0933999777"
                        ))))
                .andExpect(status().isOk());
        Resident afterUpdate = residentRepository.findByUserIdAndDeletedAtIsNull(syncedUserId).orElseThrow();
        assertEquals("Cư Dân Đã Đồng Bộ", afterUpdate.getFullName());
        assertEquals("0933999777", afterUpdate.getPhone());

        // assignResidentToApartment with OWNER creates ApartmentOwner + RelationshipLog
        Apartment apt102 = apartmentRepository.save(Apartment.builder()
                .building(buildingA).floor(floor1).floorNumber(1).apartmentNumber("02").apartmentCode("A0102")
                .area(new BigDecimal("80.00")).roomCount(3).status(ApartmentStatus.EMPTY).build());
        mockMvc.perform(post("/api/residents/assign")
                        .header("Authorization", "Bearer " + tokenFor(managerUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "apartmentId", apt102.getId(),
                                "residentId", syncedResident.getId(),
                                "relationshipType", "OWNER",
                                "startDate", LocalDate.now().toString(),
                                "primaryResident", true
                        ))))
                .andExpect(status().isOk());
        assertTrue(apartmentOwnerRepository.existsByApartmentIdAndResidentIdAndActiveTrue(apt102.getId(), syncedResident.getId()));
        assertFalse(relationshipLogRepository.findByApartmentIdWithDetails(apt102.getId()).isEmpty());

        // Offline activation link lets offline resident set password and log in
        MvcResult actRes = mockMvc.perform(post("/api/residents/" + syncedResident.getId() + "/send-activation")
                        .header("Authorization", "Bearer " + tokenFor(managerUser)))
                .andExpect(status().isOk())
                .andReturn();
        String activationLink = objectMapper.readTree(actRes.getResponse().getContentAsString())
                .path("data").path("activationLink").asText();
        assertTrue(activationLink.contains("token="));
        String tokenParam = activationLink.substring(activationLink.indexOf("token=") + 6);

        mockMvc.perform(post("/api/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "token", tokenParam,
                                "newPassword", "OfflinePass123",
                                "confirmPassword", "OfflinePass123"
                        ))))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Finance pending payment cap, <1000 final balance payment, OVERDUE preservation, double-confirm lock & notification truncation")
    void financeSafetyAndNotificationTruncation() throws Exception {
        Invoice overdueInv = invoiceRepository.save(Invoice.builder()
                .invoiceCode("INV-STAGE4-01")
                .apartment(apt101)
                .billingMonth(1)
                .billingYear(2026)
                .dueDate(LocalDate.now().minusDays(5))
                .totalAmount(new BigDecimal("10500.00"))
                .paidAmount(BigDecimal.ZERO)
                .remainingAmount(new BigDecimal("10500.00"))
                .status(InvoiceStatus.OVERDUE)
                .createdBy(accountantUser)
                .build());

        // Partial payment 10000 -> leaves 500đ remaining and keeps OVERDUE status
        MvcResult p1Res = mockMvc.perform(post("/api/payments")
                        .header("Authorization", "Bearer " + tokenFor(residentUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "invoiceId", overdueInv.getId(),
                                "amount", 10000,
                                "paymentMethod", "BANK_TRANSFER",
                                "transactionReference", "TX-S4-01"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        long p1Id = objectMapper.readTree(p1Res.getResponse().getContentAsString()).path("data").path("id").asLong();

        // Duplicate pending payment exceeding remaining balance (pending 10000 + 2000 > 10500) -> 400
        mockMvc.perform(post("/api/payments")
                        .header("Authorization", "Bearer " + tokenFor(residentUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "invoiceId", overdueInv.getId(),
                                "amount", 2000,
                                "paymentMethod", "BANK_TRANSFER",
                                "transactionReference", "TX-S4-DUP"
                        ))))
                .andExpect(status().isBadRequest());

        // Confirm p1 -> status stays OVERDUE (not PARTIALLY_PAID), second confirm returns 409 Conflict
        mockMvc.perform(post("/api/payments/" + p1Id + "/confirm")
                        .header("Authorization", "Bearer " + tokenFor(accountantUser)))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/payments/" + p1Id + "/confirm")
                        .header("Authorization", "Bearer " + tokenFor(accountantUser)))
                .andExpect(status().isConflict());

        Invoice afterP1 = invoiceRepository.findById(overdueInv.getId()).orElseThrow();
        assertEquals(InvoiceStatus.OVERDUE, afterP1.getStatus());
        assertEquals(0, new BigDecimal("500.00").compareTo(afterP1.getRemainingAmount()));

        // Partial payment < 1000 (400đ when remaining is 500đ) is rejected, exact remaining 500đ succeeds -> PAID
        mockMvc.perform(post("/api/payments")
                        .header("Authorization", "Bearer " + tokenFor(residentUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "invoiceId", overdueInv.getId(),
                                "amount", 400,
                                "paymentMethod", "BANK_TRANSFER"
                        ))))
                .andExpect(status().isBadRequest());

        MvcResult p2Res = mockMvc.perform(post("/api/payments")
                        .header("Authorization", "Bearer " + tokenFor(residentUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "invoiceId", overdueInv.getId(),
                                "amount", 500,
                                "paymentMethod", "BANK_TRANSFER",
                                "transactionReference", "TX-S4-02"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        long p2Id = objectMapper.readTree(p2Res.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(post("/api/payments/" + p2Id + "/confirm")
                        .header("Authorization", "Bearer " + tokenFor(accountantUser)))
                .andExpect(status().isOk());
        Invoice paid = invoiceRepository.findById(overdueInv.getId()).orElseThrow();
        assertEquals(InvoiceStatus.PAID, paid.getStatus());
        assertEquals(0, BigDecimal.ZERO.compareTo(paid.getRemainingAmount()));

        // Long notification content (> 500 chars) & title (> 200 chars) are safely truncated instead of throwing DB error
        notificationService.notifyUser(residentUser, "T".repeat(250), "C".repeat(700),
                NotificationType.SYSTEM, "TEST", 1L);
        List<Notification> savedNotifs = notificationRepository.findByUserIdOrderByCreatedAtDesc(
                residentUser.getId(), org.springframework.data.domain.PageRequest.of(0, 5)).getContent();
        assertFalse(savedNotifs.isEmpty());
        assertTrue(savedNotifs.get(0).getTitle().length() <= 200);
        assertTrue(savedNotifs.get(0).getContent().length() <= 500);
    }

    private User createUser(String username, String phone, RoleCode roleCode) {
        User user = User.builder()
                .username(username)
                .passwordHash(passwordEncoder.encode("SecretPass123"))
                .fullName("User " + username)
                .email(username + "@buildingcare.test")
                .phone(phone)
                .status(UserStatus.ACTIVE)
                .build();
        Role role = roleRepository.findByCode(roleCode).orElseThrow();
        user.getUserRoles().add(UserRole.builder().user(user).role(role).build());
        return userRepository.save(user);
    }

    private String tokenFor(User user) {
        User loaded = userRepository.findByUsernameWithRoles(user.getUsername()).orElseThrow();
        return jwtService.generateAccessToken(new CustomUserDetails(loaded));
    }
}
