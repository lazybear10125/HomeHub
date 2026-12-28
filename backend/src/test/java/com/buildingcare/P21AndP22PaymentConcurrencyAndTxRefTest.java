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
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:p21_payment_test;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_UPPER=false"
})
class P21AndP22PaymentConcurrencyAndTxRefTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;
    @Autowired private RoleRepository roleRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private BuildingRepository buildingRepository;
    @Autowired private FloorRepository floorRepository;
    @Autowired private ApartmentRepository apartmentRepository;
    @Autowired private InvoiceRepository invoiceRepository;
    @Autowired private PaymentRepository paymentRepository;

    private String accountantToken;
    private Invoice invoice;

    @BeforeEach
    void setUp() {
        paymentRepository.deleteAll();
        invoiceRepository.deleteAll();

        Role accRole = roleRepository.findByCode(RoleCode.ACCOUNTANT)
                .orElseGet(() -> roleRepository.save(Role.builder().code(RoleCode.ACCOUNTANT).name("Kế toán").build()));
        User acc = userRepository.findByUsernameWithRoles("p21_accountant").orElseGet(() -> {
            User u = User.builder()
                    .username("p21_accountant").passwordHash(passwordEncoder.encode("Pass@12345"))
                    .fullName("Kế toán P21").email("p21_acc@homehub.local").phone("0900002121")
                    .status(UserStatus.ACTIVE).build();
            u.getUserRoles().add(UserRole.builder().user(u).role(accRole).build());
            return userRepository.save(u);
        });
        accountantToken = jwtService.generateAccessToken(new CustomUserDetails(acc));

        Building b = buildingRepository.findAll().stream().findFirst().orElseGet(() ->
                buildingRepository.save(Building.builder().code("P21B").name("Tòa P21").status("ACTIVE").build()));
        Floor f = floorRepository.findByBuildingIdAndFloorNumber(b.getId(), 5)
                .orElseGet(() -> floorRepository.save(Floor.builder()
                        .building(b).floorNumber(5).name("Tầng 5").zoneType(FloorZoneType.RESIDENTIAL).status("ACTIVE").build()));
        Apartment apt = apartmentRepository.findByApartmentCodeAndDeletedAtIsNull("P21-A501").orElseGet(() ->
                apartmentRepository.save(Apartment.builder()
                        .building(b).floor(f).floorNumber(5).apartmentCode("P21-A501").apartmentNumber("A501")
                        .area(new BigDecimal("60.00")).roomCount(2).status(ApartmentStatus.OCCUPIED).build()));

        invoice = invoiceRepository.save(Invoice.builder()
                .invoiceCode("INV-P21-" + System.nanoTime())
                .apartment(apt).billingMonth(7).billingYear(2026)
                .dueDate(LocalDate.now().plusDays(10)).status(InvoiceStatus.UNPAID)
                .totalAmount(new BigDecimal("500000.00")).paidAmount(BigDecimal.ZERO)
                .remainingAmount(new BigDecimal("500000.00")).createdBy(acc).build());
    }

    @Test
    @DisplayName("P2.2: Rejected payment's transactionReference can be reused for a new payment while active txRef stays unique")
    void rejectedTransactionReferenceCanBeReused() throws Exception {
        MvcResult create1 = mockMvc.perform(post("/api/payments")
                        .header("Authorization", "Bearer " + accountantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "invoiceId", invoice.getId(),
                                "amount", 250000,
                                "paymentMethod", "BANK_TRANSFER",
                                "transactionReference", "TX-REUSE-001",
                                "autoConfirm", false))))
                .andExpect(status().isCreated())
                .andReturn();
        long pay1Id = objectMapper.readTree(create1.getResponse().getContentAsString()).path("data").path("id").asLong();

        // Duplicate while PENDING must still be rejected with 409
        mockMvc.perform(post("/api/payments")
                        .header("Authorization", "Bearer " + accountantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "invoiceId", invoice.getId(),
                                "amount", 250000,
                                "paymentMethod", "BANK_TRANSFER",
                                "transactionReference", "TX-REUSE-001",
                                "autoConfirm", false))))
                .andExpect(status().isConflict());

        // Reject pay1
        mockMvc.perform(post("/api/payments/" + pay1Id + "/reject")
                        .header("Authorization", "Bearer " + accountantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("reason", "Ảnh mờ, gửi lại"))))
                .andExpect(status().isOk());

        // Resubmit with same transactionReference must now succeed (201)
        MvcResult create2 = mockMvc.perform(post("/api/payments")
                        .header("Authorization", "Bearer " + accountantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "invoiceId", invoice.getId(),
                                "amount", 500000,
                                "paymentMethod", "BANK_TRANSFER",
                                "transactionReference", "TX-REUSE-001",
                                "autoConfirm", false))))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode data2 = objectMapper.readTree(create2.getResponse().getContentAsString()).path("data");
        assertEquals("TX-REUSE-001", data2.path("transactionReference").asText());
    }

    @Test
    @DisplayName("P2.1: Concurrent confirm and reject on same payment allow only one winner and keep invoice consistent")
    void concurrentConfirmAndRejectAllowsOnlyOneWinner() throws Exception {
        MvcResult create1 = mockMvc.perform(post("/api/payments")
                        .header("Authorization", "Bearer " + accountantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "invoiceId", invoice.getId(),
                                "amount", 500000,
                                "paymentMethod", "BANK_TRANSFER",
                                "transactionReference", "TX-RACE-001",
                                "autoConfirm", false))))
                .andExpect(status().isCreated())
                .andReturn();
        long payId = objectMapper.readTree(create1.getResponse().getContentAsString()).path("data").path("id").asLong();

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        Callable<Integer> confirmTask = () -> {
            ready.countDown();
            start.await(5, TimeUnit.SECONDS);
            return mockMvc.perform(post("/api/payments/" + payId + "/confirm")
                            .header("Authorization", "Bearer " + accountantToken))
                    .andReturn().getResponse().getStatus();
        };
        Callable<Integer> rejectTask = () -> {
            ready.countDown();
            start.await(5, TimeUnit.SECONDS);
            return mockMvc.perform(post("/api/payments/" + payId + "/reject")
                            .header("Authorization", "Bearer " + accountantToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of("reason", "Race reject"))))
                    .andReturn().getResponse().getStatus();
        };

        Future<Integer> f1 = pool.submit(confirmTask);
        Future<Integer> f2 = pool.submit(rejectTask);
        assertTrue(ready.await(5, TimeUnit.SECONDS));
        start.countDown();

        List<Integer> statuses = List.of(f1.get(10, TimeUnit.SECONDS), f2.get(10, TimeUnit.SECONDS));
        pool.shutdown();
        assertEquals(1, statuses.stream().filter(s -> s == 200).count(), "Only one of confirm/reject can succeed: " + statuses);

        Payment finalPay = paymentRepository.findById(payId).orElseThrow();
        Invoice finalInv = invoiceRepository.findById(invoice.getId()).orElseThrow();
        if (finalPay.getStatus() == PaymentStatus.CONFIRMED) {
            assertEquals(InvoiceStatus.PAID, finalInv.getStatus());
            assertEquals(0, new BigDecimal("500000.00").compareTo(finalInv.getPaidAmount()));
        } else {
            assertEquals(PaymentStatus.REJECTED, finalPay.getStatus());
            assertEquals(InvoiceStatus.UNPAID, finalInv.getStatus());
            assertEquals(0, BigDecimal.ZERO.compareTo(finalInv.getPaidAmount()));
        }
    }
}
