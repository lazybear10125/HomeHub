package com.buildingcare;

import com.buildingcare.config.AiProperties;
import com.buildingcare.entity.*;
import com.buildingcare.entity.enums.*;
import com.buildingcare.repository.*;
import com.buildingcare.security.AiChatRateLimiter;
import com.buildingcare.security.CustomUserDetails;
import com.buildingcare.security.JwtService;
import com.buildingcare.service.ai.LlmProviderClient;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "app.ai.enabled=true",
        "app.ai.model=gemini-2.5-flash",
        "app.ai.rate-limit-max-requests=50"
})
class HomeHubAiServiceAndControllerTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;
    @Autowired private AiChatRateLimiter rateLimiter;

    @Autowired private RoleRepository roleRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private BuildingRepository buildingRepository;
    @Autowired private FloorRepository floorRepository;
    @Autowired private ApartmentRepository apartmentRepository;
    @Autowired private ResidentRepository residentRepository;
    @Autowired private ApartmentResidentRepository apartmentResidentRepository;
    @Autowired private ComplaintCategoryRepository categoryRepository;
    @Autowired private ComplaintRepository complaintRepository;
    @Autowired private ComplaintAssignmentRepository assignmentRepository;
    @Autowired private InvoiceRepository invoiceRepository;

    @MockitoBean
    private LlmProviderClient llmProviderClient;

    private User adminUser;
    private User managerUser;
    private User accountantUser;
    private User techAssignedUser;
    private User techOtherUser;
    private User resident1User;
    private User resident2User;
    private Complaint complaint;

    @BeforeEach
    void setUp() {
        rateLimiter.clear();
        reset(llmProviderClient);
        when(llmProviderClient.isConfigured()).thenReturn(true);

        assignmentRepository.deleteAll();
        complaintRepository.deleteAll();
        invoiceRepository.deleteAll();
        apartmentResidentRepository.deleteAll();
        residentRepository.deleteAll();
        apartmentRepository.deleteAll();
        floorRepository.deleteAll();
        buildingRepository.deleteAll();
        userRepository.deleteAll();

        adminUser = createUser("hhai_adm", RoleCode.ADMIN, "0912000001");
        managerUser = createUser("hhai_mgr", RoleCode.MANAGER, "0912000002");
        accountantUser = createUser("hhai_acc", RoleCode.ACCOUNTANT, "0912000003");
        techAssignedUser = createUser("hhai_tech1", RoleCode.TECHNICIAN, "0912000004");
        techOtherUser = createUser("hhai_tech2", RoleCode.TECHNICIAN, "0912000005");
        resident1User = createUser("hhai_res1", RoleCode.RESIDENT, "0912999888");
        resident2User = createUser("hhai_res2", RoleCode.RESIDENT, "0912777666");

        Building b = buildingRepository.save(Building.builder().code("B").name("Tòa B").status("ACTIVE").build());
        Floor f = floorRepository.save(Floor.builder().building(b).floorNumber(1).name("Tầng 1").status("ACTIVE").build());
        Apartment apt101 = apartmentRepository.save(Apartment.builder()
                .building(b).floor(f).floorNumber(1).apartmentNumber("01").apartmentCode("B0101")
                .area(BigDecimal.valueOf(70)).roomCount(2).status(ApartmentStatus.OCCUPIED).build());
        Apartment apt102 = apartmentRepository.save(Apartment.builder()
                .building(b).floor(f).floorNumber(1).apartmentNumber("02").apartmentCode("B0102")
                .area(BigDecimal.valueOf(75)).roomCount(2).status(ApartmentStatus.OCCUPIED).build());

        Resident r1 = createResident(resident1User, apt101);
        Resident r2 = createResident(resident2User, apt102);

        ComplaintCategory cat = categoryRepository.findByCode("UTILITIES")
                .orElseGet(() -> categoryRepository.save(
                        ComplaintCategory.builder().code("UTILITIES").name("Điện nước").active(true).build()));

        complaint = complaintRepository.save(Complaint.builder()
                .code("PA-TEST-001")
                .apartment(apt101)
                .resident(r1)
                .category(cat)
                .title("Rò rỉ nước dưới chậu rửa bếp")
                .description("Nước thấm xuống sàn từ ống xả chậu rửa bếp.")
                .locationDetail("Phòng bếp B0101")
                .priority(ComplaintPriority.MEDIUM)
                .status(ComplaintStatus.ASSIGNED)
                .build());

        complaintRepository.save(Complaint.builder()
                .code("PA-TEST-002")
                .apartment(apt102)
                .resident(r2)
                .category(cat)
                .title("Mất điện phòng ngủ cư dân khác")
                .description("Chi tiết riêng tư căn hộ B0102")
                .locationDetail("Phòng ngủ B0102")
                .priority(ComplaintPriority.HIGH)
                .status(ComplaintStatus.PENDING)
                .build());

        invoiceRepository.save(Invoice.builder()
                .invoiceCode("INV-B0101-TEST")
                .apartment(apt101)
                .billingMonth(12)
                .billingYear(2026)
                .totalAmount(new BigDecimal("1500000"))
                .paidAmount(BigDecimal.ZERO)
                .remainingAmount(new BigDecimal("1500000"))
                .status(InvoiceStatus.UNPAID)
                .dueDate(LocalDate.now().plusDays(10))
                .createdBy(accountantUser)
                .build());

        invoiceRepository.save(Invoice.builder()
                .invoiceCode("INV-B0102-SECRET")
                .apartment(apt102)
                .billingMonth(12)
                .billingYear(2026)
                .totalAmount(new BigDecimal("9900000"))
                .paidAmount(BigDecimal.ZERO)
                .remainingAmount(new BigDecimal("9900000"))
                .status(InvoiceStatus.OVERDUE)
                .dueDate(LocalDate.now().minusDays(2))
                .createdBy(accountantUser)
                .build());

        assignmentRepository.save(ComplaintAssignment.builder()
                .complaint(complaint)
                .technician(techAssignedUser)
                .assignedBy(managerUser)
                .current(true)
                .status(AssignmentStatus.ASSIGNED)
                .build());
    }

    @Test
    @DisplayName("Missing Gemini API key returns safe status=false and 503 without HTTP 500")
    void handlesMissingApiKeySafelyWithout500() throws Exception {
        when(llmProviderClient.isConfigured()).thenReturn(false);
        String mgrToken = tokenFor(managerUser);

        mockMvc.perform(get("/api/ai/assistant/status")
                        .header("Authorization", "Bearer " + mgrToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.available").value(false))
                .andExpect(jsonPath("$.data.model").value(""));

        mockMvc.perform(post("/api/ai/assistant/ask")
                        .header("Authorization", "Bearer " + mgrToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"Hạn đóng phí là bao nhiêu ngày?\"}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message", containsString("GEMINI_API_KEY")));

        mockMvc.perform(post("/api/ai/assistant/complaints/" + complaint.getId() + "/analyze")
                        .header("Authorization", "Bearer " + mgrToken))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @DisplayName("Complaint analysis enforces RBAC, protects resident PII, strips XSS and never mutates complaint")
    void complaintAnalysisRbacAndAdvisoryOnly() throws Exception {
        mockMvc.perform(post("/api/ai/assistant/complaints/" + complaint.getId() + "/analyze"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/ai/assistant/complaints/" + complaint.getId() + "/analyze")
                        .header("Authorization", "Bearer " + tokenFor(resident1User)))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/ai/assistant/complaints/" + complaint.getId() + "/analyze")
                        .header("Authorization", "Bearer " + tokenFor(accountantUser)))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/ai/assistant/complaints/" + complaint.getId() + "/analyze")
                        .header("Authorization", "Bearer " + tokenFor(techOtherUser)))
                .andExpect(status().isForbidden());

        when(llmProviderClient.generateStructuredJson(any())).thenReturn("""
                {
                  "categoryClassification": "Nước",
                  "suggestedCategoryCode": "UTILITIES",
                  "suggestedPriority": "HIGH",
                  "priorityReason": "Nguy cơ thấm dột tầng dưới",
                  "summary": "Rò rỉ ống xả bồn rửa bếp <script>alert(1)</script>",
                  "suggestedResolution": "Kiểm tra xi-phông và thay gioăng cao su.",
                  "suggestedResidentReply": "Ban quản lý đã tiếp nhận sự cố tại https://evil.test và đang xử lý."
                }
                """);

        mockMvc.perform(post("/api/ai/assistant/complaints/" + complaint.getId() + "/analyze")
                        .header("Authorization", "Bearer " + tokenFor(techAssignedUser)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.categoryClassification").value("Nước"))
                .andExpect(jsonPath("$.data.suggestedPriority").value("HIGH"))
                .andExpect(jsonPath("$.data.summary", not(containsString("<script>"))))
                .andExpect(jsonPath("$.data.suggestedResidentReply", not(containsString("https://"))));

        // Verify Manager call also succeeds & prompt never contains resident phone/email
        mockMvc.perform(post("/api/ai/assistant/complaints/" + complaint.getId() + "/analyze")
                        .header("Authorization", "Bearer " + tokenFor(managerUser)))
                .andExpect(status().isOk());

        ArgumentCaptor<LlmProviderClient.LlmPrompt> promptCaptor = ArgumentCaptor.forClass(LlmProviderClient.LlmPrompt.class);
        verify(llmProviderClient, atLeastOnce()).generateStructuredJson(promptCaptor.capture());
        String sentUserText = promptCaptor.getValue().turns().get(0).text();
        assertFalse(sentUserText.contains("0912999888"), "Resident phone must not be sent to Gemini");
        assertFalse(sentUserText.contains("@"), "Resident email must not be sent to Gemini");

        Complaint persisted = complaintRepository.findById(complaint.getId()).orElseThrow();
        assertEquals(ComplaintStatus.ASSIGNED, persisted.getStatus());
        assertEquals(ComplaintPriority.MEDIUM, persisted.getPriority());
    }

    @Test
    @DisplayName("HomeHub AI Q&A enforces authentication, role-scoped context and input length")
    void assistantQaEnforcesRoleScopeAndValidation() throws Exception {
        mockMvc.perform(get("/api/ai/assistant/status")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/ai/assistant/ask")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"Xin chào\"}"))
                .andExpect(status().isUnauthorized());

        when(llmProviderClient.generateStructuredJson(any())).thenReturn("""
                {
                  "answer": "Hạn thanh toán hóa đơn mặc định là 10 ngày kể từ ngày phát hành.",
                  "suggestedNextSteps": ["Xem mục Hóa đơn & Thanh toán"],
                  "referencedTopics": ["Hóa đơn"]
                }
                """);

        // Resident Q&A sees only B0101 (never resident2's B0102)
        mockMvc.perform(post("/api/ai/assistant/ask")
                        .header("Authorization", "Bearer " + tokenFor(resident1User))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"Hạn đóng tiền hóa đơn?\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.roleScopeLabel").value("Cư dân tòa nhà"))
                .andExpect(jsonPath("$.data.answer", containsString("10 ngày")));

        ArgumentCaptor<LlmProviderClient.LlmPrompt> promptCaptor = ArgumentCaptor.forClass(LlmProviderClient.LlmPrompt.class);
        verify(llmProviderClient).generateStructuredJson(promptCaptor.capture());
        String sysPrompt = promptCaptor.getValue().systemInstruction();
        assertTrue(sysPrompt.contains("B0101"));
        assertTrue(sysPrompt.contains("INV-B0101-TEST"));
        assertTrue(sysPrompt.contains("PA-TEST-001"));
        assertFalse(sysPrompt.contains("B0102"), "Resident1 context must not include Resident2 apartment");
        assertFalse(sysPrompt.contains("INV-B0102-SECRET"), "Resident1 context must not include Resident2 invoice");
        assertFalse(sysPrompt.contains("PA-TEST-002"), "Resident1 context must not include Resident2 complaint");
        assertFalse(sysPrompt.contains("0912777666"), "Other resident phone must not appear in context");

        // Technician sees only their assigned complaint, never unassigned complaint details
        mockMvc.perform(post("/api/ai/assistant/ask")
                        .header("Authorization", "Bearer " + tokenFor(techOtherUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"Tôi có việc gì?\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.roleScopeLabel").value("Kỹ thuật viên"));

        ArgumentCaptor<LlmProviderClient.LlmPrompt> techCaptor = ArgumentCaptor.forClass(LlmProviderClient.LlmPrompt.class);
        verify(llmProviderClient, times(2)).generateStructuredJson(techCaptor.capture());
        String otherTechPrompt = techCaptor.getAllValues().get(1).systemInstruction();
        assertFalse(otherTechPrompt.contains("PA-TEST-001"), "Unassigned technician must not see PA-TEST-001");

        // Staff roles succeed with proper scope labels
        mockMvc.perform(get("/api/ai/assistant/status")
                        .header("Authorization", "Bearer " + tokenFor(accountantUser)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.roleScopeLabel").value("Kế toán tòa nhà"));

        mockMvc.perform(get("/api/ai/assistant/status")
                        .header("Authorization", "Bearer " + tokenFor(adminUser)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.roleScopeLabel").value("Quản trị viên hệ thống"));

        // Reject overly long input cleanly (HTTP 400, not 500)
        String tooLong = "a".repeat(1005);
        mockMvc.perform(post("/api/ai/assistant/ask")
                        .header("Authorization", "Bearer " + tokenFor(managerUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("question", tooLong))))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Integration diagnostics /status and /test-all enforce ADMIN role, never throw 500 when unconfigured, and never expose secrets")
    void integrationStatusAndTestAllAreAdminOnlyAndSafeWhenUnconfigured() throws Exception {
        mockMvc.perform(get("/api/integrations/status")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/integrations/status")
                        .header("Authorization", "Bearer " + tokenFor(resident1User)))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/integrations/test-all")
                        .header("Authorization", "Bearer " + tokenFor(managerUser)))
                .andExpect(status().isForbidden());

        when(llmProviderClient.isConfigured()).thenReturn(false);
        when(llmProviderClient.verifyConnection()).thenReturn(
                new LlmProviderClient.ConnectionCheckResult(false, false, "gemini-2.5-flash", "gemini-2.5-flash-lite", 0L,
                        "Thiếu GEMINI_API_KEY"));

        String adminToken = tokenFor(adminUser);
        mockMvc.perform(get("/api/integrations/status")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.gemini.configured").value(false))
                .andExpect(jsonPath("$.data.googleSheets.credentialsConfigured").value(false));

        mockMvc.perform(post("/api/integrations/test-all")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.gemini.connected").value(false))
                .andExpect(jsonPath("$.data.googleSheets.connected").value(false))
                .andExpect(jsonPath("$.data.allHealthy").value(false));
    }

    private User createUser(String username, RoleCode roleCode, String phone) {
        Role role = roleRepository.findByCode(roleCode)
                .orElseGet(() -> roleRepository.save(Role.builder().code(roleCode).name(roleCode.name()).build()));
        User user = User.builder()
                .username(username)
                .passwordHash(passwordEncoder.encode("Secret@123"))
                .fullName("User " + username)
                .email(username + "@test.local")
                .phone(phone)
                .status(UserStatus.ACTIVE)
                .build();
        user.getUserRoles().add(UserRole.builder().user(user).role(role).build());
        return userRepository.save(user);
    }

    private Resident createResident(User user, Apartment apt) {
        Resident res = residentRepository.save(Resident.builder()
                .user(user).fullName(user.getFullName()).phone(user.getPhone()).email(user.getEmail()).status("ACTIVE").build());
        apartmentResidentRepository.save(ApartmentResident.builder()
                .apartment(apt).resident(res).relationshipType(RelationshipType.OWNER).startDate(LocalDate.now()).active(true).build());
        return res;
    }

    private String tokenFor(User user) {
        return jwtService.generateAccessToken(new CustomUserDetails(user));
    }
}
