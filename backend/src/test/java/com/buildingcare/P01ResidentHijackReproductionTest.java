package com.buildingcare;

import com.buildingcare.entity.*;
import com.buildingcare.entity.enums.*;
import com.buildingcare.repository.*;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:p01_hijack_test;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_UPPER=false"
})
class P01ResidentHijackReproductionTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private RoleRepository roleRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private ResidentRepository residentRepository;
    @Autowired private BuildingRepository buildingRepository;
    @Autowired private FloorRepository floorRepository;
    @Autowired private ApartmentRepository apartmentRepository;
    @Autowired private ApartmentResidentRepository apartmentResidentRepository;
    @Autowired private InvoiceRepository invoiceRepository;
    @Autowired private RefreshTokenRepository refreshTokenRepository;
    @Autowired private ActivityLogRepository activityLogRepository;

    private Resident unlinkedResident;
    private Apartment victimApartment;
    private Invoice victimInvoice;

    @BeforeEach
    void setup() {
        activityLogRepository.deleteAll();
        refreshTokenRepository.deleteAll();
        invoiceRepository.deleteAll();
        apartmentResidentRepository.deleteAll();
        residentRepository.deleteAll();
        apartmentRepository.deleteAll();
        floorRepository.deleteAll();
        buildingRepository.deleteAll();
        userRepository.deleteAll();

        roleRepository.findByCode(RoleCode.RESIDENT)
                .orElseGet(() -> roleRepository.save(Role.builder().code(RoleCode.RESIDENT).name("RESIDENT").build()));
        User admin = userRepository.save(User.builder()
                .username("p01_admin").passwordHash("hash").fullName("Admin")
                .email("p01_admin@test.local").phone("0900000001").status(UserStatus.ACTIVE).build());

        Building b = buildingRepository.save(Building.builder().code("A").name("Tòa A").status("ACTIVE").build());
        Floor f5 = floorRepository.save(Floor.builder().building(b).floorNumber(5).name("Tầng 5")
                .zoneType(FloorZoneType.RESIDENTIAL).status("ACTIVE").build());
        victimApartment = apartmentRepository.save(Apartment.builder()
                .building(b).floor(f5).floorNumber(5).apartmentNumber("01").apartmentCode("A0501")
                .area(new BigDecimal("70")).roomCount(2).status(ApartmentStatus.OCCUPIED).build());

        unlinkedResident = residentRepository.save(Resident.builder()
                .user(null)
                .fullName("Nạn Nhân Cư Dân")
                .email("victim.resident@homehub.test")
                .phone("0988777666")
                .status("ACTIVE")
                .build());

        apartmentResidentRepository.save(ApartmentResident.builder()
                .apartment(victimApartment)
                .resident(unlinkedResident)
                .relationshipType(RelationshipType.OWNER)
                .primaryResident(true)
                .active(true)
                .startDate(LocalDate.of(2025, 1, 1))
                .build());

        victimInvoice = invoiceRepository.save(Invoice.builder()
                .invoiceCode("INV-VICTIM-0501")
                .apartment(victimApartment)
                .billingMonth(12)
                .billingYear(2026)
                .dueDate(LocalDate.of(2026, 12, 31))
                .totalAmount(new BigDecimal("2500000"))
                .paidAmount(BigDecimal.ZERO)
                .remainingAmount(new BigDecimal("2500000"))
                .status(InvoiceStatus.UNPAID)
                .createdBy(admin)
                .build());
    }

    @Test
    @DisplayName("P0.1: Registering with existing unlinked Resident email must NOT hijack Resident profile or apartment")
    void registerWithExistingResidentEmailMustBeRejected() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
                "fullName", "Attacker",
                "username", "attacker_email",
                "email", "victim.resident@homehub.test",
                "phone", "0911222333",
                "password", "Pass@1234",
                "confirmPassword", "Pass@1234"
        ));

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict());

        Resident reloaded = residentRepository.findById(unlinkedResident.getId()).orElseThrow();
        assertNull(reloaded.getUser(), "Unlinked resident must remain unlinked");
    }

    @Test
    @DisplayName("P0.1: Registering with existing unlinked Resident phone must NOT hijack Resident profile")
    void registerWithExistingResidentPhoneMustBeRejected() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
                "fullName", "Attacker Phone",
                "username", "attacker_phone",
                "email", "attacker.unique@homehub.test",
                "phone", "0988777666",
                "password", "Pass@1234",
                "confirmPassword", "Pass@1234"
        ));

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isConflict());

        Resident reloaded = residentRepository.findById(unlinkedResident.getId()).orElseThrow();
        assertNull(reloaded.getUser(), "Unlinked resident must remain unlinked");
    }

    @Test
    @DisplayName("P0.1: Fresh registration succeeds and cannot access victim apartment or invoice by ID")
    void freshRegistrationCannotAccessVictimResources() throws Exception {
        String body = objectMapper.writeValueAsString(Map.of(
                "fullName", "New Legit User",
                "username", "legit_new_user",
                "email", "legit.new@homehub.test",
                "phone", "0912345678",
                "password", "Pass@1234",
                "confirmPassword", "Pass@1234"
        ));

        MvcResult res = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode data = objectMapper.readTree(res.getResponse().getContentAsString()).path("data");
        String token = data.path("accessToken").asText();

        mockMvc.perform(get("/api/invoices/" + victimInvoice.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("P0.1: Concurrent registrations with same phone allow at most one success")
    void concurrentDuplicateRegistrations() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        Callable<Integer> task1 = () -> mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", "Concurrent One",
                                "username", "conc_user_1",
                                "email", "conc1@homehub.test",
                                "phone", "0977111222",
                                "password", "Pass@1234",
                                "confirmPassword", "Pass@1234"
                        ))))
                .andReturn().getResponse().getStatus();
        Callable<Integer> task2 = () -> mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "fullName", "Concurrent Two",
                                "username", "conc_user_2",
                                "email", "conc2@homehub.test",
                                "phone", "0977111222",
                                "password", "Pass@1234",
                                "confirmPassword", "Pass@1234"
                        ))))
                .andReturn().getResponse().getStatus();

        List<Future<Integer>> futures = pool.invokeAll(List.of(task1, task2));
        pool.shutdown();
        int s1 = futures.get(0).get();
        int s2 = futures.get(1).get();
        long successCount = List.of(s1, s2).stream().filter(s -> s == 200 || s == 201).count();
        assertTrue(successCount <= 1, "At most one concurrent registration with same phone may succeed, got statuses: " + s1 + ", " + s2);
    }
}
