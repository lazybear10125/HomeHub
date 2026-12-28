package com.buildingcare;

import com.buildingcare.entity.*;
import com.buildingcare.entity.enums.*;
import com.buildingcare.repository.*;
import com.buildingcare.security.CustomUserDetails;
import com.buildingcare.security.JwtService;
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
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:p12_batch_test;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_UPPER=false"
})
class P12BatchAfterUtilityInvoicesTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;
    @Autowired private TransactionTemplate transactionTemplate;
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
    private Apartment apt1;
    private Apartment apt2;
    private FeeType elecFee;
    private FeeType mgmtFee;
    private FeeType cleanFee;

    @BeforeEach
    void setUp() {
        paymentRepository.deleteAll();
        invoiceRepository.deleteAll();
        utilityMeterReadingRepository.deleteAll();
        feeTypeRepository.deleteAll();

        Role accountantRole = roleRepository.findByCode(RoleCode.ACCOUNTANT)
                .orElseGet(() -> roleRepository.save(Role.builder().code(RoleCode.ACCOUNTANT).name("Kế toán").build()));
        User accountant = userRepository.findByUsernameWithRoles("p12_accountant").orElseGet(() -> {
            User u = User.builder()
                    .username("p12_accountant")
                    .passwordHash(passwordEncoder.encode("Pass@12345"))
                    .fullName("Kế toán P12")
                    .email("p12_acc@homehub.local")
                    .phone("0900001212")
                    .status(UserStatus.ACTIVE)
                    .build();
            u.getUserRoles().add(UserRole.builder().user(u).role(accountantRole).build());
            return userRepository.save(u);
        });
        accountantToken = jwtService.generateAccessToken(new CustomUserDetails(accountant));

        Building building = buildingRepository.findAll().stream().findFirst().orElseGet(() ->
                buildingRepository.save(Building.builder().code("P12B").name("Tòa P12").status("ACTIVE").build()));
        Floor floor = floorRepository.findByBuildingIdAndFloorNumber(building.getId(), 5)
                .orElseGet(() -> floorRepository.save(Floor.builder()
                        .building(building).floorNumber(5).name("Tầng 5").zoneType(FloorZoneType.RESIDENTIAL).status("ACTIVE").build()));

        apt1 = apartmentRepository.findByApartmentCodeAndDeletedAtIsNull("P12-A501").orElseGet(() ->
                apartmentRepository.save(Apartment.builder()
                        .building(building).floor(floor).floorNumber(5).apartmentCode("P12-A501").apartmentNumber("A501")
                        .area(new BigDecimal("80.00")).roomCount(2).status(ApartmentStatus.OCCUPIED).build()));
        apt2 = apartmentRepository.findByApartmentCodeAndDeletedAtIsNull("P12-A502").orElseGet(() ->
                apartmentRepository.save(Apartment.builder()
                        .building(building).floor(floor).floorNumber(5).apartmentCode("P12-A502").apartmentNumber("A502")
                        .area(new BigDecimal("60.00")).roomCount(2).status(ApartmentStatus.OCCUPIED).build()));

        elecFee = feeTypeRepository.save(FeeType.builder()
                .code("P12_ELEC_" + System.nanoTime()).name("Tiền điện").unit("kWh")
                .calculationMethod(CalculationMethod.USAGE).defaultUnitPrice(new BigDecimal("3000.00"))
                .category(FeeCategory.ELECTRICITY).active(true).build());
        mgmtFee = feeTypeRepository.save(FeeType.builder()
                .code("P12_MGMT_" + System.nanoTime()).name("Phí quản lý").unit("m2")
                .calculationMethod(CalculationMethod.PER_SQM).defaultUnitPrice(new BigDecimal("10000.00"))
                .category(FeeCategory.MANAGEMENT).active(true).build());
        cleanFee = feeTypeRepository.save(FeeType.builder()
                .code("P12_CLEAN_" + System.nanoTime()).name("Phí vệ sinh").unit("tháng")
                .calculationMethod(CalculationMethod.FIXED).defaultUnitPrice(new BigDecimal("50000.00"))
                .category(FeeCategory.OTHER).active(true).build());

        utilityMeterReadingRepository.save(UtilityMeterReading.builder()
                .apartment(apt1).utilityType(UtilityType.ELECTRICITY)
                .billingYear(2026).billingMonth(6)
                .previousIndex(BigDecimal.ZERO).currentIndex(new BigDecimal("50.00"))
                .consumption(new BigDecimal("50.00")).status(UtilityReadingStatus.CONFIRMED)
                .recordedAt(LocalDateTime.now()).confirmedAt(LocalDateTime.now()).build());
    }

    @Test
    @DisplayName("Batch invoice supplements existing UNPAID utility invoice without duplicating or overwriting custom items")
    void batchSupplementsExistingUnpaidUtilityInvoiceIdempotently() throws Exception {
        // Step 1: Generate utility-only invoice for apt1 (50 kWh * 3000 = 150,000)
        mockMvc.perform(post("/api/utility-readings/generate-invoices")
                        .header("Authorization", "Bearer " + accountantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "billingMonth", 6,
                                "billingYear", 2026,
                                "dueDate", LocalDate.now().plusDays(15).toString()
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.createdCount").value(1));

        // Customize the electricity line price on apt1's UNPAID invoice to verify batch does NOT overwrite it
        transactionTemplate.executeWithoutResult(status -> {
            Invoice inv1 = invoiceRepository.findByApartmentIdAndBillingYearAndBillingMonth(apt1.getId(), 2026, 6).orElseThrow();
            inv1.getItems().get(0).setUnitPriceSnapshot(new BigDecimal("3500.00"));
            inv1.getItems().get(0).setAmount(new BigDecimal("175000.00"));
            inv1.setTotalAmount(new BigDecimal("175000.00"));
            inv1.setRemainingAmount(new BigDecimal("175000.00"));
            invoiceRepository.save(inv1);
        });

        // Step 2: Run batch generate -> must supplement apt1 with mgmtFee (80*10000=800000) + cleanFee (50000)
        // while keeping custom electricity (175000) -> total = 1025000, AND create fresh invoice for apt2
        mockMvc.perform(post("/api/invoices/generate-batch")
                        .header("Authorization", "Bearer " + accountantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "billingMonth", 6,
                                "billingYear", 2026,
                                "dueDate", LocalDate.now().plusDays(15).toString()
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.createdCount").value(2));

        transactionTemplate.executeWithoutResult(status -> {
            Invoice inv1 = invoiceRepository.findByApartmentIdAndBillingYearAndBillingMonth(apt1.getId(), 2026, 6).orElseThrow();
            assertEquals(3, inv1.getItems().size(), "Existing utility invoice must now have 3 fee items");
            assertEquals(0, new BigDecimal("1025000.00").compareTo(inv1.getTotalAmount()),
                    "Custom electricity 175k + mgmt 800k + clean 50k = 1025000");
        });

        // Step 3: Run batch generate a second time -> idempotent, both already have all fees -> skippedCount = 2
        mockMvc.perform(post("/api/invoices/generate-batch")
                        .header("Authorization", "Bearer " + accountantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "billingMonth", 6,
                                "billingYear", 2026
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.createdCount").value(0))
                .andExpect(jsonPath("$.data.skippedCount").value(2));
    }

    @Test
    @DisplayName("Batch invoice never modifies PAID invoices and concurrent batch calls never duplicate items")
    void batchSkipsPaidInvoiceAndHandlesConcurrency() throws Exception {
        mockMvc.perform(post("/api/utility-readings/generate-invoices")
                        .header("Authorization", "Bearer " + accountantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "billingMonth", 6,
                                "billingYear", 2026))))
                .andExpect(status().isCreated());

        // Mark apt1's utility invoice as PAID
        transactionTemplate.executeWithoutResult(status -> {
            Invoice inv1 = invoiceRepository.findByApartmentIdAndBillingYearAndBillingMonth(apt1.getId(), 2026, 6).orElseThrow();
            inv1.setStatus(InvoiceStatus.PAID);
            inv1.setPaidAmount(inv1.getTotalAmount());
            inv1.setRemainingAmount(BigDecimal.ZERO);
            invoiceRepository.save(inv1);
        });

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        Callable<Integer> batchTask = () -> {
            ready.countDown();
            start.await(5, TimeUnit.SECONDS);
            return mockMvc.perform(post("/api/invoices/generate-batch")
                            .header("Authorization", "Bearer " + accountantToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of(
                                    "billingMonth", 6,
                                    "billingYear", 2026))))
                    .andReturn().getResponse().getStatus();
        };
        Future<Integer> f1 = pool.submit(batchTask);
        Future<Integer> f2 = pool.submit(batchTask);
        assertTrue(ready.await(5, TimeUnit.SECONDS));
        start.countDown();
        assertEquals(201, f1.get(10, TimeUnit.SECONDS));
        assertEquals(201, f2.get(10, TimeUnit.SECONDS));
        pool.shutdown();

        transactionTemplate.executeWithoutResult(status -> {
            Invoice paidInv = invoiceRepository.findByApartmentIdAndBillingYearAndBillingMonth(apt1.getId(), 2026, 6).orElseThrow();
            assertEquals(1, paidInv.getItems().size(), "PAID invoice must NOT be modified by batch");
            assertEquals(InvoiceStatus.PAID, paidInv.getStatus());

            Invoice apt2Inv = invoiceRepository.findByApartmentIdAndBillingYearAndBillingMonth(apt2.getId(), 2026, 6).orElseThrow();
            assertEquals(2, apt2Inv.getItems().size(), "Concurrent batch must NOT duplicate fee items");
        });
    }
}
