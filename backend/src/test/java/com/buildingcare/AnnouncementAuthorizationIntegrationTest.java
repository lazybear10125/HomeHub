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
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:announcement_auth_test;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_UPPER=false"
})
class AnnouncementAuthorizationIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;

    @Autowired private RoleRepository roleRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private BuildingRepository buildingRepository;
    @Autowired private FloorRepository floorRepository;
    @Autowired private ApartmentRepository apartmentRepository;
    @Autowired private ResidentRepository residentRepository;
    @Autowired private ApartmentOwnerRepository apartmentOwnerRepository;
    @Autowired private ApartmentResidentRepository apartmentResidentRepository;
    @Autowired private AnnouncementRepository announcementRepository;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private ActivityLogRepository activityLogRepository;

    private User adminUser;
    private User managerUser;
    private User residentMultiAptUser;
    private User residentOtherUser;
    private User technicianUser;
    private User accountantUser;
    private User multiRoleTechResidentUser;

    private Apartment apt101;
    private Apartment apt102;
    private Apartment apt103;

    @BeforeEach
    void setUp() {
        notificationRepository.deleteAll();
        announcementRepository.deleteAll();
        activityLogRepository.deleteAll();
        apartmentOwnerRepository.deleteAll();
        apartmentResidentRepository.deleteAll();
        residentRepository.deleteAll();
        apartmentRepository.deleteAll();
        floorRepository.deleteAll();
        buildingRepository.deleteAll();
        userRepository.deleteAll();

        adminUser = createUserWithRoles("ann_adm", "0911000001", RoleCode.ADMIN);
        managerUser = createUserWithRoles("ann_mgr", "0911000002", RoleCode.MANAGER);
        residentMultiAptUser = createUserWithRoles("ann_res_multi", "0911000003", RoleCode.RESIDENT);
        residentOtherUser = createUserWithRoles("ann_res_other", "0911000004", RoleCode.RESIDENT);
        technicianUser = createUserWithRoles("ann_tech", "0911000005", RoleCode.TECHNICIAN);
        accountantUser = createUserWithRoles("ann_acc", "0911000006", RoleCode.ACCOUNTANT);
        multiRoleTechResidentUser = createUserWithRoles("ann_tech_res", "0911000007",
                RoleCode.TECHNICIAN, RoleCode.RESIDENT);

        Building b = buildingRepository.save(Building.builder().code("A").name("Tòa A").status("ACTIVE").build());
        Floor f = floorRepository.save(Floor.builder().building(b).floorNumber(1).name("Tầng 1").status("ACTIVE").build());
        apt101 = apartmentRepository.save(Apartment.builder()
                .building(b).floor(f).floorNumber(1).apartmentNumber("01").apartmentCode("A0101")
                .area(BigDecimal.valueOf(70)).roomCount(2).status(ApartmentStatus.OCCUPIED).build());
        apt102 = apartmentRepository.save(Apartment.builder()
                .building(b).floor(f).floorNumber(1).apartmentNumber("02").apartmentCode("A0102")
                .area(BigDecimal.valueOf(75)).roomCount(2).status(ApartmentStatus.OCCUPIED).build());
        apt103 = apartmentRepository.save(Apartment.builder()
                .building(b).floor(f).floorNumber(1).apartmentNumber("03").apartmentCode("A0103")
                .area(BigDecimal.valueOf(80)).roomCount(3).status(ApartmentStatus.OCCUPIED).build());

        // residentMultiAptUser is OWNER of apt101 AND RESIDENT (tenant) of apt102
        Resident multiRes = createResident(residentMultiAptUser);
        apartmentOwnerRepository.save(ApartmentOwner.builder()
                .apartment(apt101)
                .resident(multiRes)
                .ownershipType(OwnershipType.SOLE)
                .ownershipPercentage(new BigDecimal("100.00"))
                .startDate(LocalDate.now().minusMonths(6))
                .active(true)
                .build());
        apartmentResidentRepository.save(ApartmentResident.builder()
                .apartment(apt102)
                .resident(multiRes)
                .relationshipType(RelationshipType.TENANT)
                .startDate(LocalDate.now().minusMonths(2))
                .primaryResident(true)
                .active(true)
                .build());

        // residentOtherUser is RESIDENT of apt103
        Resident otherRes = createResident(residentOtherUser);
        apartmentResidentRepository.save(ApartmentResident.builder()
                .apartment(apt103)
                .resident(otherRes)
                .relationshipType(RelationshipType.OWNER)
                .startDate(LocalDate.now().minusMonths(3))
                .primaryResident(true)
                .active(true)
                .build());

        // multiRoleTechResidentUser is also linked as RESIDENT of apt101
        Resident multiRoleRes = createResident(multiRoleTechResidentUser);
        apartmentResidentRepository.save(ApartmentResident.builder()
                .apartment(apt101)
                .resident(multiRoleRes)
                .relationshipType(RelationshipType.MEMBER)
                .startDate(LocalDate.now().minusMonths(1))
                .primaryResident(false)
                .active(true)
                .build());
    }

    @Test
    @DisplayName("GET /api/announcements and GET /api/announcements/{id} enforce strict role and apartment targeting")
    void announcementFilteringAndDetailAuthorizationByRoleAndApartment() throws Exception {
        long allId = createAnnouncement(managerUser, Map.of(
                "title", "Thông báo toàn tòa",
                "content", "Bảo trì thang máy cuối tuần",
                "targetType", "ALL_RESIDENTS",
                "announcementType", "MAINTENANCE"
        ));
        long apt101Id = createAnnouncement(managerUser, Map.of(
                "title", "Thông báo riêng A0101",
                "content", "Kiểm tra đồng hồ nước căn A0101",
                "targetType", "APARTMENT",
                "targetApartmentId", apt101.getId(),
                "announcementType", "GENERAL"
        ));
        long apt102Id = createAnnouncement(managerUser, Map.of(
                "title", "Thông báo riêng A0102",
                "content", "Nhắc đóng phí căn A0102",
                "targetType", "APARTMENT",
                "targetApartmentId", apt102.getId(),
                "announcementType", "BILLING"
        ));
        long apt103Id = createAnnouncement(managerUser, Map.of(
                "title", "Thông báo mật A0103",
                "content", "Thông tin riêng tư căn A0103",
                "targetType", "APARTMENT",
                "targetApartmentId", apt103.getId(),
                "announcementType", "URGENT"
        ));
        long roleResidentId = createAnnouncement(managerUser, Map.of(
                "title", "Họp hội nghị cư dân",
                "content", "Dành cho toàn bộ cư dân",
                "targetType", "ROLE",
                "targetRole", "RESIDENT",
                "announcementType", "GENERAL"
        ));
        long roleTechId = createAnnouncement(adminUser, Map.of(
                "title", "Lịch trực kỹ thuật nội bộ",
                "content", "Chỉ kỹ thuật viên xem",
                "targetType", "ROLE",
                "targetRole", "technician",
                "announcementType", "MAINTENANCE"
        ));
        long roleAccountantId = createAnnouncement(adminUser, Map.of(
                "title", "Hướng dẫn khóa sổ kế toán",
                "content", "Chỉ kế toán xem",
                "targetType", "ROLE",
                "targetRole", "ACCOUNTANT",
                "announcementType", "BILLING"
        ));

        // 1. ADMIN & MANAGER see all 7 announcements + detail access for all
        assertVisibleIds(adminUser, List.of(allId, apt101Id, apt102Id, apt103Id, roleResidentId, roleTechId, roleAccountantId));
        assertVisibleIds(managerUser, List.of(allId, apt101Id, apt102Id, apt103Id, roleResidentId, roleTechId, roleAccountantId));
        mockMvc.perform(get("/api/announcements/" + roleAccountantId)
                        .header("Authorization", "Bearer " + tokenFor(managerUser)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("Hướng dẫn khóa sổ kế toán"));

        // 2. Multi-apartment RESIDENT sees ALL_RESIDENTS + apt101 + apt102 + ROLE(RESIDENT), blocked from apt103 / TECH / ACCOUNTANT
        assertVisibleIds(residentMultiAptUser, List.of(allId, apt101Id, apt102Id, roleResidentId));
        mockMvc.perform(get("/api/announcements/" + apt102Id)
                        .header("Authorization", "Bearer " + tokenFor(residentMultiAptUser)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.targetApartmentCode").value("A0102"));
        mockMvc.perform(get("/api/announcements/" + apt103Id)
                        .header("Authorization", "Bearer " + tokenFor(residentMultiAptUser)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/announcements/" + roleTechId)
                        .header("Authorization", "Bearer " + tokenFor(residentMultiAptUser)))
                .andExpect(status().isForbidden());

        // 3. TECHNICIAN sees ALL_RESIDENTS + ROLE(TECHNICIAN), blocked from apartments & ROLE(ACCOUNTANT/RESIDENT)
        assertVisibleIds(technicianUser, List.of(allId, roleTechId));
        mockMvc.perform(get("/api/announcements/" + roleTechId)
                        .header("Authorization", "Bearer " + tokenFor(technicianUser)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.targetRole").value("TECHNICIAN"));
        mockMvc.perform(get("/api/announcements/" + apt101Id)
                        .header("Authorization", "Bearer " + tokenFor(technicianUser)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/announcements/" + roleAccountantId)
                        .header("Authorization", "Bearer " + tokenFor(technicianUser)))
                .andExpect(status().isForbidden());

        // 4. ACCOUNTANT sees ALL_RESIDENTS + ROLE(ACCOUNTANT), blocked from apartments & ROLE(TECHNICIAN/RESIDENT)
        assertVisibleIds(accountantUser, List.of(allId, roleAccountantId));
        mockMvc.perform(get("/api/announcements/" + roleAccountantId)
                        .header("Authorization", "Bearer " + tokenFor(accountantUser)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/announcements/" + apt103Id)
                        .header("Authorization", "Bearer " + tokenFor(accountantUser)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/announcements/" + roleTechId)
                        .header("Authorization", "Bearer " + tokenFor(accountantUser)))
                .andExpect(status().isForbidden());

        // 5. Multi-role user (TECHNICIAN + RESIDENT in apt101) sees ALL_RESIDENTS + apt101 + ROLE(RESIDENT) + ROLE(TECHNICIAN)
        assertVisibleIds(multiRoleTechResidentUser, List.of(allId, apt101Id, roleResidentId, roleTechId));
        mockMvc.perform(get("/api/announcements/" + roleTechId)
                        .header("Authorization", "Bearer " + tokenFor(multiRoleTechResidentUser)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/announcements/" + apt101Id)
                        .header("Authorization", "Bearer " + tokenFor(multiRoleTechResidentUser)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/announcements/" + apt103Id)
                        .header("Authorization", "Bearer " + tokenFor(multiRoleTechResidentUser)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/announcements/" + roleAccountantId)
                        .header("Authorization", "Bearer " + tokenFor(multiRoleTechResidentUser)))
                .andExpect(status().isForbidden());

        // 6. Non-existent announcement ID returns 404
        mockMvc.perform(get("/api/announcements/999999")
                        .header("Authorization", "Bearer " + tokenFor(adminUser)))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Announcement creation validates targetRole and preserves personal notifications, unread count, and mark-read")
    void announcementValidationAndNotificationHistoryPreserved() throws Exception {
        mockMvc.perform(post("/api/announcements")
                        .header("Authorization", "Bearer " + tokenFor(adminUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "title", "Missing role",
                                "content", "Should fail",
                                "targetType", "ROLE"
                        ))))
                .andExpect(status().isBadRequest());

        createAnnouncement(managerUser, Map.of(
                "title", "Bảo trì kỹ thuật khẩn",
                "content", "Kiểm tra tủ điện tầng 1",
                "targetType", "ROLE",
                "targetRole", "TECHNICIAN",
                "announcementType", "URGENT"
        ));

        createAnnouncement(managerUser, Map.of(
                "title", "Thông báo riêng căn hộ A0103",
                "content", "Gửi cư dân căn A0103",
                "targetType", "APARTMENT",
                "targetApartmentId", apt103.getId(),
                "announcementType", "GENERAL"
        ));

        // Technician received notification and can check unread-count & mark read
        mockMvc.perform(get("/api/notifications/unread-count")
                        .header("Authorization", "Bearer " + tokenFor(technicianUser)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.unreadCount").value(1));

        MvcResult techNotifRes = mockMvc.perform(get("/api/notifications")
                        .header("Authorization", "Bearer " + tokenFor(technicianUser)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(1)))
                .andReturn();
        long techNotifId = objectMapper.readTree(techNotifRes.getResponse().getContentAsString())
                .path("data").path("content").get(0).path("id").asLong();

        // Other resident cannot mark technician's personal notification read -> 403
        mockMvc.perform(patch("/api/notifications/" + techNotifId + "/read")
                        .header("Authorization", "Bearer " + tokenFor(residentOtherUser)))
                .andExpect(status().isForbidden());

        // Technician marks notification read -> unreadCount becomes 0, history remains
        mockMvc.perform(patch("/api/notifications/" + techNotifId + "/read")
                        .header("Authorization", "Bearer " + tokenFor(technicianUser)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.read").value(true));

        mockMvc.perform(get("/api/notifications/unread-count")
                        .header("Authorization", "Bearer " + tokenFor(technicianUser)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.unreadCount").value(0));

        mockMvc.perform(get("/api/notifications")
                        .header("Authorization", "Bearer " + tokenFor(technicianUser)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(1)))
                .andExpect(jsonPath("$.data.content[0].read").value(true));
    }

    private long createAnnouncement(User creator, Map<String, Object> body) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/announcements")
                        .header("Authorization", "Bearer " + tokenFor(creator))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString())
                .path("data").path("id").asLong();
    }

    private void assertVisibleIds(User user, List<Long> expectedIds) throws Exception {
        MvcResult res = mockMvc.perform(get("/api/announcements?size=50")
                        .header("Authorization", "Bearer " + tokenFor(user)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode content = objectMapper.readTree(res.getResponse().getContentAsString())
                .path("data").path("content");
        List<Long> actualIds = new ArrayList<>();
        for (JsonNode item : content) {
            actualIds.add(item.path("id").asLong());
        }
        assertEquals(expectedIds.size(), actualIds.size(),
                "Mismatch for user " + user.getUsername() + ": expected " + expectedIds + ", got " + actualIds);
        assertTrue(actualIds.containsAll(expectedIds),
                "Expected all of " + expectedIds + " for user " + user.getUsername() + " but got " + actualIds);
    }

    private User createUserWithRoles(String username, String phone, RoleCode... roleCodes) {
        User user = User.builder()
                .username(username)
                .passwordHash(passwordEncoder.encode("SecretPass123"))
                .fullName("User " + username)
                .email(username + "@buildingcare.test")
                .phone(phone)
                .status(UserStatus.ACTIVE)
                .build();
        for (RoleCode roleCode : roleCodes) {
            Role role = roleRepository.findByCode(roleCode).orElseThrow();
            user.getUserRoles().add(UserRole.builder().user(user).role(role).build());
        }
        return userRepository.save(user);
    }

    private Resident createResident(User user) {
        return residentRepository.save(Resident.builder()
                .user(user)
                .fullName(user.getFullName())
                .email(user.getEmail())
                .phone(user.getPhone())
                .status("ACTIVE")
                .build());
    }

    private String tokenFor(User user) {
        User loaded = userRepository.findByUsernameWithRoles(user.getUsername()).orElseThrow();
        return jwtService.generateAccessToken(new CustomUserDetails(loaded));
    }
}
