package com.buildingcare;

import com.buildingcare.config.DataInitializer;
import com.buildingcare.entity.*;
import com.buildingcare.entity.enums.*;
import com.buildingcare.repository.*;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:resident_deactivation_test;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_UPPER=false")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ResidentDeactivationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private DataInitializer dataInitializer;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private PasswordEncoder passwordEncoder;

    @Autowired private RoleRepository roleRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private RefreshTokenRepository refreshTokenRepository;
    @Autowired private BuildingRepository buildingRepository;
    @Autowired private FloorRepository floorRepository;
    @Autowired private ApartmentRepository apartmentRepository;
    @Autowired private ResidentRepository residentRepository;
    @Autowired private ApartmentResidentRepository apartmentResidentRepository;
    @Autowired private ApartmentOwnerRepository apartmentOwnerRepository;
    @Autowired private ApartmentContractRepository apartmentContractRepository;
    @Autowired private VehicleRepository vehicleRepository;
    @Autowired private ResidencyRequestRepository residencyRequestRepository;
    @Autowired private ResidentInvitationRepository residentInvitationRepository;
    @Autowired private ActivityLogRepository activityLogRepository;

    private String login(String username, String password) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode root = objectMapper.readTree(res.getResponse().getContentAsString());
        return root.path("data").path("accessToken").asText();
    }

    private User createUserWithRoles(String prefix, RoleCode... roleCodes) {
        String uid = UUID.randomUUID().toString().substring(0, 6);
        User user = User.builder()
                .username(prefix + "_" + uid)
                .passwordHash(passwordEncoder.encode("1"))
                .fullName(prefix + " " + uid)
                .email(prefix + "_" + uid + "@test.local")
                .phone("09" + Math.abs(uid.hashCode() % 100000000))
                .status(UserStatus.ACTIVE)
                .build();
        user = userRepository.save(user);
        for (RoleCode code : roleCodes) {
            Role role = roleRepository.findByCode(code).orElseThrow();
            user.getUserRoles().add(UserRole.builder().user(user).role(role).build());
        }
        return userRepository.save(user);
    }

    private Apartment createTestApartment(String suffix) {
        Building building = buildingRepository.save(Building.builder()
                .code("B-" + suffix)
                .name("Tòa " + suffix)
                .build());
        Floor floor = floorRepository.save(Floor.builder()
                .building(building)
                .floorNumber(5)
                .name("Tầng 5 " + suffix)
                .zoneType(FloorZoneType.RESIDENTIAL)
                .build());
        String shortSuffix = suffix.length() > 5 ? suffix.substring(0, 5) : suffix;
        return apartmentRepository.save(Apartment.builder()
                .building(building)
                .floor(floor)
                .floorNumber(5)
                .apartmentNumber("501-" + shortSuffix)
                .apartmentCode("A501-" + suffix)
                .area(new BigDecimal("65.00"))
                .status(ApartmentStatus.OCCUPIED)
                .build());
    }

    @Test
    void managerCannotDeactivateResidentButAdminIsBlockedWhenActiveRelationsOrContractsExist() throws Exception {
        dataInitializer.run();
        String adminToken = login("admin", "1");
        String managerToken = login("manager", "1");

        String uid = UUID.randomUUID().toString().substring(0, 6);
        Apartment apt = createTestApartment(uid);
        Resident resident = residentRepository.save(Resident.builder()
                .fullName("Cư dân Ràng Buộc " + uid)
                .phone("0911" + Math.abs(uid.hashCode() % 1000000))
                .email("blocked_" + uid + "@test.local")
                .status("ACTIVE")
                .build());

        // Non-ADMIN (MANAGER) is forbidden
        mockMvc.perform(post("/api/residents/" + resident.getId() + "/deactivate")
                        .header("Authorization", "Bearer " + managerToken))
                .andExpect(status().isForbidden());

        // 1) Active residency blocks deactivation
        ApartmentResident ar = apartmentResidentRepository.save(ApartmentResident.builder()
                .apartment(apt)
                .resident(resident)
                .relationshipType(RelationshipType.MEMBER)
                .startDate(LocalDate.now())
                .active(true)
                .build());

        mockMvc.perform(post("/api/residents/" + resident.getId() + "/deactivate")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("quan hệ cư trú")));

        ar.setActive(false);
        ar.setEndDate(LocalDate.now());
        apartmentResidentRepository.save(ar);

        // 2) Active ownership blocks deactivation
        ApartmentOwner ao = apartmentOwnerRepository.save(ApartmentOwner.builder()
                .apartment(apt)
                .resident(resident)
                .ownershipType(OwnershipType.SOLE)
                .ownershipPercentage(new BigDecimal("100.00"))
                .startDate(LocalDate.now())
                .active(true)
                .build());

        mockMvc.perform(post("/api/residents/" + resident.getId() + "/deactivate")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("sở hữu")));

        ao.setActive(false);
        ao.setEndDate(LocalDate.now());
        apartmentOwnerRepository.save(ao);

        // 3) Active contract where resident is signer blocks deactivation
        User adminUser = userRepository.findByUsernameWithRoles("admin").orElseThrow();
        ApartmentContract contract = apartmentContractRepository.save(ApartmentContract.builder()
                .apartment(apt)
                .signerResident(resident)
                .signerName(resident.getFullName())
                .signerRole(ContractSignerRole.TENANT)
                .contractCode("HD-" + uid)
                .contractType(ContractType.RENT)
                .startDate(LocalDate.now())
                .endDate(LocalDate.now().plusYears(1))
                .status(ContractStatus.ACTIVE)
                .createdBy(adminUser)
                .build());

        mockMvc.perform(post("/api/residents/" + resident.getId() + "/deactivate")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("hợp đồng còn hiệu lực")));

        // Resident was never auto-deactivated
        assertThat(residentRepository.findByIdAndDeletedAtIsNull(resident.getId())).isPresent();
        assertThat(contract.getStatus()).isEqualTo(ContractStatus.ACTIVE);
    }

    @Test
    void deactivateResidentSuccessLocksResidentOnlyUserRevokesTokensDeactivatesVehiclesCancelsPendingAndBlocksDuplicateIdCard() throws Exception {
        dataInitializer.run();
        String adminToken = login("admin", "1");

        String uid = UUID.randomUUID().toString().substring(0, 6);
        Apartment apt = createTestApartment("ok-" + uid);
        User residentUser = createUserWithRoles("res_only", RoleCode.RESIDENT);
        String idCard = "001" + Math.abs(uid.hashCode() % 1000000000);

        Resident resident = residentRepository.save(Resident.builder()
                .user(residentUser)
                .fullName("Nguyễn Văn Tạm Ngừng " + uid)
                .idCardNumber(idCard)
                .phone("0922" + Math.abs(uid.hashCode() % 1000000))
                .email("ok_" + uid + "@test.local")
                .status("ACTIVE")
                .build());

        RefreshToken rt = refreshTokenRepository.save(RefreshToken.builder()
                .user(residentUser)
                .tokenHash("hash_" + uid)
                .expiresAt(LocalDateTime.now().plusDays(7))
                .revoked(false)
                .build());

        Vehicle vehicle = vehicleRepository.save(Vehicle.builder()
                .apartment(apt)
                .resident(resident)
                .vehicleType(VehicleType.MOTORBIKE)
                .licensePlate("29A1-" + uid.toUpperCase())
                .status(VehicleStatus.ACTIVE)
                .registeredAt(LocalDate.now())
                .build());

        ResidencyRequest pendingReq = residencyRequestRepository.save(ResidencyRequest.builder()
                .resident(resident)
                .apartment(apt)
                .requestType(ResidencyRequestType.TENANCY)
                .relationshipType(RelationshipType.MEMBER)
                .status(ResidencyRequestStatus.PENDING)
                .activeDedupeKey("RES:" + resident.getId() + ":" + apt.getId())
                .startDate(LocalDate.now())
                .submittedAt(LocalDateTime.now())
                .build());

        User adminUser = userRepository.findByUsernameWithRoles("admin").orElseThrow();
        ResidentInvitation pendingInv = residentInvitationRepository.save(ResidentInvitation.builder()
                .apartment(apt)
                .invitedByUser(adminUser)
                .inviteeResident(resident)
                .inviteeName(resident.getFullName())
                .inviteePhone(resident.getPhone())
                .inviteeEmail(resident.getEmail())
                .relationshipType(RelationshipType.MEMBER)
                .invitationTokenHash("inv_" + uid)
                .status(InvitationStatus.PENDING)
                .startDate(LocalDate.now())
                .expiresAt(LocalDateTime.now().plusDays(3))
                .build());

        // Preview shows all affected items
        mockMvc.perform(get("/api/residents/" + resident.getId() + "/deactivation-preview")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.blocked").value(false))
                .andExpect(jsonPath("$.data.activeVehicleCount").value(1))
                .andExpect(jsonPath("$.data.pendingRequestCount").value(1))
                .andExpect(jsonPath("$.data.pendingInvitationCount").value(1))
                .andExpect(jsonPath("$.data.willLockAccount").value(true));

        // Execute deactivation
        mockMvc.perform(post("/api/residents/" + resident.getId() + "/deactivate")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.deactivatedVehicleCount").value(1))
                .andExpect(jsonPath("$.data.cancelledRequestCount").value(1))
                .andExpect(jsonPath("$.data.cancelledInvitationCount").value(1))
                .andExpect(jsonPath("$.data.accountLocked").value(true));

        Resident savedResident = residentRepository.findById(resident.getId()).orElseThrow();
        assertThat(savedResident.getDeletedAt()).isNotNull();
        assertThat(savedResident.getStatus()).isEqualTo("INACTIVE");
        assertThat(residentRepository.findByIdAndDeletedAtIsNull(resident.getId())).isEmpty();

        assertThat(vehicleRepository.findById(vehicle.getId()).orElseThrow().getStatus())
                .isEqualTo(VehicleStatus.INACTIVE);

        ResidencyRequest updatedReq = residencyRequestRepository.findById(pendingReq.getId()).orElseThrow();
        assertThat(updatedReq.getStatus()).isEqualTo(ResidencyRequestStatus.CANCELLED);
        assertThat(updatedReq.getActiveDedupeKey()).isNull();

        assertThat(residentInvitationRepository.findById(pendingInv.getId()).orElseThrow().getStatus())
                .isEqualTo(InvitationStatus.CANCELLED);

        assertThat(userRepository.findById(residentUser.getId()).orElseThrow().getStatus())
                .isEqualTo(UserStatus.LOCKED);
        assertThat(refreshTokenRepository.findById(rt.getId()).orElseThrow().isRevoked()).isTrue();

        assertThat(activityLogRepository.findAll().stream()
                .anyMatch(l -> "DEACTIVATE_RESIDENT".equals(l.getAction())
                        && resident.getId().equals(l.getEntityId()))).isTrue();

        // Re-creating a resident with the deactivated resident's CCCD returns 409 Conflict with restore guidance
        mockMvc.perform(post("/api/residents")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Người Mới\",\"idCardNumber\":\"" + idCard + "\",\"phone\":\"0988776655\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("khôi phục")));
    }

    @Test
    void deactivateResidentSkipsLockingUserWhenUserHasOtherStaffOrAdminRoles() throws Exception {
        dataInitializer.run();
        String adminToken = login("admin", "1");

        String uid = UUID.randomUUID().toString().substring(0, 6);
        User multiRoleUser = createUserWithRoles("staff_res", RoleCode.RESIDENT, RoleCode.MANAGER);

        Resident resident = residentRepository.save(Resident.builder()
                .user(multiRoleUser)
                .fullName("Nhân viên kiêm Cư dân " + uid)
                .phone("0933" + Math.abs(uid.hashCode() % 1000000))
                .status("ACTIVE")
                .build());

        RefreshToken rt = refreshTokenRepository.save(RefreshToken.builder()
                .user(multiRoleUser)
                .tokenHash("staff_hash_" + uid)
                .expiresAt(LocalDateTime.now().plusDays(7))
                .revoked(false)
                .build());

        mockMvc.perform(post("/api/residents/" + resident.getId() + "/deactivate")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accountLocked").value(false))
                .andExpect(jsonPath("$.data.accountLockSkippedReason").value(org.hamcrest.Matchers.containsString("MANAGER")));

        assertThat(userRepository.findById(multiRoleUser.getId()).orElseThrow().getStatus())
                .isEqualTo(UserStatus.ACTIVE);
        assertThat(refreshTokenRepository.findById(rt.getId()).orElseThrow().isRevoked()).isFalse();
    }
}
