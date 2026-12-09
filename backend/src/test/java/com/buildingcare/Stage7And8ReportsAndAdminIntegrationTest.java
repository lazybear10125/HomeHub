package com.buildingcare;

import com.buildingcare.entity.*;
import com.buildingcare.entity.enums.*;
import com.buildingcare.repository.*;
import com.buildingcare.security.CustomUserDetails;
import com.buildingcare.security.JwtService;
import com.buildingcare.service.DashboardService;
import com.buildingcare.service.ExcelExportService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:stage7_8_test;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_UPPER=false"
})
class Stage7And8ReportsAndAdminIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;
    @Autowired private DashboardService dashboardService;

    @Autowired private RoleRepository roleRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private BuildingRepository buildingRepository;
    @Autowired private FloorRepository floorRepository;
    @Autowired private ApartmentRepository apartmentRepository;
    @Autowired private ResidentRepository residentRepository;
    @Autowired private ApartmentResidentRepository apartmentResidentRepository;
    @Autowired private FeeTypeRepository feeTypeRepository;
    @Autowired private PaymentAccountRepository paymentAccountRepository;
    @Autowired private InvoiceRepository invoiceRepository;
    @Autowired private PaymentRepository paymentRepository;
    @Autowired private ComplaintCategoryRepository categoryRepository;
    @Autowired private ComplaintAssignmentRepository assignmentRepository;
    @Autowired private ComplaintRepository complaintRepository;
    @Autowired private BuildingDocumentRepository buildingDocumentRepository;
    @Autowired private ActivityLogRepository activityLogRepository;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private AnnouncementRepository announcementRepository;

    private User adminUser;
    private User managerUser;
    private User accountantUser;
    private User techUser;
    private User resident1User;
    private User resident2User;
    private Apartment apt101;
    private Apartment apt102;
    private Resident res1;
    private ComplaintCategory catTech;
    private FeeType mgmtFee;

    @BeforeEach
    void setUp() {
        notificationRepository.deleteAll();
        announcementRepository.deleteAll();
        buildingDocumentRepository.deleteAll();
        activityLogRepository.deleteAll();
        paymentRepository.deleteAll();
        invoiceRepository.deleteAll();
        assignmentRepository.deleteAll();
        complaintRepository.deleteAll();
        apartmentResidentRepository.deleteAll();
        residentRepository.deleteAll();
        apartmentRepository.deleteAll();
        floorRepository.deleteAll();
        buildingRepository.deleteAll();
        userRepository.deleteAll();

        adminUser = createUser("s78_adm", "0978000001", RoleCode.ADMIN);
        managerUser = createUser("s78_mgr", "0978000002", RoleCode.MANAGER);
        accountantUser = createUser("s78_acc", "0978000003", RoleCode.ACCOUNTANT);
        techUser = createUser("s78_tech", "0978000004", RoleCode.TECHNICIAN);
        resident1User = createUser("s78_res1", "0978000005", RoleCode.RESIDENT);
        resident2User = createUser("s78_res2", "0978000006", RoleCode.RESIDENT);

        Building b = buildingRepository.save(Building.builder().code("A").name("Tòa A").status("ACTIVE").build());
        Floor f = floorRepository.save(Floor.builder().building(b).floorNumber(1).name("Tầng 1").status("ACTIVE").build());
        apt101 = apartmentRepository.save(Apartment.builder()
                .building(b).floor(f).floorNumber(1).apartmentNumber("01").apartmentCode("A0101")
                .area(new BigDecimal("70.00")).roomCount(2).status(ApartmentStatus.OCCUPIED).build());
        apt102 = apartmentRepository.save(Apartment.builder()
                .building(b).floor(f).floorNumber(1).apartmentNumber("02").apartmentCode("A0102")
                .area(new BigDecimal("80.00")).roomCount(3).status(ApartmentStatus.OCCUPIED).build());

        res1 = residentRepository.save(Resident.builder()
                .user(resident1User).fullName("Cư dân 1").email(resident1User.getEmail())
                .phone(resident1User.getPhone()).status("ACTIVE").build());
        Resident res2 = residentRepository.save(Resident.builder()
                .user(resident2User).fullName("Cư dân 2").email(resident2User.getEmail())
                .phone(resident2User.getPhone()).status("ACTIVE").build());

        apartmentResidentRepository.save(ApartmentResident.builder()
                .apartment(apt101).resident(res1).relationshipType(RelationshipType.OWNER)
                .startDate(LocalDate.now().minusMonths(2)).primaryResident(true).active(true).build());
        apartmentResidentRepository.save(ApartmentResident.builder()
                .apartment(apt102).resident(res2).relationshipType(RelationshipType.OWNER)
                .startDate(LocalDate.now().minusMonths(2)).primaryResident(true).active(true).build());

        catTech = categoryRepository.findByCode("TECHNICAL").orElseThrow();
        mgmtFee = feeTypeRepository.findByCode("MANAGEMENT_FEE").orElseThrow();
        if (paymentAccountRepository.count() == 0) {
            paymentAccountRepository.save(PaymentAccount.builder()
                    .bankName("Vietcombank").bankCode("VCB").accountNumber("1029384756")
                    .accountHolder("BQL HOMEHUB").active(true).build());
        }
    }

    @Test
    @DisplayName("Stage 7: PDF invoice/receipt, enhanced financial report, Excel XLSX export, and CSV formula injection safety")
    void pdfReportsXlsxAndCsvFormulaSafety() throws Exception {
        assertEquals("'=CMD()", ExcelExportService.neutralizeSpreadsheetFormula("=CMD()"));
        assertEquals("'+1+1", ExcelExportService.neutralizeSpreadsheetFormula("+1+1"));

        Invoice inv = Invoice.builder()
                .invoiceCode("=HD-FORMULA")
                .apartment(apt101)
                .billingMonth(3)
                .billingYear(2026)
                .dueDate(LocalDate.now().plusDays(10))
                .totalAmount(new BigDecimal("840000.00"))
                .paidAmount(BigDecimal.ZERO)
                .remainingAmount(new BigDecimal("840000.00"))
                .status(InvoiceStatus.UNPAID)
                .createdBy(accountantUser)
                .build();
        inv.getItems().add(InvoiceItem.builder()
                .invoice(inv)
                .feeType(mgmtFee)
                .feeNameSnapshot(mgmtFee.getName())
                .unitSnapshot(mgmtFee.getUnit())
                .calculationMethodSnapshot(mgmtFee.getCalculationMethod())
                .quantity(new BigDecimal("70"))
                .unitPriceSnapshot(new BigDecimal("12000"))
                .amount(new BigDecimal("840000.00"))
                .build());
        inv = invoiceRepository.save(inv);

        // Resident1 can download own invoice PDF; Resident2 gets 403
        MvcResult pdfRes = mockMvc.perform(get("/api/invoices/" + inv.getId() + "/pdf")
                        .header("Authorization", "Bearer " + tokenFor(resident1User)))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andReturn();
        byte[] pdfBytes = pdfRes.getResponse().getContentAsByteArray();
        String pdfHead = new String(pdfBytes, 0, Math.min(8, pdfBytes.length), StandardCharsets.ISO_8859_1);
        assertTrue(pdfHead.startsWith("%PDF-1.4"), "Expected valid PDF header");

        mockMvc.perform(get("/api/invoices/" + inv.getId() + "/pdf")
                        .header("Authorization", "Bearer " + tokenFor(resident2User)))
                .andExpect(status().isForbidden());

        // Payment PENDING cannot export receipt -> 400; after confirm -> valid %PDF-1.4 receipt
        MvcResult payRes = mockMvc.perform(post("/api/payments")
                        .header("Authorization", "Bearer " + tokenFor(resident1User))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "invoiceId", inv.getId(),
                                "amount", 840000,
                                "paymentMethod", "BANK_TRANSFER",
                                "transactionReference", "TX-PDF-01"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        long payId = objectMapper.readTree(payRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(get("/api/payments/" + payId + "/receipt/pdf")
                        .header("Authorization", "Bearer " + tokenFor(accountantUser)))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/payments/" + payId + "/confirm")
                        .header("Authorization", "Bearer " + tokenFor(accountantUser)))
                .andExpect(status().isOk());

        MvcResult receiptRes = mockMvc.perform(get("/api/payments/" + payId + "/receipt/pdf")
                        .header("Authorization", "Bearer " + tokenFor(resident1User)))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andReturn();
        assertTrue(new String(receiptRes.getResponse().getContentAsByteArray(), 0, 8, StandardCharsets.ISO_8859_1)
                .startsWith("%PDF-1.4"));

        // Financial report returns apartmentDebts & feeCategoryBreakdown
        mockMvc.perform(get("/api/reports/financial?year=2026&month=3")
                        .header("Authorization", "Bearer " + tokenFor(accountantUser)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalInvoices").value(1))
                .andExpect(jsonPath("$.data.apartmentDebts", hasSize(1)))
                .andExpect(jsonPath("$.data.apartmentDebts[0].apartmentCode").value("A0101"))
                .andExpect(jsonPath("$.data.feeCategoryBreakdown", hasSize(1)))
                .andExpect(jsonPath("$.data.feeCategoryBreakdown[0].category").value("MANAGEMENT"));

        // CSV neutralizes formula injection
        MvcResult csvRes = mockMvc.perform(get("/api/reports/invoices/export?year=2026&month=3")
                        .header("Authorization", "Bearer " + tokenFor(accountantUser)))
                .andExpect(status().isOk())
                .andReturn();
        String csvText = csvRes.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertTrue(csvText.contains("'=HD-FORMULA"), "CSV must neutralize leading '=' formula prefix");

        // Excel .xlsx export returns valid ZIP/OOXML workbook
        MvcResult xlsxRes = mockMvc.perform(get("/api/reports/invoices/export-xlsx?year=2026&month=3")
                        .header("Authorization", "Bearer " + tokenFor(accountantUser)))
                .andExpect(status().isOk())
                .andReturn();
        Set<String> zipEntries = new HashSet<>();
        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(xlsxRes.getResponse().getContentAsByteArray()))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                zipEntries.add(entry.getName());
            }
        }
        assertTrue(zipEntries.contains("[Content_Types].xml"));
        assertTrue(zipEntries.contains("xl/worksheets/sheet1.xml"));
    }

    @Test
    @DisplayName("Stage 8: Audit IP capture & filters, Settings validation, Building Documents RBAC, Dashboard TechnicianPerformance accuracy")
    void auditIpSettingsValidationDocumentsAndTechnicianPerformance() throws Exception {
        // Settings validation rejects bad MAX_UPLOAD_SIZE_MB & accepts valid update, logging client IP
        mockMvc.perform(put("/api/settings/MAX_UPLOAD_SIZE_MB")
                        .header("Authorization", "Bearer " + tokenFor(adminUser))
                        .header("X-Forwarded-For", "203.0.113.55, 10.0.0.1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("settingValue", "0"))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(put("/api/settings/MAX_UPLOAD_SIZE_MB")
                        .header("Authorization", "Bearer " + tokenFor(adminUser))
                        .header("X-Forwarded-For", "203.0.113.55, 10.0.0.1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("settingValue", "5"))))
                .andExpect(status().isOk());

        String today = LocalDate.now().toString();
        mockMvc.perform(get("/api/activity-logs?entityType=SYSTEM_SETTING&from=" + today + "&to=" + today)
                        .header("Authorization", "Bearer " + tokenFor(adminUser)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].ipAddress").value("203.0.113.55"));

        // Building Documents: upload published & draft, resident only accesses published
        MockMultipartFile pubPdf = new MockMultipartFile("file", "noi-quy.pdf", "application/pdf", "%PDF-1.4 rules".getBytes());
        MvcResult pubRes = mockMvc.perform(multipart("/api/documents")
                        .file(pubPdf)
                        .param("title", "Nội quy chung cư HomeHub")
                        .param("category", "REGULATION")
                        .param("contentSummary", "Giờ yên tĩnh sau 22:00.")
                        .param("published", "true")
                        .header("Authorization", "Bearer " + tokenFor(managerUser)))
                .andExpect(status().isCreated())
                .andReturn();
        long pubDocId = objectMapper.readTree(pubRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        MockMultipartFile draftPdf = new MockMultipartFile("file", "internal.pdf", "application/pdf", "%PDF-1.4 draft".getBytes());
        MvcResult draftRes = mockMvc.perform(multipart("/api/documents")
                        .file(draftPdf)
                        .param("title", "Dự thảo nội bộ BQL")
                        .param("category", "NOTICE")
                        .param("published", "false")
                        .header("Authorization", "Bearer " + tokenFor(managerUser)))
                .andExpect(status().isCreated())
                .andReturn();
        long draftDocId = objectMapper.readTree(draftRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(get("/api/documents")
                        .header("Authorization", "Bearer " + tokenFor(resident1User)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].title").value("Nội quy chung cư HomeHub"));

        mockMvc.perform(get("/api/documents/" + pubDocId + "/download")
                        .header("Authorization", "Bearer " + tokenFor(resident1User)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/documents/" + draftDocId + "/download")
                        .header("Authorization", "Bearer " + tokenFor(resident1User)))
                .andExpect(status().isForbidden());

        // Dashboard TechnicianPerformance: 1 active ASSIGNED + 1 RESOLVED -> assignedCount = 1, resolvedOrClosedCount = 1
        Complaint activeC = complaintRepository.save(Complaint.builder()
                .code("PA-PERF-1").apartment(apt101).resident(res1).category(catTech)
                .title("Sự cố đang giao").description("Đang mở").priority(ComplaintPriority.MEDIUM)
                .status(ComplaintStatus.ASSIGNED).build());
        Complaint resolvedC = complaintRepository.save(Complaint.builder()
                .code("PA-PERF-2").apartment(apt101).resident(res1).category(catTech)
                .title("Sự cố đã xong").description("Đã xong").priority(ComplaintPriority.MEDIUM)
                .status(ComplaintStatus.RESOLVED).build());

        assignmentRepository.save(ComplaintAssignment.builder()
                .complaint(activeC).technician(techUser).assignedBy(managerUser)
                .current(true).status(AssignmentStatus.ASSIGNED).build());
        assignmentRepository.save(ComplaintAssignment.builder()
                .complaint(resolvedC).technician(techUser).assignedBy(managerUser)
                .current(true).status(AssignmentStatus.COMPLETED).build());

        var adminDash = dashboardService.getAdminDashboard();
        var perf = adminDash.getTechnicianPerformance().stream()
                .filter(p -> p.getTechnicianId().equals(techUser.getId()))
                .findFirst().orElseThrow();
        assertEquals(1, perf.getAssignedCount(), "Resolved tasks must NOT be counted as currently assigned active tasks");
        assertEquals(1, perf.getResolvedOrClosedCount());
    }

    private User createUser(String username, String phone, RoleCode roleCode) {
        User user = User.builder()
                .username(username)
                .passwordHash(passwordEncoder.encode("SecretPass123"))
                .fullName("User " + username)
                .email(username + "@buildingcare.test")
                .phone(phone)
                .status(UserStatus.ACTIVE)
                .build();
        Role role = roleRepository.findByCode(roleCode).orElseThrow();
        user.getUserRoles().add(UserRole.builder().user(user).role(role).build());
        return userRepository.save(user);
    }

    private String tokenFor(User user) {
        User loaded = userRepository.findByUsernameWithRoles(user.getUsername()).orElseThrow();
        return jwtService.generateAccessToken(new CustomUserDetails(loaded));
    }
}
