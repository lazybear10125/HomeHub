package com.buildingcare;

import com.buildingcare.entity.*;
import com.buildingcare.entity.enums.*;
import com.buildingcare.repository.*;
import com.buildingcare.security.CustomUserDetails;
import com.buildingcare.security.JwtService;
import com.buildingcare.service.FinanceService;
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
import java.util.*;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:p04_invoice_test;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_UPPER=false"
})
class P04InvoicePricingPreservationTest {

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
    @Autowired private UtilityTariffRepository utilityTariffRepository;
    @Autowired private InvoiceRepository invoiceRepository;
    @Autowired private PaymentRepository paymentRepository;
    @Autowired private FinanceService financeService;

    private String accountantToken;
    private Apartment apartment;
    private FeeType electricFee;
    private FeeType waterFee;
    private FeeType customServiceFee;
    private Invoice tieredInvoice;

    @BeforeEach
    void setUp() {
        paymentRepository.deleteAll();
        invoiceRepository.deleteAll();
        utilityTariffRepository.deleteAll();
        feeTypeRepository.deleteAll();

        Role accountantRole = roleRepository.findByCode(RoleCode.ACCOUNTANT)
                .orElseGet(() -> roleRepository.save(Role.builder().code(RoleCode.ACCOUNTANT).name("Kế toán").build()));

        User accountant = userRepository.findByUsernameWithRoles("p04_accountant").orElseGet(() -> {
            User u = User.builder()
                    .username("p04_accountant")
                    .passwordHash(passwordEncoder.encode("Pass@12345"))
                    .fullName("Kế toán P04")
                    .email("p04_acc@homehub.local")
                    .phone("0900000404")
                    .status(UserStatus.ACTIVE)
                    .build();
            u.getUserRoles().add(UserRole.builder().user(u).role(accountantRole).build());
            return userRepository.save(u);
        });
        accountantToken = jwtService.generateAccessToken(new CustomUserDetails(accountant));

        Building building = buildingRepository.findAll().stream().findFirst().orElseGet(() ->
                buildingRepository.save(Building.builder().code("P04B").name("Tòa P04").status("ACTIVE").build()));
        Floor floor = floorRepository.findByBuildingIdAndFloorNumber(building.getId(), 5)
                .orElseGet(() -> floorRepository.save(Floor.builder()
                        .building(building).floorNumber(5).name("Tầng 5").zoneType(FloorZoneType.RESIDENTIAL).status("ACTIVE").build()));
        apartment = apartmentRepository.findByApartmentCodeAndDeletedAtIsNull("P04-A501").orElseGet(() ->
                apartmentRepository.save(Apartment.builder()
                        .building(building).floor(floor).floorNumber(5).apartmentCode("P04-A501").apartmentNumber("A501")
                        .area(new BigDecimal("75.00")).roomCount(2).status(ApartmentStatus.OCCUPIED).build()));

        electricFee = feeTypeRepository.save(FeeType.builder()
                .code("P04_ELEC_" + System.nanoTime())
                .name("Tiền điện P04")
                .unit("kWh")
                .calculationMethod(CalculationMethod.USAGE)
                .defaultUnitPrice(new BigDecimal("2500.00"))
                .category(FeeCategory.ELECTRICITY)
                .active(true)
                .build());

        waterFee = feeTypeRepository.save(FeeType.builder()
                .code("P04_WATER_" + System.nanoTime())
                .name("Tiền nước P04")
                .unit("m3")
                .calculationMethod(CalculationMethod.USAGE)
                .defaultUnitPrice(new BigDecimal("10000.00"))
                .category(FeeCategory.WATER)
                .active(true)
                .build());

        customServiceFee = feeTypeRepository.save(FeeType.builder()
                .code("P04_CUSTOM_" + System.nanoTime())
                .name("Phí dịch vụ đặc biệt P04")
                .unit("lần")
                .calculationMethod(CalculationMethod.FIXED)
                .defaultUnitPrice(new BigDecimal("100000.00"))
                .category(FeeCategory.OTHER)
                .active(true)
                .build());

        UtilityTariff elecTariff = UtilityTariff.builder()
                .code("P04-ELEC-TIER")
                .name("Biểu giá điện bậc thang P04")
                .utilityType(UtilityType.ELECTRICITY)
                .pricingMethod(TariffPricingMethod.TIERED)
                .effectiveFrom(LocalDate.of(2025, 1, 1))
                .vatPercent(new BigDecimal("8.00"))
                .surchargePercent(BigDecimal.ZERO)
                .active(true)
                .tiers(new ArrayList<>())
                .build();
        elecTariff.getTiers().add(UtilityTariffTier.builder()
                .tariff(elecTariff).tierOrder(1).label("Bậc 1")
                .minUnits(BigDecimal.ZERO).maxUnits(new BigDecimal("50"))
                .unitPrice(new BigDecimal("1800")).build());
        elecTariff.getTiers().add(UtilityTariffTier.builder()
                .tariff(elecTariff).tierOrder(2).label("Bậc 2")
                .minUnits(new BigDecimal("50")).maxUnits(null)
                .unitPrice(new BigDecimal("3500")).build());
        utilityTariffRepository.save(elecTariff);

        UtilityTariff waterTariff = UtilityTariff.builder()
                .code("P04-WATER-TIER")
                .name("Biểu giá nước bậc thang P04")
                .utilityType(UtilityType.WATER)
                .pricingMethod(TariffPricingMethod.TIERED)
                .effectiveFrom(LocalDate.of(2025, 1, 1))
                .vatPercent(new BigDecimal("5.00"))
                .surchargePercent(new BigDecimal("10.00"))
                .active(true)
                .tiers(new ArrayList<>())
                .build();
        waterTariff.getTiers().add(UtilityTariffTier.builder()
                .tariff(waterTariff).tierOrder(1).label("Bậc 1")
                .minUnits(BigDecimal.ZERO).maxUnits(new BigDecimal("10"))
                .unitPrice(new BigDecimal("8000")).build());
        waterTariff.getTiers().add(UtilityTariffTier.builder()
                .tariff(waterTariff).tierOrder(2).label("Bậc 2")
                .minUnits(new BigDecimal("10")).maxUnits(null)
                .unitPrice(new BigDecimal("15000")).build());
        utilityTariffRepository.save(waterTariff);

        // Build an invoice with tiered electricity (100 kWh), tiered water (15 m3), and custom unit price (250,000 x 1)
        // Elec 100 kWh: 50*1800 + 50*3500 = 90000 + 175000 = 265000, +8% VAT = 286200 (weighted unitPrice = 2862.00 != default 2500)
        // Water 15 m3: 10*8000 + 5*15000 = 80000 + 75000 = 155000, +15% = 178250 (weighted unitPrice = 11883.33 != default 10000)
        // Custom: 1 * 250000 = 250000 (!= default 100000)
        // Total = 286200 + 178250 + 250000 = 714450.00
        tieredInvoice = Invoice.builder()
                .invoiceCode("INV-P04-" + System.nanoTime())
                .apartment(apartment)
                .createdBy(accountant)
                .billingMonth(4)
                .billingYear(2026)
                .dueDate(LocalDate.of(2026, 5, 15))
                .status(InvoiceStatus.UNPAID)
                .totalAmount(new BigDecimal("714450.00"))
                .paidAmount(BigDecimal.ZERO)
                .remainingAmount(new BigDecimal("714450.00"))
                .note("Hóa đơn gốc P04")
                .items(new ArrayList<>())
                .build();
        tieredInvoice.getItems().add(InvoiceItem.builder()
                .invoice(tieredInvoice).feeType(electricFee).feeNameSnapshot(electricFee.getName())
                .unitSnapshot("kWh").calculationMethodSnapshot(CalculationMethod.USAGE)
                .quantity(new BigDecimal("100.00")).unitPriceSnapshot(new BigDecimal("2862.00"))
                .amount(new BigDecimal("286200.00")).note("Biểu giá P04-ELEC-TIER")
                .calculationDetailJson("{\"tariff\":\"P04-ELEC-TIER\"}").build());
        tieredInvoice.getItems().add(InvoiceItem.builder()
                .invoice(tieredInvoice).feeType(waterFee).feeNameSnapshot(waterFee.getName())
                .unitSnapshot("m3").calculationMethodSnapshot(CalculationMethod.USAGE)
                .quantity(new BigDecimal("15.00")).unitPriceSnapshot(new BigDecimal("11883.33"))
                .amount(new BigDecimal("178250.00")).note("Biểu giá P04-WATER-TIER")
                .calculationDetailJson("{\"tariff\":\"P04-WATER-TIER\"}").build());
        tieredInvoice.getItems().add(InvoiceItem.builder()
                .invoice(tieredInvoice).feeType(customServiceFee).feeNameSnapshot(customServiceFee.getName())
                .unitSnapshot("lần").calculationMethodSnapshot(CalculationMethod.FIXED)
                .quantity(new BigDecimal("1.00")).unitPriceSnapshot(new BigDecimal("250000.00"))
                .amount(new BigDecimal("250000.00")).note("Giá thỏa thuận").build());
        tieredInvoice = invoiceRepository.save(tieredInvoice);
    }

    @Test
    @DisplayName("Editing note even when client resends unchanged items must preserve tiered & custom pricing")
    void editNoteWithUnchangedItemsPreservesTotalAndUnitPrices() throws Exception {
        List<Map<String, Object>> unchangedItems = tieredInvoice.getItems().stream()
                .map(it -> Map.<String, Object>of(
                        "feeTypeId", it.getFeeType().getId(),
                        "quantity", it.getQuantity()
                ))
                .toList();

        MvcResult res = mockMvc.perform(put("/api/invoices/" + tieredInvoice.getId())
                        .header("Authorization", "Bearer " + accountantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "note", "Chỉ cập nhật ghi chú",
                                "totalAmount", 1,
                                "items", unchangedItems
                        ))))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode data = objectMapper.readTree(res.getResponse().getContentAsString()).path("data");
        assertEquals(0, new BigDecimal("714450.00").compareTo(new BigDecimal(data.path("totalAmount").asText())),
                "Total amount must NOT change when only note is updated");
        assertEquals("Chỉ cập nhật ghi chú", data.path("note").asText());

        List<JsonNode> responseItems = new ArrayList<>();
        data.path("items").forEach(responseItems::add);
        assertTrue(responseItems.stream().anyMatch(i ->
                i.path("feeTypeId").asLong() == electricFee.getId()
                        && "Biểu giá P04-ELEC-TIER".equals(i.path("note").asText())
                        && new BigDecimal("286200.00").compareTo(new BigDecimal(i.path("amount").asText())) == 0));
        assertTrue(responseItems.stream().anyMatch(i ->
                i.path("feeTypeId").asLong() == customServiceFee.getId()
                        && new BigDecimal("250000.00").compareTo(new BigDecimal(i.path("unitPrice").asText())) == 0));
    }

    @Test
    @DisplayName("Editing dueDate without items or with null items preserves totalAmount; empty items list is rejected")
    void editDueDateWithoutItemsAndEmptyItemsValidation() throws Exception {
        MvcResult dueDateRes = mockMvc.perform(put("/api/invoices/" + tieredInvoice.getId())
                        .header("Authorization", "Bearer " + accountantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "dueDate", "2026-06-01",
                                "totalAmount", 999
                        ))))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode data = objectMapper.readTree(dueDateRes.getResponse().getContentAsString()).path("data");
        assertEquals(0, new BigDecimal("714450.00").compareTo(new BigDecimal(data.path("totalAmount").asText())));
        assertEquals("2026-06-01", data.path("dueDate").asText());

        mockMvc.perform(put("/api/invoices/" + tieredInvoice.getId())
                        .header("Authorization", "Bearer " + accountantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "note", "Empty items",
                                "items", List.of()
                        ))))
                .andExpect(status().isBadRequest());

        Invoice afterEmpty = invoiceRepository.findById(tieredInvoice.getId()).orElseThrow();
        assertEquals(0, new BigDecimal("714450.00").compareTo(afterEmpty.getTotalAmount()));
    }

    @Test
    @DisplayName("Changing electricity or water quantity recalculates only that line using utility tariff while preserving other lines")
    void changingUtilityQuantityUsesTariffAndPreservesOtherLines() throws Exception {
        // Change electricity from 100 -> 120 kWh: 50*1800 + 70*3500 = 90000 + 245000 = 335000, +8% VAT = 361800
        // Keep water 15 m3 (178250) and custom (250000) -> expected total = 361800 + 178250 + 250000 = 790050.00
        List<Map<String, Object>> updatedItems = List.of(
                Map.of("feeTypeId", electricFee.getId(), "quantity", new BigDecimal("120")),
                Map.of("feeTypeId", waterFee.getId(), "quantity", new BigDecimal("15.00")),
                Map.of("feeTypeId", customServiceFee.getId(), "quantity", new BigDecimal("1.00"))
        );

        MvcResult res = mockMvc.perform(put("/api/invoices/" + tieredInvoice.getId())
                        .header("Authorization", "Bearer " + accountantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("items", updatedItems))))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode data = objectMapper.readTree(res.getResponse().getContentAsString()).path("data");
        assertEquals(0, new BigDecimal("790050.00").compareTo(new BigDecimal(data.path("totalAmount").asText())),
                "Electricity 120 kWh must use tiered tariff (361800) while water & custom stay preserved");
    }

    @Test
    @DisplayName("Paid or cancelled invoices cannot be edited")
    void paidOrCancelledInvoiceCannotBeEdited() throws Exception {
        tieredInvoice.setStatus(InvoiceStatus.PAID);
        tieredInvoice.setPaidAmount(tieredInvoice.getTotalAmount());
        tieredInvoice.setRemainingAmount(BigDecimal.ZERO);
        invoiceRepository.save(tieredInvoice);

        mockMvc.perform(put("/api/invoices/" + tieredInvoice.getId())
                        .header("Authorization", "Bearer " + accountantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("note", "Sửa hóa đơn đã trả"))))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Concurrent invoice updates serialize safely and preserve pricing")
    void concurrentUpdatesPreservePricing() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        Callable<Integer> task1 = () -> {
            ready.countDown();
            start.await(5, TimeUnit.SECONDS);
            return mockMvc.perform(put("/api/invoices/" + tieredInvoice.getId())
                            .header("Authorization", "Bearer " + accountantToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of("note", "Concurrent 1"))))
                    .andReturn().getResponse().getStatus();
        };
        Callable<Integer> task2 = () -> {
            ready.countDown();
            start.await(5, TimeUnit.SECONDS);
            return mockMvc.perform(put("/api/invoices/" + tieredInvoice.getId())
                            .header("Authorization", "Bearer " + accountantToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of("dueDate", "2026-06-15"))))
                    .andReturn().getResponse().getStatus();
        };

        Future<Integer> f1 = pool.submit(task1);
        Future<Integer> f2 = pool.submit(task2);
        assertTrue(ready.await(5, TimeUnit.SECONDS));
        start.countDown();

        assertEquals(200, f1.get(10, TimeUnit.SECONDS));
        assertEquals(200, f2.get(10, TimeUnit.SECONDS));
        pool.shutdown();

        Invoice finalInv = invoiceRepository.findById(tieredInvoice.getId()).orElseThrow();
        assertEquals(0, new BigDecimal("714450.00").compareTo(finalInv.getTotalAmount()));
    }
}
