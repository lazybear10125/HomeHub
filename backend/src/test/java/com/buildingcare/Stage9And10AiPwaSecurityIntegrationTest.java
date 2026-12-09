package com.buildingcare;

import com.buildingcare.config.AiProperties;
import com.buildingcare.entity.*;
import com.buildingcare.entity.enums.*;
import com.buildingcare.repository.*;
import com.buildingcare.security.AiChatRateLimiter;
import com.buildingcare.security.CustomUserDetails;
import com.buildingcare.security.JwtService;
import com.buildingcare.service.ai.LlmProviderClient;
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
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:stage9_10_test;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_UPPER=false",
        "app.ai.enabled=true",
        "app.ai.rate-limit-max-requests=50"
})
class Stage9And10AiPwaSecurityIntegrationTest {

    @Autowired private MockMvc mockMvc;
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
    @Autowired private BuildingDocumentRepository buildingDocumentRepository;
    @Autowired private ActivityLogRepository activityLogRepository;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private AnnouncementRepository announcementRepository;
    @Autowired private SystemSettingRepository systemSettingRepository;

    @MockitoBean
    private LlmProviderClient llmProviderClient;

    private User adminUser;
    private User residentUser;
    private BuildingDocument publishedRule;
    private BuildingDocument draftDoc;

    @BeforeEach
    void setUp() {
        rateLimiter.clear();
        notificationRepository.deleteAll();
        announcementRepository.deleteAll();
        buildingDocumentRepository.deleteAll();
        activityLogRepository.deleteAll();
        apartmentResidentRepository.deleteAll();
        residentRepository.deleteAll();
        apartmentRepository.deleteAll();
        floorRepository.deleteAll();
        buildingRepository.deleteAll();
        userRepository.deleteAll();

        adminUser = createUser("s910_adm", "0990000001", RoleCode.ADMIN);
        residentUser = createUser("s910_res", "0990000002", RoleCode.RESIDENT);

        Building b = buildingRepository.save(Building.builder().code("B").name("Tòa B").status("ACTIVE").build());
        Floor f = floorRepository.save(Floor.builder().building(b).floorNumber(1).name("Tầng 1").status("ACTIVE").build());
        Apartment apt = apartmentRepository.save(Apartment.builder()
                .building(b).floor(f).floorNumber(1).apartmentNumber("01").apartmentCode("B0101")
                .area(new BigDecimal("65.00")).roomCount(2).status(ApartmentStatus.OCCUPIED).build());
        Resident res = residentRepository.save(Resident.builder()
                .user(residentUser).fullName("Cư dân 910").email(residentUser.getEmail())
                .phone(residentUser.getPhone()).status("ACTIVE").build());
        apartmentResidentRepository.save(ApartmentResident.builder()
                .apartment(apt).resident(res).relationshipType(RelationshipType.OWNER)
                .startDate(LocalDate.now()).primaryResident(true).active(true).build());

        publishedRule = buildingDocumentRepository.save(BuildingDocument.builder()
                .title("Nội quy giờ yên tĩnh")
                .category("REGULATION")
                .description("Giờ yên tĩnh 22:00 - 06:00 hằng ngày")
                .contentSummary("Không gây ồn sau 22:00")
                .fileName("noi-quy.pdf")
                .storedPath("/uploads/docs/noi-quy.pdf")
                .contentType("application/pdf")
                .fileSize(128L)
                .published(true)
                .uploadedBy(adminUser)
                .build());
        draftDoc = buildingDocumentRepository.save(BuildingDocument.builder()
                .title("Ghi chú mật nội bộ BQL")
                .category("OTHER")
                .description("Không phát hành cho cư dân")
                .contentSummary("INTERNAL_SECRET_DRAFT_ONLY")
                .fileName("noi-bo.pdf")
                .storedPath("/uploads/docs/noi-bo.pdf")
                .contentType("application/pdf")
                .fileSize(128L)
                .published(false)
                .uploadedBy(adminUser)
                .build());
    }

    @Test
    @DisplayName("Stage 9: AI prompt injects only published rules & fees, preserves math text, and prunes rate-limiter state")
    void aiKnowledgeContextAndRateLimiterPruning() throws Exception {
        when(llmProviderClient.isConfigured()).thenReturn(true);
        when(llmProviderClient.generateStructuredJson(any())).thenReturn("""
                {
                  "assistantMessage": "Theo nội quy tòa nhà, giờ yên tĩnh từ 22:00 - 06:00 và mức phí < 500k > 100k tùy loại xe <b>hiện hành</b>.",
                  "title": null,
                  "summary": null,
                  "description": null,
                  "categoryCode": null,
                  "prioritySuggestion": null,
                  "locationText": null,
                  "missingInformation": [],
                  "needsFollowUp": true
                }
                """);

        mockMvc.perform(post("/api/ai/complaints/chat")
                        .header("Authorization", "Bearer " + tokenFor(residentUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"Nội quy giờ yên tĩnh và phí quản lý thế nào?\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.assistantMessage").value(containsString("< 500k > 100k")))
                .andExpect(jsonPath("$.data.assistantMessage").value(containsString("hiện hành")));

        ArgumentCaptor<LlmProviderClient.LlmPrompt> promptCaptor =
                ArgumentCaptor.forClass(LlmProviderClient.LlmPrompt.class);
        verify(llmProviderClient).generateStructuredJson(promptCaptor.capture());
        String systemPrompt = promptCaptor.getValue().systemInstruction();
        assertTrue(systemPrompt.contains("Nội quy giờ yên tĩnh"));
        assertTrue(systemPrompt.contains("MANAGEMENT_FEE"));
        assertFalse(systemPrompt.contains("INTERNAL_SECRET_DRAFT_ONLY"));

        AiProperties props = new AiProperties();
        props.setRateLimitMaxRequests(10);
        props.setRateLimitWindowSeconds(60);
        AiChatRateLimiter limiter = new AiChatRateLimiter(props);
        limiter.checkAndRecord(11L);
        assertEquals(1, limiter.trackedUserCount());
        int pruned = limiter.pruneExpiredEntries(Instant.now().plusSeconds(120));
        assertEquals(1, pruned);
        assertEquals(0, limiter.trackedUserCount());
    }

    @Test
    @DisplayName("Stage 10: GlobalExceptionHandler returns 400/405 JSON safely and prevents private document leakage")
    void exceptionHandlersAndDocumentAccessControl() throws Exception {
        // Malformed numeric path ID -> 400 JSON (not 500 stacktrace)
        mockMvc.perform(get("/api/invoices/not-a-valid-id/pdf")
                        .header("Authorization", "Bearer " + tokenFor(adminUser)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value(containsString("không đúng định dạng")));

        // Unsupported HTTP method -> 405 Method Not Allowed JSON
        mockMvc.perform(delete("/api/documents")
                        .header("Authorization", "Bearer " + tokenFor(adminUser)))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.success").value(false));

        // Unknown route -> 404 Not Found JSON (not 500)
        mockMvc.perform(get("/api/non-existent-endpoint-check")
                        .header("Authorization", "Bearer " + tokenFor(adminUser)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false));

        // Resident listing /api/documents only sees published docs, never draftDoc
        mockMvc.perform(get("/api/documents")
                        .header("Authorization", "Bearer " + tokenFor(residentUser)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[?(@.id == " + publishedRule.getId() + ")]").exists())
                .andExpect(jsonPath("$.data[?(@.id == " + draftDoc.getId() + ")]").isEmpty());
    }

    @Test
    @DisplayName("Three critical endpoints (/ai/complaints/status, /settings/public, /apartments/my) return proper codes across roles and edge cases")
    void criticalEndpointsByRoleAndEdgeCases() throws Exception {
        User managerUser = createUser("s910_mgr", "0990000003", RoleCode.MANAGER);
        User unlinkedResident = createUser("s910_unlinked", "0990000004", RoleCode.RESIDENT);

        // 1. Unauthenticated -> 401
        mockMvc.perform(get("/api/ai/complaints/status")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/settings/public")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/apartments/my")).andExpect(status().isUnauthorized());

        // 2. ADMIN & MANAGER -> 200 on /settings/public (even when DB has no rows -> defaults), 403 on RESIDENT-only endpoints
        systemSettingRepository.deleteAll();
        for (User staff : java.util.List.of(adminUser, managerUser)) {
            mockMvc.perform(get("/api/settings/public").header("Authorization", "Bearer " + tokenFor(staff)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.buildingName").value("HomeHub BuildingCare"))
                    .andExpect(jsonPath("$.data.buildingAddress").value(""));
            mockMvc.perform(get("/api/ai/complaints/status").header("Authorization", "Bearer " + tokenFor(staff)))
                    .andExpect(status().isForbidden());
            mockMvc.perform(get("/api/apartments/my").header("Authorization", "Bearer " + tokenFor(staff)))
                    .andExpect(status().isForbidden());
        }

        // 3. Linked RESIDENT when AI API key / provider not configured -> 200 available=false, returns own apartment B0101
        when(llmProviderClient.isConfigured()).thenReturn(false);
        mockMvc.perform(get("/api/ai/complaints/status").header("Authorization", "Bearer " + tokenFor(residentUser)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.enabled").value(true))
                .andExpect(jsonPath("$.data.available").value(false));
        mockMvc.perform(get("/api/settings/public").header("Authorization", "Bearer " + tokenFor(residentUser)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.buildingName").value("HomeHub BuildingCare"));
        mockMvc.perform(get("/api/apartments/my").header("Authorization", "Bearer " + tokenFor(residentUser)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].apartmentCode").value("B0101"));

        // 4. Unlinked RESIDENT -> 200 empty array [] on /apartments/my, never 500
        mockMvc.perform(get("/api/apartments/my").header("Authorization", "Bearer " + tokenFor(unlinkedResident)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data.length()").value(0));
    }

    private User createUser(String username, String phone, RoleCode roleCode) {
        Role role = roleRepository.findByCode(roleCode)
                .orElseGet(() -> roleRepository.save(Role.builder().code(roleCode).name(roleCode.name()).build()));
        User user = User.builder()
                .username(username)
                .passwordHash(passwordEncoder.encode("StrongPass@2026"))
                .fullName("User " + username)
                .email(username + "@test.local")
                .phone(phone)
                .status(UserStatus.ACTIVE)
                .build();
        user.getUserRoles().add(UserRole.builder().user(user).role(role).build());
        return userRepository.save(user);
    }

    private String tokenFor(User user) {
        return jwtService.generateAccessToken(new CustomUserDetails(user));
    }
}
