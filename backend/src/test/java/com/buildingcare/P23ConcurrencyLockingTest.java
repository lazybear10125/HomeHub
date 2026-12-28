package com.buildingcare;

import com.buildingcare.entity.*;
import com.buildingcare.entity.enums.*;
import com.buildingcare.repository.*;
import com.buildingcare.security.CustomUserDetails;
import com.buildingcare.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:p23_concurrency_test;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_UPPER=false"
})
class P23ConcurrencyLockingTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;
    @Autowired private RoleRepository roleRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private BuildingRepository buildingRepository;
    @Autowired private FloorRepository floorRepository;
    @Autowired private ApartmentRepository apartmentRepository;
    @Autowired private ResidentRepository residentRepository;
    @Autowired private ResidencyRequestRepository residencyRequestRepository;
    @Autowired private ApartmentOwnerRepository apartmentOwnerRepository;
    @Autowired private ApartmentResidentRepository apartmentResidentRepository;

    private String managerToken;
    private ResidencyRequest pendingRequest;

    @BeforeEach
    void setUp() {
        residencyRequestRepository.deleteAll();
        apartmentOwnerRepository.deleteAll();
        apartmentResidentRepository.deleteAll();

        Role mgrRole = roleRepository.findByCode(RoleCode.MANAGER)
                .orElseGet(() -> roleRepository.save(Role.builder().code(RoleCode.MANAGER).name("Quản lý").build()));
        User mgr = userRepository.findByUsernameWithRoles("p23_manager").orElseGet(() -> {
            User u = User.builder()
                    .username("p23_manager").passwordHash(passwordEncoder.encode("Pass@12345"))
                    .fullName("Manager P23").email("p23_mgr@homehub.local").phone("0900002323")
                    .status(UserStatus.ACTIVE).build();
            u.getUserRoles().add(UserRole.builder().user(u).role(mgrRole).build());
            return userRepository.save(u);
        });
        managerToken = jwtService.generateAccessToken(new CustomUserDetails(mgr));

        Building b = buildingRepository.findAll().stream().findFirst().orElseGet(() ->
                buildingRepository.save(Building.builder().code("P23B").name("Tòa P23").status("ACTIVE").build()));
        Floor f = floorRepository.findByBuildingIdAndFloorNumber(b.getId(), 5)
                .orElseGet(() -> floorRepository.save(Floor.builder()
                        .building(b).floorNumber(5).name("Tầng 5").zoneType(FloorZoneType.RESIDENTIAL).status("ACTIVE").build()));
        Apartment apt = apartmentRepository.findByApartmentCodeAndDeletedAtIsNull("P23-A501").orElseGet(() ->
                apartmentRepository.save(Apartment.builder()
                        .building(b).floor(f).floorNumber(5).apartmentCode("P23-A501").apartmentNumber("A501")
                        .area(new BigDecimal("65.00")).roomCount(2).status(ApartmentStatus.EMPTY).build()));

        Resident res = residentRepository.save(Resident.builder()
                .fullName("Cư dân P23").phone("0911223344").email("p23_res@homehub.local").status("ACTIVE").build());

        pendingRequest = residencyRequestRepository.save(ResidencyRequest.builder()
                .resident(res)
                .apartment(apt)
                .requestType(ResidencyRequestType.TENANCY)
                .relationshipType(RelationshipType.TENANT)
                .status(ResidencyRequestStatus.PENDING)
                .startDate(LocalDate.now())
                .submittedAt(LocalDateTime.now())
                .activeDedupeKey(ResidencyRequest.buildDedupeKey(res.getId(), apt.getId(), ResidencyRequestType.TENANCY))
                .build());
    }

    @Test
    @DisplayName("P2.3: Concurrent double-approve on ResidencyRequest allows only one winner")
    void concurrentResidencyApproveAllowsOnlyOneWinner() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        Callable<Integer> task = () -> {
            ready.countDown();
            start.await(5, TimeUnit.SECONDS);
            var res = mockMvc.perform(post("/api/manager/residency-requests/" + pendingRequest.getId() + "/approve")
                            .header("Authorization", "Bearer " + managerToken))
                    .andReturn().getResponse();
            if (res.getStatus() != 200 && res.getStatus() != 409) {
                System.out.println("P23 UNEXPECTED STATUS " + res.getStatus() + ": " + res.getContentAsString());
            }
            return res.getStatus();
        };
        Future<Integer> f1 = pool.submit(task);
        Future<Integer> f2 = pool.submit(task);
        assertTrue(ready.await(5, TimeUnit.SECONDS));
        start.countDown();

        List<Integer> statuses = List.of(f1.get(10, TimeUnit.SECONDS), f2.get(10, TimeUnit.SECONDS));
        pool.shutdown();

        assertEquals(1, statuses.stream().filter(s -> s == 200).count(), "Exactly one approve must succeed: " + statuses);
        assertEquals(1, statuses.stream().filter(s -> s == 409).count(), "Second concurrent approve must fail with 409: " + statuses);

        ResidencyRequest updated = residencyRequestRepository.findById(pendingRequest.getId()).orElseThrow();
        assertEquals(ResidencyRequestStatus.APPROVED, updated.getStatus());
        assertNotNull(updated.getVersion());
    }
}
