package com.buildingcare;

import com.buildingcare.entity.*;
import com.buildingcare.entity.enums.*;
import com.buildingcare.repository.*;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Date;
import java.util.Map;
import java.util.Set;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class BuildingCareIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private RoleRepository roleRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private RefreshTokenRepository refreshTokenRepository;
    @Autowired private FloorRepository floorRepository;
    @Autowired private ApartmentRepository apartmentRepository;
    @Autowired private ResidentRepository residentRepository;
    @Autowired private ApartmentResidentRepository apartmentResidentRepository;
    @Autowired private VehicleRepository vehicleRepository;
    @Autowired private ComplaintCategoryRepository categoryRepository;
    @Autowired private ComplaintRepository complaintRepository;
    @Autowired private ComplaintAssignmentRepository assignmentRepository;
    @Autowired private ComplaintCommentRepository commentRepository;
    @Autowired private ComplaintStatusHistoryRepository historyRepository;
    @Autowired private ComplaintRatingRepository ratingRepository;
    @Autowired private FeeTypeRepository feeTypeRepository;
    @Autowired private InvoiceRepository invoiceRepository;
    @Autowired private PaymentRepository paymentRepository;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private ActivityLogRepository activityLogRepository;

    @Value("${app.jwt.secret}")
    private String jwtSecret;

    private User adminUser, managerUser, accountantUser, tech1User, tech2User, resident1User, resident2User, lockedUser;
    private Apartment apt101, apt201;
    private Resident res1, res2;
    private ComplaintCategory catTech;
    private FeeType mgmtFee;

    @BeforeEach
    void setUp() {
        notificationRepository.deleteAll();
        activityLogRepository.deleteAll();
        paymentRepository.deleteAll();
        invoiceRepository.deleteAll();
        ratingRepository.deleteAll();
        historyRepository.deleteAll();
        commentRepository.deleteAll();
        assignmentRepository.deleteAll();
        complaintRepository.deleteAll();
        vehicleRepository.deleteAll();
        apartmentResidentRepository.deleteAll();
        residentRepository.deleteAll();
        apartmentRepository.deleteAll();
        floorRepository.deleteAll();
        refreshTokenRepository.deleteAll();
        userRepository.deleteAll();

        adminUser = createUser("admin", RoleCode.ADMIN, UserStatus.ACTIVE);
        managerUser = createUser("manager", RoleCode.MANAGER, UserStatus.ACTIVE);
        accountantUser = createUser("accountant", RoleCode.ACCOUNTANT, UserStatus.ACTIVE);
        tech1User = createUser("tech1", RoleCode.TECHNICIAN, UserStatus.ACTIVE);
        tech2User = createUser("tech2", RoleCode.TECHNICIAN, UserStatus.ACTIVE);
        resident1User = createUser("resident1", RoleCode.RESIDENT, UserStatus.ACTIVE);
        resident2User = createUser("resident2", RoleCode.RESIDENT, UserStatus.ACTIVE);
        lockedUser = createUser("locked_user", RoleCode.RESIDENT, UserStatus.LOCKED);

        Floor f1 = floorRepository.save(Floor.builder().floorNumber(1).name("Tầng 1").build());
        apt101 = apartmentRepository.save(Apartment.builder()
                .floor(f1).apartmentCode("A101").area(new BigDecimal("70.00")).roomCount(2).status(ApartmentStatus.OCCUPIED).build());
        apt201 = apartmentRepository.save(Apartment.builder()
                .floor(f1).apartmentCode("A201").area(new BigDecimal("85.00")).roomCount(3).status(ApartmentStatus.OCCUPIED).build());

        res1 = residentRepository.save(Resident.builder()
                .user(resident1User).fullName("Cư dân 1").idCardNumber("001000000001").phone("0901111111").build());
        res2 = residentRepository.save(Resident.builder()
                .user(resident2User).fullName("Cư dân 2").idCardNumber("001000000002").phone("0902222222").build());

        apartmentResidentRepository.save(ApartmentResident.builder()
                .apartment(apt101).resident(res1).relationshipType(RelationshipType.OWNER)
                .startDate(LocalDate.now().minusMonths(1)).primaryResident(true).active(true).build());
        apartmentResidentRepository.save(ApartmentResident.builder()
                .apartment(apt201).resident(res2).relationshipType(RelationshipType.OWNER)
                .startDate(LocalDate.now().minusMonths(1)).primaryResident(true).active(true).build());

        catTech = categoryRepository.findByCode("TECHNICAL").orElseThrow();
        mgmtFee = feeTypeRepository.findByCode("MANAGEMENT_FEE").orElseThrow();
    }

    private User createUser(String username, RoleCode roleCode, UserStatus status) {
        User u = User.builder()
                .username(username)
                .passwordHash(passwordEncoder.encode("Secret@123"))
                .fullName(username.toUpperCase())
                .email(username + "@test.local")
                .status(status)
                .build();
        Role role = roleRepository.findByCode(roleCode).orElseThrow();
        u.setUserRoles(Set.of(UserRole.builder().user(u).role(role).build()));
        return userRepository.save(u);
    }

    private String loginAndGetToken(String username) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("username", username, "password", "Secret@123"))))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode root = objectMapper.readTree(res.getResponse().getContentAsString());
        return root.path("data").path("accessToken").asText();
    }

    @Test
    @DisplayName("1-4. Auth: login success, wrong password, locked user, expired JWT")
    void authScenarios() throws Exception {
        // 1. Login success
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("username", "admin", "password", "Secret@123"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty());

        // 2. Wrong password
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("username", "admin", "password", "WrongPass"))))
                .andExpect(status().isUnauthorized());

        // 3. Locked user
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("username", "locked_user", "password", "Secret@123"))))
                .andExpect(status().isLocked());

        // 4. Expired JWT
        byte[] keyBytes = Decoders.BASE64.decode(jwtSecret);
        String expiredJwt = Jwts.builder()
                .subject("admin")
                .issuedAt(new Date(System.currentTimeMillis() - 100000))
                .expiration(new Date(System.currentTimeMillis() - 10000))
                .signWith(Keys.hmacShaKeyFor(keyBytes))
                .compact();
        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + expiredJwt))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("5-7, 19-21. RBAC and IDOR ownership isolation")
    void securityAndOwnershipIsolation() throws Exception {
        String resident1Token = loginAndGetToken("resident1");
        String resident2Token = loginAndGetToken("resident2");
        String tech1Token = loginAndGetToken("tech1");

        // 5. Wrong role access
        mockMvc.perform(get("/api/users")
                        .header("Authorization", "Bearer " + resident1Token))
                .andExpect(status().isForbidden());

        // 21. Non-admin cannot self-escalate roles
        mockMvc.perform(put("/api/users/" + resident1User.getId() + "/roles")
                        .header("Authorization", "Bearer " + resident1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("roles", Set.of("ADMIN")))))
                .andExpect(status().isForbidden());

        // 6. Resident1 cannot view Apartment 201
        mockMvc.perform(get("/api/apartments/" + apt201.getId())
                        .header("Authorization", "Bearer " + resident1Token))
                .andExpect(status().isForbidden());

        // 7. Resident1 creates complaint; Resident2 cannot view it
        MvcResult createCompRes = mockMvc.perform(post("/api/complaints")
                        .header("Authorization", "Bearer " + resident1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "apartmentId", apt101.getId(),
                                "categoryId", catTech.getId(),
                                "title", "Cửa ban công bị kẹt",
                                "description", "Không đóng chặt được"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        long complaintId = objectMapper.readTree(createCompRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        mockMvc.perform(get("/api/complaints/" + complaintId)
                        .header("Authorization", "Bearer " + resident2Token))
                .andExpect(status().isForbidden());

        // 19. Invoice created for apt201; Resident1 cannot view it
        String accountantToken = loginAndGetToken("accountant");
        MvcResult invRes = mockMvc.perform(post("/api/invoices")
                        .header("Authorization", "Bearer " + accountantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "apartmentId", apt201.getId(),
                                "billingMonth", 12,
                                "billingYear", 2026
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        long invoiceId = objectMapper.readTree(invRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        mockMvc.perform(get("/api/invoices/" + invoiceId)
                        .header("Authorization", "Bearer " + resident1Token))
                .andExpect(status().isForbidden());

        // 20. Notification belonging to resident2 cannot be marked read by tech1
        Notification notif = notificationRepository.save(Notification.builder()
                .user(resident2User).title("Thông báo riêng").content("Nội dung").type(NotificationType.SYSTEM).build());
        mockMvc.perform(patch("/api/notifications/" + notif.getId() + "/read")
                        .header("Authorization", "Bearer " + tech1Token))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("8-15. Complaint end-to-end workflow, invalid transitions, technician isolation, rating")
    void complaintFullLifecycle() throws Exception {
        String resident1Token = loginAndGetToken("resident1");
        String managerToken = loginAndGetToken("manager");
        String tech1Token = loginAndGetToken("tech1");
        String tech2Token = loginAndGetToken("tech2");

        // 9. Missing required fields -> 400
        mockMvc.perform(post("/api/complaints")
                        .header("Authorization", "Bearer " + resident1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "apartmentId", apt101.getId(),
                                "categoryId", catTech.getId(),
                                "title", ""
                        ))))
                .andExpect(status().isBadRequest());

        // 8. Valid complaint -> PENDING
        MvcResult createRes = mockMvc.perform(post("/api/complaints")
                        .header("Authorization", "Bearer " + resident1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "apartmentId", apt101.getId(),
                                "categoryId", catTech.getId(),
                                "title", "Hỏng đèn hành lang",
                                "description", "Đèn nhấp nháy liên tục",
                                "priority", "HIGH"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andReturn();
        long complaintId = objectMapper.readTree(createRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // Resident cannot close complaint
        mockMvc.perform(post("/api/complaints/" + complaintId + "/close")
                        .header("Authorization", "Bearer " + resident1Token))
                .andExpect(status().isForbidden());

        // 10. Manager confirms
        mockMvc.perform(post("/api/complaints/" + complaintId + "/confirm")
                        .header("Authorization", "Bearer " + managerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("note", "Đã tiếp nhận"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CONFIRMED"));

        // 11. Manager assigns tech1
        MvcResult assignRes = mockMvc.perform(post("/api/complaint-assignments")
                        .header("Authorization", "Bearer " + managerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "complaintId", complaintId,
                                "technicianId", tech1User.getId(),
                                "note", "Xử lý trong ngày"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        long assignmentId = objectMapper.readTree(assignRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // 13. Tech2 cannot touch tech1's job -> 403
        mockMvc.perform(patch("/api/complaints/" + complaintId + "/status")
                        .header("Authorization", "Bearer " + tech2Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "IN_PROGRESS"))))
                .andExpect(status().isForbidden());

        // 15. Tech1 cannot skip IN_PROGRESS directly to RESOLVED -> 400
        mockMvc.perform(patch("/api/complaints/" + complaintId + "/status")
                        .header("Authorization", "Bearer " + tech1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "RESOLVED"))))
                .andExpect(status().isBadRequest());

        // 12. Tech1 accepts and moves ASSIGNED -> IN_PROGRESS -> RESOLVED
        mockMvc.perform(post("/api/complaint-assignments/" + assignmentId + "/accept")
                        .header("Authorization", "Bearer " + tech1Token))
                .andExpect(status().isOk());

        mockMvc.perform(patch("/api/complaints/" + complaintId + "/status")
                        .header("Authorization", "Bearer " + tech1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("status", "IN_PROGRESS", "note", "Đang thay bóng"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("IN_PROGRESS"));

        mockMvc.perform(patch("/api/complaints/" + complaintId + "/status")
                        .header("Authorization", "Bearer " + tech1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "status", "RESOLVED",
                                "resolutionSummary", "Đã thay bóng LED mới"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("RESOLVED"));

        // 14. Manager closes complaint
        mockMvc.perform(post("/api/complaints/" + complaintId + "/close")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CLOSED"));

        // Resident rates closed complaint
        mockMvc.perform(post("/api/complaint-ratings")
                        .header("Authorization", "Bearer " + resident1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "complaintId", complaintId,
                                "rating", 5,
                                "feedback", "Xử lý nhanh gọn"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.rating").value(5));
    }

    @Test
    @DisplayName("16-18, 22-23. Invoices, payments, upload validation, not found")
    void financeUploadAndNotFound() throws Exception {
        String accountantToken = loginAndGetToken("accountant");
        String resident1Token = loginAndGetToken("resident1");

        // 16. Create invoice and block duplicate for same apartment + month/year
        MvcResult invRes = mockMvc.perform(post("/api/invoices")
                        .header("Authorization", "Bearer " + accountantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "apartmentId", apt101.getId(),
                                "billingMonth", 11,
                                "billingYear", 2026
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.totalAmount").value(890000.0))
                .andReturn();
        long invoiceId = objectMapper.readTree(invRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        mockMvc.perform(post("/api/invoices")
                        .header("Authorization", "Bearer " + accountantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "apartmentId", apt101.getId(),
                                "billingMonth", 11,
                                "billingYear", 2026
                        ))))
                .andExpect(status().isConflict());

        // 17. Payment exceeding remaining debt -> 400
        mockMvc.perform(post("/api/payments")
                        .header("Authorization", "Bearer " + resident1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "invoiceId", invoiceId,
                                "amount", 9999999,
                                "paymentMethod", "BANK_TRANSFER"
                        ))))
                .andExpect(status().isBadRequest());

        // Resident submits valid BANK_TRANSFER -> stays PENDING, invoice still UNPAID
        MvcResult payRes = mockMvc.perform(post("/api/payments")
                        .header("Authorization", "Bearer " + resident1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "invoiceId", invoiceId,
                                "amount", 890000,
                                "paymentMethod", "BANK_TRANSFER",
                                "transactionReference", "VCB-TX-998877"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andReturn();
        long paymentId = objectMapper.readTree(payRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // 18. Accountant confirms payment -> invoice becomes PAID; confirming again -> 409
        mockMvc.perform(post("/api/payments/" + paymentId + "/confirm")
                        .header("Authorization", "Bearer " + accountantToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CONFIRMED"));

        mockMvc.perform(post("/api/payments/" + paymentId + "/confirm")
                        .header("Authorization", "Bearer " + accountantToken))
                .andExpect(status().isConflict());

        mockMvc.perform(get("/api/invoices/" + invoiceId)
                        .header("Authorization", "Bearer " + resident1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PAID"));

        // 22. Invalid file upload (.exe) -> 400
        MockMultipartFile badFile = new MockMultipartFile(
                "file", "malware.exe", "application/octet-stream", "evil".getBytes());
        mockMvc.perform(multipart("/api/files/upload")
                        .file(badFile)
                        .header("Authorization", "Bearer " + resident1Token))
                .andExpect(status().isBadRequest());

        // 23. Non-existent entity -> 404
        mockMvc.perform(get("/api/apartments/999999")
                        .header("Authorization", "Bearer " + accountantToken))
                .andExpect(status().isNotFound());
    }
}
