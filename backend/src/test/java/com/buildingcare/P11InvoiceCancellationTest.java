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
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:p11_cancel_test;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_UPPER=false"
})
class P11InvoiceCancellationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;
    @Autowired private RoleRepository roleRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private BuildingRepository buildingRepository;
    @Autowired private FloorRepository floorRepository;
    @Autowired private ApartmentRepository apartmentRepository;
    @Autowired private FeeTypeRepository feeTypeRepository;
    @Autowired private UtilityMeterReadingRepository utilityMeterReadingRepository;
    @Autowired private InvoiceRepository invoiceRepository;
    @Autowired private PaymentRepository paymentRepository;

    private String accountantToken;
    private Apartment apartment;
    private FeeType electricFee;
    private UtilityMeterReading elecReading;

    @BeforeEach
    void setUp() {
        paymentRepository.deleteAll();
        invoiceRepository.deleteAll();
        utilityMeterReadingRepository.deleteAll();
        feeTypeRepository.deleteAll();

        Role accountantRole = roleRepository.findByCode(RoleCode.ACCOUNTANT)
                .orElseGet(() -> roleRepository.save(Role.builder().code(RoleCode.ACCOUNTANT).name("Kế toán").build()));
        User accountant = userRepository.findByUsernameWithRoles("p11_accountant").orElseGet(() -> {
            User u = User.builder()
                    .username("p11_accountant")
                    .passwordHash(passwordEncoder.encode("Pass@12345"))
                    .fullName("Kế toán P11")
                    .email("p11_acc@homehub.local")
                    .phone("0900001111")
                    .status(UserStatus.ACTIVE)
                    .build();
            u.getUserRoles().add(UserRole.builder().user(u).role(accountantRole).build());
            return userRepository.save(u);
        });
        accountantToken = jwtService.generateAccessToken(new CustomUserDetails(accountant));

        Building building = buildingRepository.findAll().stream().findFirst().orElseGet(() ->
                buildingRepository.save(Building.builder().code("P11B").name("Tòa P11").status("ACTIVE").build()));
        Floor floor = floorRepository.findByBuildingIdAndFloorNumber(building.getId(), 5)
                .orElseGet(() -> floorRepository.save(Floor.builder()
                        .building(building).floorNumber(5).name("Tầng 5").zoneType(FloorZoneType.RESIDENTIAL).status("ACTIVE").build()));
        apartment = apartmentRepository.findByApartmentCodeAndDeletedAtIsNull("P11-A501").orElseGet(() ->
                apartmentRepository.save(Apartment.builder()
                        .building(building).floor(floor).floorNumber(5).apartmentCode("P11-A501").apartmentNumber("A501")
                        .area(new BigDecimal("70.00")).roomCount(2).status(ApartmentStatus.OCCUPIED).build()));

        electricFee = feeTypeRepository.save(FeeType.builder()
                .code("P11_ELEC_" + System.nanoTime())
                .name("Tiền điện P11")
                .unit("kWh")
                .calculationMethod(CalculationMethod.USAGE)
                .defaultUnitPrice(new BigDecimal("3000.00"))
                .category(FeeCategory.ELECTRICITY)
                .active(true)
                .build());

        elecReading = utilityMeterReadingRepository.save(UtilityMeterReading.builder()
                .apartment(apartment)
                .utilityType(UtilityType.ELECTRICITY)
                .billingYear(2026)
                .billingMonth(5)
                .previousIndex(new BigDecimal("100.00"))
                .currentIndex(new BigDecimal("180.00"))
                .consumption(new BigDecimal("80.00"))
                .status(UtilityReadingStatus.CONFIRMED)
                .recordedAt(LocalDateTime.now())
                .confirmedAt(LocalDateTime.now())
                .build());
    }

    @Test
    @DisplayName("Cancelling unpaid invoice keeps history, releases utility meter readings, and allows re-creating invoice for same period")
    void cancelUnpaidInvoiceReleasesReadingAndAllowsRecreate() throws Exception {
        // 1. Create initial invoice
        MvcResult create1 = mockMvc.perform(post("/api/invoices")
                        .header("Authorization", "Bearer " + accountantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "apartmentId", apartment.getId(),
                                "billingMonth", 5,
                                "billingYear", 2026,
                                "dueDate", LocalDate.now().plusDays(15).toString()
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode inv1Data = objectMapper.readTree(create1.getResponse().getContentAsString()).path("data");
        long inv1Id = inv1Data.path("id").asLong();
        String inv1Code = inv1Data.path("invoiceCode").asText();

        UtilityMeterReading billedReading = utilityMeterReadingRepository.findById(elecReading.getId()).orElseThrow();
        assertEquals(UtilityReadingStatus.BILLED, billedReading.getStatus());
        assertEquals(inv1Id, billedReading.getBilledInvoiceId());

        // 2. Cancel invoice
        mockMvc.perform(post("/api/invoices/" + inv1Id + "/cancel")
                        .header("Authorization", "Bearer " + accountantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("reason", "Sai chỉ số cần lập lại"))))
                .andExpect(status().isOk());

        // Old invoice preserved as CANCELLED, reading released back to CONFIRMED
        Invoice cancelledInv = invoiceRepository.findById(inv1Id).orElseThrow();
        assertEquals(InvoiceStatus.CANCELLED, cancelledInv.getStatus());
        UtilityMeterReading releasedReading = utilityMeterReadingRepository.findById(elecReading.getId()).orElseThrow();
        assertEquals(UtilityReadingStatus.CONFIRMED, releasedReading.getStatus());
        assertNull(releasedReading.getBilledInvoiceId());

        // 3. Re-create invoice for same apartment & period
        MvcResult create2 = mockMvc.perform(post("/api/invoices")
                        .header("Authorization", "Bearer " + accountantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "apartmentId", apartment.getId(),
                                "billingMonth", 5,
                                "billingYear", 2026,
                                "dueDate", LocalDate.now().plusDays(15).toString()
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode inv2Data = objectMapper.readTree(create2.getResponse().getContentAsString()).path("data");
        long inv2Id = inv2Data.path("id").asLong();
        String inv2Code = inv2Data.path("invoiceCode").asText();

        assertNotEquals(inv1Id, inv2Id);
        assertNotEquals(inv1Code, inv2Code);
        assertTrue(invoiceRepository.findById(inv1Id).isPresent(), "Cancelled invoice history must remain in DB");
        assertEquals(2, invoiceRepository.findAll().size());

        UtilityMeterReading rebilledReading = utilityMeterReadingRepository.findById(elecReading.getId()).orElseThrow();
        assertEquals(UtilityReadingStatus.BILLED, rebilledReading.getStatus());
        assertEquals(inv2Id, rebilledReading.getBilledInvoiceId());
    }

    @Test
    @DisplayName("Concurrent invoice creation for same period allows only one active invoice")
    void concurrentRecreateAllowsOnlyOneActiveInvoice() throws Exception {
        MvcResult create1 = mockMvc.perform(post("/api/invoices")
                        .header("Authorization", "Bearer " + accountantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "apartmentId", apartment.getId(),
                                "billingMonth", 5,
                                "billingYear", 2026))))
                .andExpect(status().isCreated())
                .andReturn();
        long inv1Id = objectMapper.readTree(create1.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(post("/api/invoices/" + inv1Id + "/cancel")
                        .header("Authorization", "Bearer " + accountantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("reason", "Hủy để tạo lại"))))
                .andExpect(status().isOk());

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        Callable<Integer> reqTask = () -> {
            ready.countDown();
            start.await(5, TimeUnit.SECONDS);
            return mockMvc.perform(post("/api/invoices")
                            .header("Authorization", "Bearer " + accountantToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of(
                                    "apartmentId", apartment.getId(),
                                    "billingMonth", 5,
                                    "billingYear", 2026))))
                    .andReturn().getResponse().getStatus();
        };

        Future<Integer> f1 = pool.submit(reqTask);
        Future<Integer> f2 = pool.submit(reqTask);
        assertTrue(ready.await(5, TimeUnit.SECONDS));
        start.countDown();

        List<Integer> statuses = List.of(f1.get(10, TimeUnit.SECONDS), f2.get(10, TimeUnit.SECONDS));
        pool.shutdown();
        assertEquals(1, statuses.stream().filter(s -> s == 201).count(), "Exactly one concurrent create must succeed, got: " + statuses);
        assertEquals(1, statuses.stream().filter(s -> s == 409).count(), "Other concurrent create must fail with 409, got: " + statuses);
    }

    @Test
    @DisplayName("Paid invoice cannot be cancelled")
    void paidInvoiceCannotBeCancelled() throws Exception {
        MvcResult create1 = mockMvc.perform(post("/api/invoices")
                        .header("Authorization", "Bearer " + accountantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "apartmentId", apartment.getId(),
                                "billingMonth", 5,
                                "billingYear", 2026))))
                .andExpect(status().isCreated())
                .andReturn();
        long inv1Id = objectMapper.readTree(create1.getResponse().getContentAsString()).path("data").path("id").asLong();
        Invoice inv = invoiceRepository.findById(inv1Id).orElseThrow();
        inv.setStatus(InvoiceStatus.PAID);
        inv.setPaidAmount(inv.getTotalAmount());
        inv.setRemainingAmount(BigDecimal.ZERO);
        invoiceRepository.save(inv);

        mockMvc.perform(post("/api/invoices/" + inv1Id + "/cancel")
                        .header("Authorization", "Bearer " + accountantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("reason", "Thử hủy hóa đơn đã trả"))))
                .andExpect(status().isBadRequest());
    }
}
