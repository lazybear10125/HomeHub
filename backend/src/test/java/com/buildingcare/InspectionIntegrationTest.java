package com.buildingcare;

import com.buildingcare.entity.*;
import com.buildingcare.entity.enums.*;
import com.buildingcare.repository.*;
import com.buildingcare.security.CustomUserDetails;
import com.buildingcare.security.JwtService;
import com.buildingcare.service.ai.LlmProviderClient;
import com.fasterxml.jackson.databind.JsonNode;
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
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:inspection_test;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_UPPER=false"
})
class InspectionIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;
    @Autowired private RoleRepository roleRepository;
    @Autowired private ResidentRepository residentRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private BuildingRepository buildingRepository;
    @Autowired private FloorRepository floorRepository;
    @Autowired private BuildingAssetRepository assetRepository;
    @Autowired private InspectionHistoryRepository historyRepository;
    @Autowired private AcceptanceRecordRepository acceptanceRecordRepository;
    @Autowired private InspectionAiAnalysisRepository aiAnalysisRepository;
    @Autowired private InspectionChecklistItemRepository checklistRepository;
    @Autowired private InspectionRequestRepository requestRepository;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private ActivityLogRepository activityLogRepository;

    @MockitoBean private LlmProviderClient llmProviderClient;

    private String techToken;
    private String otherTechToken;
    private String managerToken;
    private String residentToken;
    private Floor commercialFloor2;
    private BuildingAsset lightingAsset;

    @BeforeEach
    void setup() {
        historyRepository.deleteAll();
        acceptanceRecordRepository.deleteAll();
        aiAnalysisRepository.deleteAll();
        checklistRepository.deleteAll();
        requestRepository.deleteAll();
        notificationRepository.deleteAll();
        activityLogRepository.deleteAll();
        assetRepository.deleteAll();
        floorRepository.deleteAll();
        buildingRepository.deleteAll();
        residentRepository.deleteAll();
        userRepository.deleteAll();

        User tech1 = createUser("insp_tech1", "0930000001", RoleCode.TECHNICIAN);
        User tech2 = createUser("insp_tech2", "0930000002", RoleCode.TECHNICIAN);
        User manager = createUser("insp_mgr", "0930000003", RoleCode.MANAGER);
        User resident = createUser("insp_res", "0930000004", RoleCode.RESIDENT);

        techToken = jwtService.generateAccessToken(new CustomUserDetails(tech1));
        otherTechToken = jwtService.generateAccessToken(new CustomUserDetails(tech2));
        managerToken = jwtService.generateAccessToken(new CustomUserDetails(manager));
        residentToken = jwtService.generateAccessToken(new CustomUserDetails(resident));

        Building b = buildingRepository.save(Building.builder()
                .code("A").name("Tòa A").address("128 Nguyễn Văn Cừ").status("ACTIVE").build());
        commercialFloor2 = floorRepository.save(Floor.builder()
                .building(b).floorNumber(2).name("Tầng 2 - Thương mại")
                .zoneType(FloorZoneType.COMMERCIAL).status("ACTIVE").build());
        lightingAsset = assetRepository.save(BuildingAsset.builder()
                .code("LGT-F2-01").name("Hệ thống đèn hành lang Tầng 2")
                .category("OTHER").building(b).location("Tầng 2").status("ACTIVE").build());
    }

    private User createUser(String username, String phone, RoleCode roleCode) {
        Role role = roleRepository.findByCode(roleCode)
                .orElseGet(() -> roleRepository.save(Role.builder().code(roleCode).name(roleCode.name()).build()));
        User user = User.builder()
                .username(username)
                .passwordHash(passwordEncoder.encode("123456"))
                .fullName("Test " + username)
                .email(username + "@homehub.test")
                .phone(phone)
                .status(UserStatus.ACTIVE)
                .build();
        user.getUserRoles().add(UserRole.builder().user(user).role(role).build());
        return userRepository.save(user);
    }

    @Test
    @DisplayName("Full Inspection & Acceptance workflow: AI checklist, guardrails, rework round, manager approve, PDF & RBAC")
    void fullInspectionWorkflowAndSecurity() throws Exception {
        when(llmProviderClient.isConfigured()).thenReturn(true);
        when(llmProviderClient.generateStructuredJson(any())).thenReturn("""
                {
                  "items": [
                    {
                      "criteriaName": "Kiểm tra độ sáng đèn hành lang",
                      "requirementDescription": "Đèn sáng đều, không nhấp nháy",
                      "mandatory": true,
                      "remediationSuggestion": "Thay driver LED"
                    },
                    {
                      "criteriaName": "Kiểm tra công tắc và CB khu vực",
                      "requirementDescription": "Đóng ngắt an toàn",
                      "mandatory": true,
                      "remediationSuggestion": "Siết lại dây đấu nối"
                    },
                    {
                      "criteriaName": "Kiểm tra an toàn cách điện",
                      "requirementDescription": "Không rò điện",
                      "mandatory": true,
                      "remediationSuggestion": "Bọc cách điện bổ sung"
                    }
                  ]
                }
                """);

        // 1. RESIDENT is forbidden from inspections
        mockMvc.perform(get("/api/inspections")
                        .header("Authorization", "Bearer " + residentToken))
                .andExpect(status().isForbidden());

        // 2. TECHNICIAN creates inspection request -> AI generates checklist
        String createBody = objectMapper.writeValueAsString(Map.of(
                "title", "Sửa chữa hệ thống đèn hành lang Tầng 2",
                "workType", "LIGHTING_REPAIR",
                "assetId", lightingAsset.getId(),
                "floorId", commercialFloor2.getId(),
                "locationDetail", "Tầng 2 - Khu mua sắm",
                "executionSummary", "Đã thay 4 driver LED và kiểm tra công tắc",
                "evidenceImages", List.of("/uploads/demo-light.png"),
                "autoGenerateChecklist", true
        ));

        MvcResult createRes = mockMvc.perform(post("/api/inspections")
                        .header("Authorization", "Bearer " + techToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("INSPECTION_IN_PROGRESS"))
                .andExpect(jsonPath("$.data.checklistItems.length()").value(3))
                .andReturn();

        JsonNode created = objectMapper.readTree(createRes.getResponse().getContentAsString()).path("data");
        long inspId = created.path("id").asLong();
        List<Long> itemIds = new ArrayList<>();
        for (JsonNode item : created.path("checklistItems")) {
            itemIds.add(item.path("id").asLong());
        }

        // 3. Other technician cannot access this inspection
        mockMvc.perform(get("/api/inspections/" + inspId)
                        .header("Authorization", "Bearer " + otherTechToken))
                .andExpect(status().isForbidden());

        // 4. Cannot submit while mandatory items are still PENDING
        mockMvc.perform(post("/api/inspections/" + inspId + "/submit")
                        .header("Authorization", "Bearer " + techToken))
                .andExpect(status().isBadRequest());

        // 5. Technician saves results with 1 FAIL item
        String failResultsBody = objectMapper.writeValueAsString(Map.of(
                "items", List.of(
                        Map.of("itemId", itemIds.get(0), "result", "PASS", "note", "Độ sáng đạt"),
                        Map.of("itemId", itemIds.get(1), "result", "FAIL", "note", "Công tắc số 2 còn lỏng"),
                        Map.of("itemId", itemIds.get(2), "result", "PASS", "note", "Cách điện tốt")
                )
        ));
        mockMvc.perform(put("/api/inspections/" + inspId + "/checklist-results")
                        .header("Authorization", "Bearer " + techToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(failResultsBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.failedChecklistItems").value(1));

        // 6. AI analysis: even if AI tries to say PASS/LOW, backend guardrail forces NEEDS_REWORK!
        when(llmProviderClient.generateStructuredJson(any())).thenReturn("""
                {
                  "overallAssessment": "Kiểm tra cơ bản ổn.",
                  "completionPercentage": 100,
                  "passedItems": ["Kiểm tra độ sáng đèn hành lang"],
                  "failedItems": ["Kiểm tra công tắc và CB khu vực"],
                  "missingEvidence": [],
                  "riskLevel": "LOW",
                  "issues": ["Công tắc số 2 lỏng"],
                  "recommendations": ["Siết lại vít công tắc số 2"],
                  "suggestedDecision": "PASS",
                  "summary": "Cần xem xét",
                  "recordTitle": "Biên bản nghiệm thu đèn Tầng 2",
                  "recordContent": "Nội dung dự thảo biên bản"
                }
                """);
        mockMvc.perform(post("/api/inspections/" + inspId + "/ai-analysis")
                        .header("Authorization", "Bearer " + techToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.suggestedDecision").value("NEEDS_REWORK"))
                .andExpect(jsonPath("$.data.riskLevel").value("MEDIUM"));

        // 7. Submit for approval -> TECHNICIAN cannot approve own work (403 Forbidden)
        mockMvc.perform(post("/api/inspections/" + inspId + "/submit")
                        .header("Authorization", "Bearer " + techToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING_APPROVAL"));

        mockMvc.perform(post("/api/inspections/" + inspId + "/approve")
                        .header("Authorization", "Bearer " + techToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"note\":\"Tự duyệt\"}"))
                .andExpect(status().isForbidden());

        // 8. MANAGER requests rework -> reworkRound becomes 2
        mockMvc.perform(post("/api/inspections/" + inspId + "/request-rework")
                        .header("Authorization", "Bearer " + managerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Khắc phục công tắc số 2 bị lỏng\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("NEEDS_REWORK"))
                .andExpect(jsonPath("$.data.reworkRound").value(2));

        // 9. Technician fixes item -> re-analyzes (simulate AI timeout fallback!) -> re-submits
        String passResultsBody = objectMapper.writeValueAsString(Map.of(
                "items", List.of(
                        Map.of("itemId", itemIds.get(0), "result", "PASS", "note", "Đạt"),
                        Map.of("itemId", itemIds.get(1), "result", "PASS", "note", "Đã siết chặt công tắc số 2"),
                        Map.of("itemId", itemIds.get(2), "result", "PASS", "note", "Đạt")
                )
        ));
        mockMvc.perform(put("/api/inspections/" + inspId + "/checklist-results")
                        .header("Authorization", "Bearer " + techToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(passResultsBody))
                .andExpect(status().isOk());

        when(llmProviderClient.generateStructuredJson(any())).thenThrow(new RuntimeException("Gemini unavailable"));
        mockMvc.perform(post("/api/inspections/" + inspId + "/ai-analysis")
                        .header("Authorization", "Bearer " + techToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.aiGenerated").value(false))
                .andExpect(jsonPath("$.data.suggestedDecision").value("PASS"));

        mockMvc.perform(post("/api/inspections/" + inspId + "/submit")
                        .header("Authorization", "Bearer " + techToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING_APPROVAL"));

        // 10. MANAGER edits acceptance record & approves -> exports PDF & checks history
        mockMvc.perform(put("/api/inspections/" + inspId + "/acceptance-record")
                        .header("Authorization", "Bearer " + managerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "title", "Biên bản nghiệm thu chính thức Tầng 2",
                                "content", "Đã kiểm tra lại lần 2, đạt 100% yêu cầu.",
                                "managerNote", "Đồng ý nghiệm thu"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("Biên bản nghiệm thu chính thức Tầng 2"));

        mockMvc.perform(post("/api/inspections/" + inspId + "/approve")
                        .header("Authorization", "Bearer " + managerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"note\":\"Nghiệm thu đạt\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("APPROVED"));

        byte[] pdfBytes = mockMvc.perform(get("/api/inspections/" + inspId + "/acceptance-record/pdf")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        assertTrue(pdfBytes.length > 100 && new String(pdfBytes, 0, 4).equals("%PDF"));

        mockMvc.perform(get("/api/inspections/" + inspId + "/history")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(org.hamcrest.Matchers.greaterThanOrEqualTo(6)));
    }
}
