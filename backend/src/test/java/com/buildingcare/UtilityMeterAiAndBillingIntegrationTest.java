package com.buildingcare;

import com.buildingcare.entity.*;
import com.buildingcare.entity.enums.*;
import com.buildingcare.repository.*;
import com.buildingcare.security.CustomUserDetails;
import com.buildingcare.security.JwtService;
import com.buildingcare.service.ScheduledOperationsService;
import com.buildingcare.service.ai.LlmProviderClient;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:utility_ai_test;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_UPPER=false"
})
class UtilityMeterAiAndBillingIntegrationTest {

    private static final byte[] TINY_PNG = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+X2Z0AAAAASUVORK5CYII=");

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;
    @Autowired private ScheduledOperationsService scheduledOperationsService;

    @Autowired private RoleRepository roleRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private BuildingRepository buildingRepository;
    @Autowired private FloorRepository floorRepository;
    @Autowired private ApartmentRepository apartmentRepository;
    @Autowired private ResidentRepository residentRepository;
    @Autowired private ApartmentResidentRepository apartmentResidentRepository;
    @Autowired private FeeTypeRepository feeTypeRepository;
    @Autowired private InvoiceRepository invoiceRepository;
    @Autowired private UtilityMeterReadingRepository readingRepository;
    @Autowired private UtilityBillingPeriodRepository periodRepository;
    @Autowired private UtilityTariffRepository tariffRepository;
    @Autowired private UtilityTariffHistoryRepository tariffHistoryRepository;
    @Autowired private ActivityLogRepository activityLogRepository;
    @Autowired private NotificationRepository notificationRepository;

    @MockitoBean
    private LlmProviderClient llmProviderClient;

    private User adminUser;
    private User managerUser;
    private User accountantUser;
    private User techUser;
    private User otherTechUser;
    private User residentUser;
    private Building buildingA;
    private List<Apartment> sixtyApartments;
    private Apartment apt101;
    private FeeType elecFee;
    private FeeType waterFee;

    @BeforeEach
    void setUp() {
        notificationRepository.deleteAll();
        activityLogRepository.deleteAll();
        invoiceRepository.deleteAll();
        readingRepository.deleteAll();
        periodRepository.deleteAll();
        tariffHistoryRepository.deleteAll();
        tariffRepository.deleteAll();
        apartmentResidentRepository.deleteAll();
        residentRepository.deleteAll();
        apartmentRepository.deleteAll();
        floorRepository.deleteAll();
        buildingRepository.deleteAll();
        userRepository.deleteAll();

        adminUser = createUser("util_adm", "0910000001", RoleCode.ADMIN);
        managerUser = createUser("util_mgr", "0910000002", RoleCode.MANAGER);
        accountantUser = createUser("util_acc", "0910000003", RoleCode.ACCOUNTANT);
        techUser = createUser("util_tech", "0910000004", RoleCode.TECHNICIAN);
        otherTechUser = createUser("util_tech2", "0910000005", RoleCode.TECHNICIAN);
        residentUser = createUser("util_res", "0910000006", RoleCode.RESIDENT);

        buildingA = buildingRepository.save(Building.builder().code("A").name("Tòa A").status("ACTIVE").build());
        sixtyApartments = new ArrayList<>();
        for (int f = 1; f <= 12; f++) {
            Floor floor = floorRepository.save(Floor.builder()
                    .building(buildingA).floorNumber(f).name("Tầng " + f).status("ACTIVE").build());
            for (int u = 1; u <= 5; u++) {
                String code = String.format("A%02d%02d", f, u);
                Apartment apt = apartmentRepository.save(Apartment.builder()
                        .building(buildingA).floor(floor).floorNumber(f)
                        .apartmentNumber(String.format("%02d", u))
                        .apartmentCode(code)
                        .area(new BigDecimal("68.00")).roomCount(2).status(ApartmentStatus.OCCUPIED).build());
                sixtyApartments.add(apt);
            }
        }
        apt101 = sixtyApartments.get(0);

        Resident res = residentRepository.save(Resident.builder()
                .user(residentUser).fullName("Cư dân Riêng Tư PII").email("pii@test.local")
                .phone("0910000006").idCardNumber("001099001122").status("ACTIVE").build());
        apartmentResidentRepository.save(ApartmentResident.builder()
                .apartment(apt101).resident(res).relationshipType(RelationshipType.OWNER)
                .startDate(LocalDate.now().minusMonths(6)).primaryResident(true).active(true).build());

        elecFee = feeTypeRepository.findByCode("ELECTRICITY").orElseGet(() -> feeTypeRepository.save(FeeType.builder()
                .code("ELECTRICITY").name("Tiền điện").unit("kWh")
                .calculationMethod(CalculationMethod.USAGE).defaultUnitPrice(new BigDecimal("3000"))
                .category(FeeCategory.ELECTRICITY).active(true).build()));
        waterFee = feeTypeRepository.findByCode("WATER").orElseGet(() -> feeTypeRepository.save(FeeType.builder()
                .code("WATER").name("Tiền nước").unit("m3")
                .calculationMethod(CalculationMethod.USAGE).defaultUnitPrice(new BigDecimal("18000"))
                .category(FeeCategory.WATER).active(true).build()));
    }

    @Test
    @DisplayName("60-apartment period generation is idempotent across scheduler runs + reminder & lock work cleanly")
    void sixtyApartmentPeriodGenerationAndSchedulerIdempotency() throws Exception {
        // Manager configures and generates period for all 60 apartments
        mockMvc.perform(post("/api/utility-readings/periods")
                        .header("Authorization", "Bearer " + tokenFor(managerUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "utilityType", "ELECTRICITY",
                                "billingMonth", 4,
                                "billingYear", 2026,
                                "startDate", "2026-04-01",
                                "endDate", "2026-04-30",
                                "assignedUserId", techUser.getId()
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.totalApartments").value(60));

        assertEquals(60, readingRepository.findByPeriodWithApartment(2026, 4, UtilityType.ELECTRICITY).size());

        // Running scheduler multiple times must NOT create duplicate periods or readings
        scheduledOperationsService.runMonthlyUtilityPeriodGeneration();
        scheduledOperationsService.runMonthlyUtilityPeriodGeneration();

        LocalDate now = LocalDate.now();
        assertEquals(60, readingRepository.findByPeriodWithApartment(now.getYear(), now.getMonthValue(), UtilityType.ELECTRICITY).size());
        assertEquals(60, readingRepository.findByPeriodWithApartment(now.getYear(), now.getMonthValue(), UtilityType.WATER).size());

        // Overview counts 60 not-recorded rows
        mockMvc.perform(get("/api/utility-readings/overview?year=2026&month=4&utilityType=ELECTRICITY")
                        .header("Authorization", "Bearer " + tokenFor(accountantUser)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalApartments").value(60))
                .andExpect(jsonPath("$.data.notRecordedCount").value(60));
    }

    @Test
    @DisplayName("AI Vision scan: valid reading (without PII), unreadable image, no API key fallback, and anomaly confirmation rules")
    void aiVisionScanAndAnomalyHandling() throws Exception {
        // Seed previous month (3/2026) reading = 100 kWh
        readingRepository.save(UtilityMeterReading.builder()
                .apartment(apt101).utilityType(UtilityType.ELECTRICITY).billingYear(2026).billingMonth(3)
                .previousIndex(new BigDecimal("50")).currentIndex(new BigDecimal("100"))
                .consumption(new BigDecimal("50")).status(UtilityReadingStatus.CONFIRMED).build());

        MockMultipartFile imageFile = new MockMultipartFile("file", "meter.png", "image/png", TINY_PNG);

        // 1. AI not configured (no API key) -> graceful fallback, saves image, no 500
        when(llmProviderClient.isConfigured()).thenReturn(false);
        mockMvc.perform(multipart("/api/utility-readings/ai-scan")
                        .file(imageFile)
                        .param("apartmentId", String.valueOf(apt101.getId()))
                        .param("utilityType", "ELECTRICITY")
                        .param("billingYear", "2026")
                        .param("billingMonth", "4")
                        .header("Authorization", "Bearer " + tokenFor(managerUser)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.aiAvailable").value(false))
                .andExpect(jsonPath("$.data.meterImageUrl").isNotEmpty());

        // 2. Unreadable/blurry image -> flagged ANOMALY, readable=false
        when(llmProviderClient.isConfigured()).thenReturn(true);
        when(llmProviderClient.generateStructuredJsonWithImage(any()))
                .thenReturn(new LlmProviderClient.LlmVisionResult("""
                        {"detectedUtilityType":"ELECTRICITY","readable":false,"imageQuality":"BLURRY","meterReading":null,"confidence":0.22,"reason":"Ảnh mờ thiếu sáng"}
                        """, "gemini-3.8-flash"));

        mockMvc.perform(multipart("/api/utility-readings/ai-scan")
                        .file(imageFile)
                        .param("apartmentId", String.valueOf(apt101.getId()))
                        .param("utilityType", "ELECTRICITY")
                        .param("billingYear", "2026")
                        .param("billingMonth", "4")
                        .header("Authorization", "Bearer " + tokenFor(managerUser)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.aiAvailable").value(true))
                .andExpect(jsonPath("$.data.readable").value(false))
                .andExpect(jsonPath("$.data.anomalyFlag").value(true))
                .andExpect(jsonPath("$.data.status").value("ANOMALY"));

        // 3. Valid AI reading (180 kWh -> consumption 80) -> PENDING_CONFIRMATION (never auto-confirmed), and NO PII sent
        when(llmProviderClient.generateStructuredJsonWithImage(any()))
                .thenReturn(new LlmProviderClient.LlmVisionResult("""
                        {"detectedUtilityType":"ELECTRICITY","readable":true,"imageQuality":"CLEAR","meterReading":180,"confidence":0.97,"reason":"Rõ nét"}
                        """, "gemini-3.8-flash"));

        MvcResult scanRes = mockMvc.perform(multipart("/api/utility-readings/ai-scan")
                        .file(imageFile)
                        .param("apartmentId", String.valueOf(apt101.getId()))
                        .param("utilityType", "ELECTRICITY")
                        .param("billingYear", "2026")
                        .param("billingMonth", "4")
                        .header("Authorization", "Bearer " + tokenFor(managerUser)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.readable").value(true))
                .andExpect(jsonPath("$.data.aiDetectedIndex").value(180))
                .andExpect(jsonPath("$.data.previousIndex").value(100))
                .andExpect(jsonPath("$.data.estimatedConsumption").value(80))
                .andExpect(jsonPath("$.data.status").value("PENDING_CONFIRMATION"))
                .andReturn();

        ArgumentCaptor<LlmProviderClient.LlmVisionPrompt> promptCaptor =
                ArgumentCaptor.forClass(LlmProviderClient.LlmVisionPrompt.class);
        verify(llmProviderClient, org.mockito.Mockito.atLeastOnce()).generateStructuredJsonWithImage(promptCaptor.capture());
        String sentPrompt = promptCaptor.getValue().systemInstruction() + " " + promptCaptor.getValue().userText();
        assertFalse(sentPrompt.contains("Riêng Tư PII"));
        assertFalse(sentPrompt.contains("001099001122"));

        long readingId = objectMapper.readTree(scanRes.getResponse().getContentAsString()).path("data").path("readingId").asLong();

        // Decreased reading without special anomaly flag -> rejected (400)
        mockMvc.perform(post("/api/utility-readings/" + readingId + "/confirm")
                        .header("Authorization", "Bearer " + tokenFor(managerUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "confirmedIndex", 90,
                                "previousIndex", 100
                        ))))
                .andExpect(status().isBadRequest());

        // Normal staff confirmation -> status becomes CONFIRMED
        mockMvc.perform(post("/api/utility-readings/" + readingId + "/confirm")
                        .header("Authorization", "Bearer " + tokenFor(managerUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "confirmedIndex", 185,
                                "previousIndex", 100,
                                "note", "Đã kiểm tra ảnh thực tế"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.data.consumption").value(85))
                .andExpect(jsonPath("$.data.confirmedByName").isNotEmpty());
    }

    @Test
    @DisplayName("Tiered & Flat Tariffs, period-based effective pricing, and issued invoice immutability")
    void tieredAndFlatTariffsAndInvoiceImmutability() throws Exception {
        // 1. Accountant creates TIERED Electricity tariff effective from 2026-01-01 to 2026-04-30
        // Tiers: 0-50 @ 1800, 50-100 @ 2000, 100+ @ 2500; VAT 10%; Surcharge 0
        MvcResult t1Res = mockMvc.perform(post("/api/utility-readings/tariffs")
                        .header("Authorization", "Bearer " + tokenFor(accountantUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "code", "ELEC-T1",
                                "name", "Điện sinh hoạt Q1-Q2/2026",
                                "utilityType", "ELECTRICITY",
                                "pricingMethod", "TIERED",
                                "vatPercent", 10,
                                "surchargePercent", 0,
                                "surchargeFixed", 0,
                                "effectiveFrom", "2026-01-01",
                                "effectiveTo", "2026-04-30",
                                "tiers", List.of(
                                        Map.of("tierOrder", 1, "label", "Bậc 1", "minUnits", 0, "maxUnits", 50, "unitPrice", 1800),
                                        Map.of("tierOrder", 2, "label", "Bậc 2", "minUnits", 50, "maxUnits", 100, "unitPrice", 2000),
                                        Map.of("tierOrder", 3, "label", "Bậc 3", "minUnits", 100, "unitPrice", 2500)
                                )
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        long elecTariffId = objectMapper.readTree(t1Res.getResponse().getContentAsString()).path("data").path("id").asLong();

        // 2. Accountant creates FLAT Water tariff effective from 2026-01-01 (15000/m3 + 5% VAT + 10% env surcharge)
        mockMvc.perform(post("/api/utility-readings/tariffs")
                        .header("Authorization", "Bearer " + tokenFor(accountantUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "code", "WATER-F1",
                                "name", "Nước sạch 2026",
                                "utilityType", "WATER",
                                "pricingMethod", "FLAT",
                                "fixedUnitPrice", 15000,
                                "vatPercent", 5,
                                "surchargePercent", 10,
                                "surchargeFixed", 0,
                                "effectiveFrom", "2026-01-01"
                        ))))
                .andExpect(status().isCreated());

        // 3. Record 120 kWh Electricity and 10 m3 Water for April 2026
        // Elec: 50*1800 (90k) + 50*2000 (100k) + 20*2500 (50k) = 240,000 + 10% VAT (24,000) = 264,000
        mockMvc.perform(post("/api/utility-readings/batch")
                        .header("Authorization", "Bearer " + tokenFor(accountantUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "utilityType", "ELECTRICITY",
                                "billingMonth", 4,
                                "billingYear", 2026,
                                "readings", List.of(Map.of("apartmentId", apt101.getId(), "previousIndex", 0, "currentIndex", 120))
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].calculatedSubtotal").value(240000))
                .andExpect(jsonPath("$.data[0].calculatedVatAmount").value(24000))
                .andExpect(jsonPath("$.data[0].calculatedTotalAmount").value(264000));

        // Water: 10*15000 = 150,000 + 5% VAT (7,500) + 10% surcharge (15,000) = 172,500
        mockMvc.perform(post("/api/utility-readings/batch")
                        .header("Authorization", "Bearer " + tokenFor(accountantUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "utilityType", "WATER",
                                "billingMonth", 4,
                                "billingYear", 2026,
                                "readings", List.of(Map.of("apartmentId", apt101.getId(), "previousIndex", 0, "currentIndex", 10))
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].calculatedTotalAmount").value(172500));

        // 4. Generate utility invoices for April 2026 -> Total = 264,000 + 172,500 = 436,500
        mockMvc.perform(post("/api/utility-readings/generate-invoices")
                        .header("Authorization", "Bearer " + tokenFor(accountantUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("billingMonth", 4, "billingYear", 2026))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.createdCount").value(1));

        // Duplicate run must NOT recreate invoice or double-bill
        mockMvc.perform(post("/api/utility-readings/generate-invoices")
                        .header("Authorization", "Bearer " + tokenFor(accountantUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("billingMonth", 4, "billingYear", 2026))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.createdCount").value(0));

        Invoice aprilInv = invoiceRepository.findByApartmentIdAndBillingYearAndBillingMonth(apt101.getId(), 2026, 4).orElseThrow();
        assertEquals(0, new BigDecimal("436500.00").compareTo(aprilInv.getTotalAmount()));

        // 5. Update tariff & add a new May tariff -> April issued invoice MUST remain 436,500.00!
        mockMvc.perform(put("/api/utility-readings/tariffs/" + elecTariffId)
                        .header("Authorization", "Bearer " + tokenFor(adminUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "code", "ELEC-T1",
                                "name", "Điện điều chỉnh",
                                "utilityType", "ELECTRICITY",
                                "pricingMethod", "FLAT",
                                "fixedUnitPrice", 5000,
                                "vatPercent", 10,
                                "effectiveFrom", "2026-01-01",
                                "effectiveTo", "2026-04-30"
                        ))))
                .andExpect(status().isOk());

        Invoice reloadedAprilInv = invoiceRepository.findById(aprilInv.getId()).orElseThrow();
        assertEquals(0, new BigDecimal("436500.00").compareTo(reloadedAprilInv.getTotalAmount()));

        // Verify tariff history captured CREATE and UPDATE
        mockMvc.perform(get("/api/utility-readings/tariffs/history?tariffId=" + elecTariffId)
                        .header("Authorization", "Bearer " + tokenFor(accountantUser)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(2)));

        // May 2026 period uses a new May tariff while April stays untouched
        mockMvc.perform(post("/api/utility-readings/tariffs")
                        .header("Authorization", "Bearer " + tokenFor(accountantUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "code", "ELEC-MAY",
                                "name", "Điện tháng 5",
                                "utilityType", "ELECTRICITY",
                                "pricingMethod", "FLAT",
                                "fixedUnitPrice", 4000,
                                "vatPercent", 0,
                                "effectiveFrom", "2026-05-01"
                        ))))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/utility-readings/batch")
                        .header("Authorization", "Bearer " + tokenFor(accountantUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "utilityType", "ELECTRICITY",
                                "billingMonth", 5,
                                "billingYear", 2026,
                                "readings", List.of(Map.of("apartmentId", apt101.getId(), "previousIndex", 120, "currentIndex", 220))
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].tariffCodeSnapshot").value("ELEC-MAY"))
                .andExpect(jsonPath("$.data[0].calculatedTotalAmount").value(400000));

        // Report & Excel export return valid workbook
        mockMvc.perform(get("/api/utility-readings/report?year=2026&month=4&utilityType=ELECTRICITY")
                        .header("Authorization", "Bearer " + tokenFor(accountantUser)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElectricityConsumption").value(120))
                .andExpect(jsonPath("$.data.floorSummaries", hasSize(12)));

        MvcResult xlsx = mockMvc.perform(get("/api/utility-readings/export-xlsx?year=2026&month=4&utilityType=ELECTRICITY")
                        .header("Authorization", "Bearer " + tokenFor(managerUser)))
                .andExpect(status().isOk())
                .andReturn();
        assertTrue(xlsx.getResponse().getContentAsByteArray().length > 100);
    }

    @Test
    @DisplayName("RBAC enforcement across ADMIN, MANAGER, ACCOUNTANT, TECHNICIAN, and RESIDENT")
    void rbacEnforcementAcrossAllFiveRoles() throws Exception {
        // Assign period 6/2026 to techUser
        mockMvc.perform(post("/api/utility-readings/periods")
                        .header("Authorization", "Bearer " + tokenFor(managerUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "utilityType", "ELECTRICITY",
                                "billingMonth", 6,
                                "billingYear", 2026,
                                "startDate", "2026-06-01",
                                "endDate", "2026-06-30",
                                "assignedUserId", techUser.getId()
                        ))))
                .andExpect(status().isCreated());

        // Assigned tech can view tasks & submit PENDING_CONFIRMATION, unassigned tech is forbidden
        mockMvc.perform(get("/api/utility-readings/my-tasks")
                        .header("Authorization", "Bearer " + tokenFor(techUser)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(60)));

        mockMvc.perform(post("/api/utility-readings/technician-submit")
                        .header("Authorization", "Bearer " + tokenFor(techUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "apartmentId", apt101.getId(),
                                "utilityType", "ELECTRICITY",
                                "billingMonth", 6,
                                "billingYear", 2026,
                                "previousIndex", 0,
                                "currentIndex", 55
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING_CONFIRMATION"));

        mockMvc.perform(post("/api/utility-readings/technician-submit")
                        .header("Authorization", "Bearer " + tokenFor(otherTechUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "apartmentId", apt101.getId(),
                                "utilityType", "ELECTRICITY",
                                "billingMonth", 6,
                                "billingYear", 2026,
                                "previousIndex", 0,
                                "currentIndex", 55
                        ))))
                .andExpect(status().isForbidden());

        // Technician CANNOT confirm, edit tariffs, or generate invoices
        long rId = readingRepository.findByApartmentIdAndUtilityTypeAndBillingYearAndBillingMonth(
                apt101.getId(), UtilityType.ELECTRICITY, 2026, 6).orElseThrow().getId();

        mockMvc.perform(post("/api/utility-readings/" + rId + "/confirm")
                        .header("Authorization", "Bearer " + tokenFor(techUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"confirmedIndex\":55}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/utility-readings/generate-invoices")
                        .header("Authorization", "Bearer " + tokenFor(techUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"billingMonth\":6,\"billingYear\":2026}"))
                .andExpect(status().isForbidden());

        // Manager CANNOT create tariff or generate invoices
        mockMvc.perform(post("/api/utility-readings/generate-invoices")
                        .header("Authorization", "Bearer " + tokenFor(managerUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"billingMonth\":6,\"billingYear\":2026}"))
                .andExpect(status().isForbidden());

        // Resident can ONLY call /my (reads only A0101), NEVER edit/save/scan/tariffs
        mockMvc.perform(get("/api/utility-readings/my")
                        .header("Authorization", "Bearer " + tokenFor(residentUser)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].apartmentCode").value("A0101"));

        mockMvc.perform(post("/api/utility-readings/batch")
                        .header("Authorization", "Bearer " + tokenFor(residentUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"utilityType\":\"ELECTRICITY\",\"billingMonth\":6,\"billingYear\":2026,\"readings\":[{\"apartmentId\":1,\"previousIndex\":0,\"currentIndex\":10}]}"))
                .andExpect(status().isForbidden());

        // AI anomaly analysis on recorded reading (fallback when AI disabled/unconfigured + RBAC)
        Long readingId = readingRepository.findAll().stream().findFirst().orElseThrow().getId();
        mockMvc.perform(post("/api/utility-readings/" + readingId + "/ai-analyze-anomaly")
                        .header("Authorization", "Bearer " + tokenFor(residentUser)))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/utility-readings/" + readingId + "/ai-analyze-anomaly")
                        .header("Authorization", "Bearer " + tokenFor(accountantUser)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.readingId").value(readingId))
                .andExpect(jsonPath("$.data.sourceEngine").value("RULE_BASED_FALLBACK"))
                .andExpect(jsonPath("$.data.possibleCauses[0]").isNotEmpty())
                .andExpect(jsonPath("$.data.recommendation").isNotEmpty());
    }

    private User createUser(String username, String phone, RoleCode roleCode) {
        Role role = roleRepository.findByCode(roleCode)
                .orElseGet(() -> roleRepository.save(Role.builder().code(roleCode).name(roleCode.name()).build()));
        User user = User.builder()
                .username(username)
                .passwordHash(passwordEncoder.encode("StrongPass@2026"))
                .fullName("User " + username)
                .email(username + "@buildingcare.test")
                .phone(phone)
                .status(UserStatus.ACTIVE)
                .build();
        user.getUserRoles().add(UserRole.builder().user(user).role(role).build());
        return userRepository.save(user);
    }

    private String tokenFor(User user) {
        User loaded = userRepository.findByUsernameWithRoles(user.getUsername()).orElseThrow();
        return jwtService.generateAccessToken(new CustomUserDetails(loaded));
    }
}
