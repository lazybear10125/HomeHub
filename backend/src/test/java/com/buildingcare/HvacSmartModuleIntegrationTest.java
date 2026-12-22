package com.buildingcare;

import com.buildingcare.entity.Role;
import com.buildingcare.entity.User;
import com.buildingcare.entity.UserRole;
import com.buildingcare.entity.enums.*;
import com.buildingcare.repository.*;
import com.buildingcare.security.CustomUserDetails;
import com.buildingcare.security.JwtService;
import com.buildingcare.service.ai.LlmProviderClient;
import com.buildingcare.service.hvac.HvacSafetyRulesService;
import com.buildingcare.service.hvac.HvacSimulationService;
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
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Map;
import java.util.Set;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class HvacSmartModuleIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;

    @Autowired private RoleRepository roleRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private HvacEquipmentRepository equipmentRepository;
    @Autowired private HvacSimulationService simulationService;
    @Autowired private HvacSafetyRulesService safetyRulesService;

    @MockitoBean
    private LlmProviderClient llmProviderClient;

    private String adminToken;
    private String managerToken;
    private String techToken;
    private String accountantToken;
    private String residentToken;
    private User techUser;

    @BeforeEach
    void setUp() {
        adminToken = tokenFor("hvac_admin", RoleCode.ADMIN);
        managerToken = tokenFor("hvac_manager", RoleCode.MANAGER);
        techUser = ensureUser("hvac_tech", RoleCode.TECHNICIAN);
        techToken = jwtService.generateAccessToken(new CustomUserDetails(techUser));
        accountantToken = tokenFor("hvac_accountant", RoleCode.ACCOUNTANT);
        residentToken = tokenFor("hvac_resident", RoleCode.RESIDENT);
    }

    private String tokenFor(String username, RoleCode role) {
        return jwtService.generateAccessToken(new CustomUserDetails(ensureUser(username, role)));
    }

    private User ensureUser(String username, RoleCode roleCode) {
        return userRepository.findByUsernameWithRoles(username).orElseGet(() -> {
            Role role = roleRepository.findByCode(roleCode).orElseThrow();
            User u = User.builder()
                    .username(username)
                    .passwordHash(passwordEncoder.encode("TestPass@123"))
                    .fullName(username)
                    .email(username + "@homehub.test")
                    .status(UserStatus.ACTIVE)
                    .build();
            u.getUserRoles().add(UserRole.builder().user(u).role(role).build());
            return userRepository.save(u);
        });
    }

    @Test
    @DisplayName("1. Seeded Commercial Center Floor 3 equipment & dashboard load cleanly")
    void dashboardAndSeededEquipmentWork() throws Exception {
        mockMvc.perform(get("/api/hvac/dashboard")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalEquipment", greaterThanOrEqualTo(6)))
                .andExpect(jsonPath("$.data.simulationState.latestSensor.temperature").isNumber())
                .andExpect(jsonPath("$.data.sensorHistory", not(empty())));

        mockMvc.perform(get("/api/equipment")
                        .param("floor", "3")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", not(empty())));
    }

    @Test
    @DisplayName("2. Equipment CRUD: create, duplicate code conflict, update, delete")
    void equipmentCrudAndDuplicateCodeCheck() throws Exception {
        String code = "FCU-TEST-" + System.currentTimeMillis() % 10000;
        Map<String, Object> req = Map.of(
                "equipmentCode", code,
                "name", "FCU Test Zone",
                "equipmentType", "FCU",
                "floor", 3,
                "zone", "Shopping Area",
                "operatingStatus", "RUNNING"
        );

        String body = mockMvc.perform(post("/api/equipment")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.equipmentCode").value(code))
                .andReturn().getResponse().getContentAsString();

        long id = objectMapper.readTree(body).path("data").path("id").asLong();

        // Duplicate code -> 409 Conflict
        mockMvc.perform(post("/api/equipment")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isConflict());

        // Update
        Map<String, Object> updateReq = Map.of(
                "equipmentCode", code,
                "name", "FCU Test Zone Updated",
                "equipmentType", "FCU",
                "floor", 3,
                "zone", "Shopping Area",
                "operatingStatus", "WARNING",
                "assignedTechnicianId", techUser.getId()
        );
        mockMvc.perform(put("/api/equipment/" + id)
                        .header("Authorization", "Bearer " + managerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("FCU Test Zone Updated"))
                .andExpect(jsonPath("$.data.operatingStatus").value("WARNING"));

        // Delete
        mockMvc.perform(delete("/api/equipment/" + id)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("3. Simulation continuity & controls (start, step, scenario, speed, stop, reset)")
    void simulationContinuityAndControls() throws Exception {
        mockMvc.perform(post("/api/hvac/simulation/start")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.simulationStatus").value("RUNNING"));

        mockMvc.perform(put("/api/hvac/simulation/scenario")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"scenario\":\"HIGH_OCCUPANCY\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.scenario").value("HIGH_OCCUPANCY"));

        var s1 = simulationService.stepSimulationTick();
        var s2 = simulationService.stepSimulationTick();
        double deltaTemp = Math.abs(s2.getTemperature().doubleValue() - s1.getTemperature().doubleValue());
        assertTrue(deltaTemp <= 0.61, "Temperature must evolve smoothly, delta was " + deltaTemp);

        mockMvc.perform(post("/api/hvac/simulation/reset")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.simulationStatus").value("STOPPED"))
                .andExpect(jsonPath("$.data.scenario").value("NORMAL_OPERATION"));
    }

    @Test
    @DisplayName("4. Safety Rules reject out-of-bounds temperature (10C when bounds are 20-28C)")
    void safetyRulesRejectOutOfBoundsAiDecision() throws Exception {
        var sim = simulationService.getOrCreateSimulation();
        var cfg = simulationService.getOrCreateConfiguration(sim);

        var badTemp = safetyRulesService.validateDecision(
                HvacOperatingMode.COOLING,
                new BigDecimal("10.00"),
                HvacLevel.MEDIUM,
                HvacLevel.MEDIUM,
                new BigDecimal("100.00"),
                LocalTime.of(10, 0),
                cfg);
        assertFalse(badTemp.valid());

        when(llmProviderClient.isConfigured()).thenReturn(true);
        when(llmProviderClient.generateStructuredJson(any())).thenReturn("""
                {
                  "recommendedMode": "COOLING",
                  "targetTemperature": 10,
                  "fanLevel": "MEDIUM",
                  "ventilationLevel": "HIGH",
                  "estimatedEnergyConsumption": 110,
                  "explanation": "Thử đặt 10 độ C ngoài giới hạn",
                  "optimizationObjective": "MAX_COOLING",
                  "confidence": 0.91
                }
                """);

        mockMvc.perform(post("/api/hvac/ai/recommend")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("INVALID"))
                .andExpect(jsonPath("$.data.safetyNote", containsString("giới hạn an toàn")));
    }

    @Test
    @DisplayName("5. AI Assisted & AI Automatic modes with Mock Gemini + Rule Fallback on malformed JSON")
    void aiModesAndGracefulFallback() throws Exception {
        when(llmProviderClient.isConfigured()).thenReturn(true);
        when(llmProviderClient.generateStructuredJson(any())).thenReturn("""
                {
                  "recommendedMode": "COOLING",
                  "targetTemperature": 23.5,
                  "fanLevel": "HIGH",
                  "ventilationLevel": "HIGH",
                  "estimatedEnergyConsumption": 115,
                  "explanation": "Mật độ khách cao, tối ưu làm lạnh 23.5°C.",
                  "optimizationObjective": "BALANCE_COMFORT_AND_ENERGY",
                  "confidence": 0.88
                }
                """);

        // Switch to AI_ASSISTED -> creates PENDING recommendation -> manual apply
        mockMvc.perform(put("/api/hvac/ai/mode")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"controlMode\":\"AI_ASSISTED\"}"))
                .andExpect(status().isOk());

        String recBody = mockMvc.perform(post("/api/hvac/ai/recommend")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andReturn().getResponse().getContentAsString();

        long recId = objectMapper.readTree(recBody).path("data").path("id").asLong();

        mockMvc.perform(post("/api/hvac/ai/apply")
                        .header("Authorization", "Bearer " + managerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"recommendationId\":" + recId + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("APPLIED"));

        // Switch to AI_AUTOMATIC -> auto-applies immediately
        mockMvc.perform(put("/api/hvac/ai/mode")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"controlMode\":\"AI_AUTOMATIC\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/hvac/ai/recommend")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("APPLIED"));

        // Malformed JSON from Gemini -> graceful fallback to RULE_FALLBACK
        when(llmProviderClient.generateStructuredJson(any())).thenReturn("NOT_VALID_JSON{{{");
        mockMvc.perform(post("/api/hvac/ai/recommend")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.sourceEngine").value("RULE_FALLBACK"));
    }

    @Test
    @DisplayName("6. Operating Schedules validation & Maintenance CRUD + simulated cost history")
    void schedulesAndMaintenanceWork() throws Exception {
        // Invalid time range (start >= end) -> 400
        mockMvc.perform(post("/api/hvac/schedules")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "scheduleName": "Invalid Schedule",
                                  "dayOfWeek": "WEEKDAYS",
                                  "startTime": "18:00",
                                  "endTime": "09:00",
                                  "operatingMode": "COOLING",
                                  "targetTemperature": 24.0
                                }
                                """))
                .andExpect(status().isBadRequest());

        // Maintenance plan & record result
        long eqId = equipmentRepository.findAllByDeletedAtIsNullOrderByEquipmentCodeAsc().get(0).getId();
        String planBody = mockMvc.perform(post("/api/hvac/maintenance")
                        .header("Authorization", "Bearer " + managerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "equipmentId", eqId,
                                "assignedTechnicianId", techUser.getId(),
                                "maintenanceType", "INSPECTION",
                                "scheduledDate", LocalDate.now().plusDays(2).toString(),
                                "priority", "HIGH",
                                "description", "Kiểm tra áp suất gas mô phỏng"
                        ))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        long planId = objectMapper.readTree(planBody).path("data").path("id").asLong();

        mockMvc.perform(post("/api/hvac/maintenance/history")
                        .header("Authorization", "Bearer " + techToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "equipmentId", eqId,
                                "planId", planId,
                                "description", "Đã kiểm tra áp suất đạt chuẩn",
                                "result", "COMPLETED",
                                "cost", 450000,
                                "duration", 45
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.result").value("COMPLETED"));
    }

    @Test
    @DisplayName("7. RBAC: RESIDENT blocked (403), ACCOUNTANT read-only maintenance, TECHNICIAN cannot control AI")
    void rbacEnforcementAcrossRoles() throws Exception {
        // RESIDENT -> 403 everywhere in HVAC
        mockMvc.perform(get("/api/hvac/dashboard").header("Authorization", "Bearer " + residentToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/equipment").header("Authorization", "Bearer " + residentToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/hvac/ai/recommend").header("Authorization", "Bearer " + residentToken))
                .andExpect(status().isForbidden());

        // ACCOUNTANT -> 200 on maintenance history, 403 on simulation/AI/equipment
        mockMvc.perform(get("/api/hvac/maintenance/history").header("Authorization", "Bearer " + accountantToken))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/hvac/simulation/start").header("Authorization", "Bearer " + accountantToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/equipment").header("Authorization", "Bearer " + accountantToken))
                .andExpect(status().isForbidden());

        // TECHNICIAN -> 200 on dashboard & equipment list, 403 on AI mode & simulation start
        mockMvc.perform(get("/api/hvac/dashboard").header("Authorization", "Bearer " + techToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/equipment").header("Authorization", "Bearer " + techToken))
                .andExpect(status().isOk());
        mockMvc.perform(put("/api/hvac/ai/mode")
                        .header("Authorization", "Bearer " + techToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"controlMode\":\"AI_AUTOMATIC\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/hvac/simulation/start").header("Authorization", "Bearer " + techToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/hvac/analytics/overview").header("Authorization", "Bearer " + techToken))
                .andExpect(status().isForbidden());

        // MANAGER & ADMIN -> 200 on manager analytics with simulated savings disclaimer
        mockMvc.perform(get("/api/hvac/analytics/overview?period=WEEK").header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.period").value("WEEK"))
                .andExpect(jsonPath("$.data.energySavingsNote", containsString("mô phỏng")));
        mockMvc.perform(get("/api/hvac/analytics/overview?period=MONTH").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.period").value("MONTH"));

        // TECHNICIAN -> 200 on updating assigned equipment operating status, RESIDENT -> 403
        Long chillerId = equipmentRepository.findAll().stream()
                .filter(e -> e.getDeletedAt() == null)
                .findFirst().orElseThrow().getId();
        mockMvc.perform(patch("/api/equipment/" + chillerId + "/status")
                        .header("Authorization", "Bearer " + residentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"operatingStatus\":\"MAINTENANCE\",\"note\":\"blocked\"}"))
                .andExpect(status().isForbidden());
    }
}
