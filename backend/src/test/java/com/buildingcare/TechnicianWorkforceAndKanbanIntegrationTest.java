package com.buildingcare;

import com.buildingcare.entity.*;
import com.buildingcare.entity.enums.*;
import com.buildingcare.repository.*;
import com.buildingcare.security.CustomUserDetails;
import com.buildingcare.security.JwtService;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:tech_workforce_test;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_UPPER=false"
})
class TechnicianWorkforceAndKanbanIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;
    @Autowired private RoleRepository roleRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private TechnicianProfileRepository profileRepository;
    @Autowired private TechnicianTeamRepository teamRepository;
    @Autowired private WorkOrderAssignmentLogRepository assignmentLogRepository;
    @Autowired private WorkOrderParticipantRepository participantRepository;
    @Autowired private ComplaintAssignmentRepository complaintAssignmentRepository;
    @Autowired private ComplaintRepository complaintRepository;
    @Autowired private ComplaintCategoryRepository categoryRepository;
    @Autowired private BuildingRepository buildingRepository;
    @Autowired private FloorRepository floorRepository;
    @Autowired private ApartmentRepository apartmentRepository;
    @Autowired private ResidentRepository residentRepository;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private ActivityLogRepository activityLogRepository;

    private String managerToken;
    private String tech1Token;
    private String tech2Token;
    private String tech3Token;
    private String residentToken;
    private User tech1;
    private User tech2;
    private User techLeave;
    private TechnicianTeam elecTeam;
    private Complaint complaint;

    @BeforeEach
    void setup() {
        assignmentLogRepository.deleteAll();
        participantRepository.deleteAll();
        complaintAssignmentRepository.deleteAll();
        complaintRepository.deleteAll();
        categoryRepository.deleteAll();
        profileRepository.deleteAll();
        teamRepository.deleteAll();
        notificationRepository.deleteAll();
        activityLogRepository.deleteAll();
        residentRepository.deleteAll();
        apartmentRepository.deleteAll();
        floorRepository.deleteAll();
        buildingRepository.deleteAll();
        userRepository.deleteAll();

        User manager = createUser("wf_mgr", "0940000001", RoleCode.MANAGER);
        tech1 = createUser("wf_tech1", "0940000002", RoleCode.TECHNICIAN);
        tech2 = createUser("wf_tech2", "0940000003", RoleCode.TECHNICIAN);
        techLeave = createUser("wf_tech3", "0940000004", RoleCode.TECHNICIAN);
        User residentUser = createUser("wf_res", "0940000005", RoleCode.RESIDENT);

        managerToken = jwtService.generateAccessToken(new CustomUserDetails(manager));
        tech1Token = jwtService.generateAccessToken(new CustomUserDetails(tech1));
        tech2Token = jwtService.generateAccessToken(new CustomUserDetails(tech2));
        tech3Token = jwtService.generateAccessToken(new CustomUserDetails(techLeave));
        residentToken = jwtService.generateAccessToken(new CustomUserDetails(residentUser));

        elecTeam = teamRepository.save(TechnicianTeam.builder()
                .code("ELEC").name("Nhóm Điện").specialty(TechnicianSpecialty.ELECTRICAL).leadTechnician(tech1).active(true).build());

        profileRepository.save(TechnicianProfile.builder()
                .user(tech1).employeeCode("TECH-101").primarySpecialty(TechnicianSpecialty.ELECTRICAL)
                .team(elecTeam).skillsCsv("Điện,Chiếu sáng").workStatus(TechnicianWorkStatus.AVAILABLE)
                .shift(TechnicianShift.MORNING).maxConcurrentTasks(5).build());
        profileRepository.save(TechnicianProfile.builder()
                .user(tech2).employeeCode("TECH-102").primarySpecialty(TechnicianSpecialty.GENERAL_MAINTENANCE)
                .skillsCsv("Bảo trì tổng hợp,Điện").workStatus(TechnicianWorkStatus.AVAILABLE)
                .shift(TechnicianShift.FULL_DAY).maxConcurrentTasks(5).build());
        profileRepository.save(TechnicianProfile.builder()
                .user(techLeave).employeeCode("TECH-103").primarySpecialty(TechnicianSpecialty.ELECTRICAL)
                .team(elecTeam).skillsCsv("Điện").workStatus(TechnicianWorkStatus.ON_LEAVE)
                .shift(TechnicianShift.AFTERNOON).maxConcurrentTasks(5).build());

        Building b = buildingRepository.save(Building.builder().code("A").name("Tòa A").status("ACTIVE").build());
        Floor f5 = floorRepository.save(Floor.builder().building(b).floorNumber(5).name("Tầng 5").zoneType(FloorZoneType.RESIDENTIAL).status("ACTIVE").build());
        Apartment apt = apartmentRepository.save(Apartment.builder()
                .building(b).floor(f5).floorNumber(5).apartmentNumber("01").apartmentCode("A0501")
                .area(new BigDecimal("70")).roomCount(2).status(ApartmentStatus.OCCUPIED).build());
        Resident res = residentRepository.save(Resident.builder().user(residentUser).fullName("Cư dân Test").phone("0940000005").status("ACTIVE").build());
        ComplaintCategory cat = categoryRepository.save(ComplaintCategory.builder()
                .code("ELECTRICAL").name("Sự cố điện").active(true).build());

        complaint = complaintRepository.save(Complaint.builder()
                .code("PA-TEST-001")
                .apartment(apt)
                .resident(res)
                .category(cat)
                .title("Mất điện nhánh đèn phòng khách A0501")
                .description("CB nhánh đèn bị nhảy liên tục")
                .priority(ComplaintPriority.HIGH)
                .status(ComplaintStatus.CONFIRMED)
                .build());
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
    @DisplayName("Workforce overview, scoring recommendation, multi-tech assignment, Kanban guardrails & RBAC")
    void workforceRecommendationMultiAssignAndKanbanWorkflow() throws Exception {
        // 1. RESIDENT is forbidden
        mockMvc.perform(get("/api/technicians/team-overview")
                        .header("Authorization", "Bearer " + residentToken))
                .andExpect(status().isForbidden());

        // 2. Manager team overview shows 3 technicians (2 available, 1 unavailable/on-leave)
        mockMvc.perform(get("/api/technicians/team-overview")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalTechnicians").value(3))
                .andExpect(jsonPath("$.data.availableCount").value(2))
                .andExpect(jsonPath("$.data.unavailableCount").value(1));

        // 3. Recommend technicians for ELECTRICAL: tech1 (AVAILABLE + ELECTRICAL) ranks #1, techLeave (ON_LEAVE) is not recommended
        MvcResult recRes = mockMvc.perform(post("/api/technicians/recommend")
                        .header("Authorization", "Bearer " + managerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"requiredSpecialty\":\"ELECTRICAL\",\"priority\":\"HIGH\"}"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode candidates = objectMapper.readTree(recRes.getResponse().getContentAsString())
                .path("data").path("candidates");
        assertEquals(tech1.getId(), candidates.get(0).path("userId").asLong());
        assertTrue(candidates.get(0).path("recommended").asBoolean());
        JsonNode leaveCandidate = null;
        for (JsonNode c : candidates) {
            if (c.path("userId").asLong() == techLeave.getId()) leaveCandidate = c;
        }
        assertNotNull(leaveCandidate);
        assertFalse(leaveCandidate.path("recommended").asBoolean());

        // 4. Manager assigns complaint to tech1 (primary) + tech2 (support)
        String assignBody = objectMapper.writeValueAsString(Map.of(
                "complaintId", complaint.getId(),
                "primaryTechnicianId", tech1.getId(),
                "supportTechnicianIds", List.of(tech2.getId()),
                "teamId", elecTeam.getId(),
                "dueDate", LocalDateTime.now().plusHours(12).toString(),
                "priority", "HIGH",
                "note", "Xử lý ưu tiên trong ngày"
        ));
        mockMvc.perform(post("/api/technicians/assign-work-order")
                        .header("Authorization", "Bearer " + managerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(assignBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2));

        // 5. Both tech1 and tech2 see the task in their Kanban PENDING_ACCEPTANCE; techLeave does NOT
        mockMvc.perform(get("/api/technicians/kanban")
                        .header("Authorization", "Bearer " + tech1Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.pendingAcceptanceCount").value(1));
        mockMvc.perform(get("/api/technicians/kanban")
                        .header("Authorization", "Bearer " + tech2Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.pendingAcceptanceCount").value(1));
        mockMvc.perform(get("/api/technicians/kanban")
                        .header("Authorization", "Bearer " + tech3Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalTasks").value(0));

        // 6. techLeave cannot update task not assigned to them (403 Forbidden)
        mockMvc.perform(patch("/api/technicians/kanban/COMPLAINT/" + complaint.getId() + "/stage")
                        .header("Authorization", "Bearer " + tech3Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetStage\":\"IN_PROGRESS\"}"))
                .andExpect(status().isForbidden());

        // 7. tech1 CANNOT jump directly to COMPLETED without inspection (400 Bad Request)
        mockMvc.perform(patch("/api/technicians/kanban/COMPLAINT/" + complaint.getId() + "/stage")
                        .header("Authorization", "Bearer " + tech1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"targetStage\":\"COMPLETED\"}"))
                .andExpect(status().isBadRequest());

        // 8. tech1 accepts -> IN_PROGRESS with field log, then moves -> PENDING_INSPECTION
        mockMvc.perform(patch("/api/technicians/kanban/COMPLAINT/" + complaint.getId() + "/stage")
                        .header("Authorization", "Bearer " + tech1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "targetStage", "IN_PROGRESS",
                                "initialCondition", "CB nhánh bị chạm dây nguội"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.stage").value("IN_PROGRESS"));

        mockMvc.perform(patch("/api/technicians/kanban/COMPLAINT/" + complaint.getId() + "/stage")
                        .header("Authorization", "Bearer " + tech1Token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "targetStage", "PENDING_INSPECTION",
                                "repairLog", "Đã thay CB 16A mới và đo cách điện",
                                "materialsUsed", "1 CB Panasonic 16A"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.stage").value("PENDING_INSPECTION"));
    }
}
