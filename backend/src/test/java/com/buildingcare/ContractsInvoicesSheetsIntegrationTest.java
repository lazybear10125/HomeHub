package com.buildingcare;

import com.buildingcare.entity.*;
import com.buildingcare.entity.enums.*;
import com.buildingcare.repository.*;
import com.buildingcare.security.CustomUserDetails;
import com.buildingcare.security.JwtService;
import com.buildingcare.config.GoogleSheetsProperties;
import com.buildingcare.service.ContractService;
import com.buildingcare.service.integrations.GoogleSheetsClient;
import com.buildingcare.service.integrations.GoogleSheetsSyncService;
import com.buildingcare.service.integrations.HttpGoogleSheetsClient;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:contracts_inv_gs_test;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_UPPER=false",
        "app.google-sheets.enabled=true",
        "app.google-sheets.spreadsheet-id=sheet-e2e-mock-001"
})
class ContractsInvoicesSheetsIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;
    @Autowired private ContractService contractService;
    @Autowired private GoogleSheetsSyncService googleSheetsSyncService;

    @Autowired private RoleRepository roleRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private BuildingRepository buildingRepository;
    @Autowired private FloorRepository floorRepository;
    @Autowired private ApartmentRepository apartmentRepository;
    @Autowired private ResidentRepository residentRepository;
    @Autowired private ApartmentOwnerRepository ownerRepository;
    @Autowired private ApartmentResidentRepository apartmentResidentRepository;
    @Autowired private ResidencyRelationshipLogRepository relationshipLogRepository;
    @Autowired private FeeTypeRepository feeTypeRepository;
    @Autowired private PaymentAccountRepository paymentAccountRepository;
    @Autowired private InvoiceRepository invoiceRepository;
    @Autowired private PaymentRepository paymentRepository;
    @Autowired private ApartmentContractRepository contractRepository;
    @Autowired private ContractHistoryRepository contractHistoryRepository;
    @Autowired private GoogleSheetsConfigRepository gsConfigRepository;
    @Autowired private GoogleSheetsEntityMappingRepository gsMappingRepository;
    @Autowired private GoogleSheetsSyncQueueRepository gsQueueRepository;
    @Autowired private GoogleSheetsSyncLogRepository gsLogRepository;
    @Autowired private GoogleSheetsConflictRepository gsConflictRepository;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private AnnouncementRepository announcementRepository;
    @Autowired private ActivityLogRepository activityLogRepository;

    @MockitoBean
    private GoogleSheetsClient googleSheetsClient;

    private final Map<String, List<List<String>>> mockSheets = new ConcurrentHashMap<>();

    private User adminUser;
    private User accountantUser;
    private User techUser;
    private User resident1User;
    private User resident2User;
    private Resident resident1;
    private Resident resident2;
    private Apartment apt101;
    private Apartment apt102;
    private FeeType mgmtFee;

    @BeforeEach
    void setUp() {
        mockSheets.clear();
        setupMockGoogleSheetsClient();

        gsConflictRepository.deleteAll();
        gsLogRepository.deleteAll();
        gsQueueRepository.deleteAll();
        gsMappingRepository.deleteAll();
        gsConfigRepository.deleteAll();
        contractHistoryRepository.deleteAll();
        contractRepository.deleteAll();
        notificationRepository.deleteAll();
        announcementRepository.deleteAll();
        activityLogRepository.deleteAll();
        paymentRepository.deleteAll();
        invoiceRepository.deleteAll();
        relationshipLogRepository.deleteAll();
        apartmentResidentRepository.deleteAll();
        ownerRepository.deleteAll();
        residentRepository.deleteAll();
        apartmentRepository.deleteAll();
        floorRepository.deleteAll();
        buildingRepository.deleteAll();
        userRepository.deleteAll();

        adminUser = createUser("cig_adm", "0961000001", RoleCode.ADMIN);
        accountantUser = createUser("cig_acc", "0961000002", RoleCode.ACCOUNTANT);
        techUser = createUser("cig_tech", "0961000003", RoleCode.TECHNICIAN);
        resident1User = createUser("cig_res1", "0961000004", RoleCode.RESIDENT);
        resident2User = createUser("cig_res2", "0961000005", RoleCode.RESIDENT);

        Building b = buildingRepository.save(Building.builder().code("A").name("Tòa A").address("128 Nguyễn Văn Cừ").status("ACTIVE").build());
        Floor f = floorRepository.save(Floor.builder().building(b).floorNumber(1).name("Tầng 1").status("ACTIVE").build());
        apt101 = apartmentRepository.save(Apartment.builder()
                .building(b).floor(f).floorNumber(1).apartmentNumber("01").apartmentCode("A0101")
                .area(new BigDecimal("72.50")).roomCount(2).status(ApartmentStatus.EMPTY).build());
        apt102 = apartmentRepository.save(Apartment.builder()
                .building(b).floor(f).floorNumber(1).apartmentNumber("02").apartmentCode("A0102")
                .area(new BigDecimal("85.00")).roomCount(3).status(ApartmentStatus.EMPTY).build());

        resident1 = residentRepository.save(Resident.builder()
                .user(resident1User).fullName("Nguyễn Chủ Nhà").email(resident1User.getEmail())
                .phone(resident1User.getPhone()).idCardNumber("001090000111").status("ACTIVE").build());
        resident2 = residentRepository.save(Resident.builder()
                .user(resident2User).fullName("Trần Người Thuê").email(resident2User.getEmail())
                .phone(resident2User.getPhone()).idCardNumber("001090000222").status("ACTIVE").build());

        mgmtFee = feeTypeRepository.findByCode("MANAGEMENT_FEE").orElseThrow();
        if (paymentAccountRepository.count() == 0) {
            paymentAccountRepository.save(PaymentAccount.builder()
                    .bankName("Vietcombank").bankCode("VCB").accountNumber("1029384756")
                    .accountHolder("BQL HOMEHUB").active(true).build());
        }
    }

    private void setupMockGoogleSheetsClient() {
        when(googleSheetsClient.isCredentialsConfigured()).thenReturn(true);
        when(googleSheetsClient.fetchSpreadsheetMetadata(anyString())).thenAnswer(inv ->
                new GoogleSheetsClient.SpreadsheetMetadata(inv.getArgument(0),
                        "HOMEHUB - BUILDING MANAGEMENT", new ArrayList<>(mockSheets.keySet())));
        doAnswer(inv -> {
            String sheet = inv.getArgument(1);
            mockSheets.computeIfAbsent(sheet, k -> new ArrayList<>());
            return null;
        }).when(googleSheetsClient).ensureSheetExists(anyString(), anyString());

        when(googleSheetsClient.readSheetValues(anyString(), anyString())).thenAnswer(inv -> {
            String sheet = inv.getArgument(1);
            List<List<String>> rows = mockSheets.getOrDefault(sheet, List.of());
            List<List<String>> copy = new ArrayList<>();
            for (List<String> r : rows) copy.add(new ArrayList<>(r));
            return copy;
        });

        doAnswer(inv -> {
            String sheet = inv.getArgument(1);
            List<List<Object>> grid = inv.getArgument(2);
            List<List<String>> stored = new ArrayList<>();
            for (List<Object> r : grid) {
                List<String> sRow = new ArrayList<>();
                for (Object cell : r) sRow.add(cell != null ? String.valueOf(cell) : "");
                stored.add(sRow);
            }
            mockSheets.put(sheet, stored);
            return null;
        }).when(googleSheetsClient).writeSheetValues(anyString(), anyString(), anyList());

        doAnswer(inv -> {
            String rangeA1 = inv.getArgument(1);
            List<List<Object>> rows = inv.getArgument(2);
            int bang = rangeA1.indexOf('!');
            String rawSheet = bang > 0 ? rangeA1.substring(0, bang) : rangeA1;
            String sheet = rawSheet.replaceAll("^'|'$", "").replace("''", "'");
            String cellRef = bang > 0 ? rangeA1.substring(bang + 1) : "A1";
            int startRow = Integer.parseInt(cellRef.replaceAll("\\D+", "")) - 1;
            List<List<String>> target = mockSheets.computeIfAbsent(sheet, k -> new ArrayList<>());
            for (int i = 0; i < rows.size(); i++) {
                List<String> sRow = new ArrayList<>();
                for (Object cell : rows.get(i)) sRow.add(cell != null ? String.valueOf(cell) : "");
                int idx = startRow + i;
                while (target.size() <= idx) target.add(new ArrayList<>());
                target.set(idx, sRow);
            }
            return null;
        }).when(googleSheetsClient).updateRowRange(anyString(), anyString(), anyList());

        doCallRealMethod().when(googleSheetsClient).ensureSheetsExistBatch(anyString(), anyList());
        when(googleSheetsClient.readMultipleSheetValues(anyString(), anyList())).thenCallRealMethod();
        doCallRealMethod().when(googleSheetsClient).updateMultipleRowRanges(anyString(), anyMap());
    }

    @Test
    @DisplayName("Pillar 1: Contract lifecycle (SALE/RENT isolation, upload security, verify -> owner/tenant link, alert/expire/terminate, RBAC)")
    void contractLifecycleAndSecurity() throws Exception {
        byte[] pdfBytes = "%PDF-1.4\n1 0 obj\n<<>>\nendobj\n%%EOF".getBytes(StandardCharsets.ISO_8859_1);

        // 1. Create SALE contract for A0101 -> buyer resident1
        String salePayload = objectMapper.writeValueAsString(Map.ofEntries(
                Map.entry("contractCode", "HDMB-2026-01"),
                Map.entry("contractType", "SALE"),
                Map.entry("apartmentId", apt101.getId()),
                Map.entry("signerResidentId", resident1.getId()),
                Map.entry("signerName", resident1.getFullName()),
                Map.entry("signerPhone", resident1.getPhone()),
                Map.entry("signerEmail", resident1.getEmail()),
                Map.entry("signerRole", "BUYER"),
                Map.entry("startDate", LocalDate.now().toString()),
                Map.entry("alsoResiding", true),
                Map.entry("ownershipPercentage", 100),
                Map.entry("submitForVerification", true)
        ));

        MvcResult createSaleRes = mockMvc.perform(post("/api/contracts")
                        .header("Authorization", "Bearer " + tokenFor(adminUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(salePayload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andReturn();
        long saleId = objectMapper.readTree(createSaleRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        // Reject spoofed file extension with executable magic bytes
        MockMultipartFile evilFile = new MockMultipartFile("file", "payload.exe", "application/octet-stream", "MZ_EXE".getBytes());
        mockMvc.perform(multipart("/api/contracts/" + saleId + "/document")
                        .file(evilFile)
                        .header("Authorization", "Bearer " + tokenFor(adminUser)))
                .andExpect(status().isBadRequest());

        // Uploading valid PDF scan does NOT auto-verify or create ApartmentOwner
        MockMultipartFile validPdf = new MockMultipartFile("file", "sale-contract.pdf", "application/pdf", pdfBytes);
        mockMvc.perform(multipart("/api/contracts/" + saleId + "/document")
                        .file(validPdf)
                        .header("Authorization", "Bearer " + tokenFor(adminUser)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.hasDocument").value(true))
                .andExpect(jsonPath("$.data.status").value("PENDING"));
        assertFalse(ownerRepository.existsByApartmentIdAndResidentIdAndActiveTrue(apt101.getId(), resident1.getId()));

        // Verify SALE contract -> creates ApartmentOwner & ApartmentResident(OWNER)
        mockMvc.perform(post("/api/contracts/" + saleId + "/verify")
                        .header("Authorization", "Bearer " + tokenFor(adminUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));
        assertTrue(ownerRepository.existsByApartmentIdAndResidentIdAndActiveTrue(apt101.getId(), resident1.getId()));
        assertTrue(apartmentResidentRepository.existsByApartmentIdAndResidentIdAndActiveTrue(apt101.getId(), resident1.getId()));

        // 2. Create RENT contract for A0102 -> tenant resident2 (expires in 10 days -> triggers threshold alert)
        String rentPayload = objectMapper.writeValueAsString(Map.of(
                "contractCode", "HDT-2026-02",
                "contractType", "RENT",
                "apartmentId", apt102.getId(),
                "signerResidentId", resident2.getId(),
                "signerName", resident2.getFullName(),
                "signerPhone", resident2.getPhone(),
                "signerRole", "TENANT",
                "startDate", LocalDate.now().minusMonths(1).toString(),
                "endDate", LocalDate.now().plusDays(10).toString(),
                "submitForVerification", true
        ));
        MvcResult createRentRes = mockMvc.perform(post("/api/contracts")
                        .header("Authorization", "Bearer " + tokenFor(adminUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(rentPayload))
                .andExpect(status().isCreated())
                .andReturn();
        long rentId = objectMapper.readTree(createRentRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        mockMvc.perform(multipart("/api/contracts/" + rentId + "/document")
                        .file(validPdf)
                        .header("Authorization", "Bearer " + tokenFor(adminUser)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/contracts/" + rentId + "/verify")
                        .header("Authorization", "Bearer " + tokenFor(adminUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));

        // Ensure RENT signer NEVER becomes ApartmentOwner, only TENANT ApartmentResident
        assertFalse(ownerRepository.existsByApartmentIdAndResidentIdAndActiveTrue(apt102.getId(), resident2.getId()));
        var rentResLink = apartmentResidentRepository.findByApartmentIdAndResidentIdAndActiveTrue(apt102.getId(), resident2.getId()).orElseThrow();
        assertEquals(RelationshipType.TENANT, rentResLink.getRelationshipType());

        // Alert sweep creates deduplicated warning
        int alerted = contractService.sweepExpiredAndExpiringContracts();
        assertEquals(1, alerted);
        assertEquals(0, contractService.sweepExpiredAndExpiringContracts());

        // RBAC & IDOR: resident1 cannot view/download rentId (apt102); tech/accountant blocked
        mockMvc.perform(get("/api/contracts/" + rentId + "/document/download")
                        .header("Authorization", "Bearer " + tokenFor(resident1User)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/contracts/" + saleId + "/document/download")
                        .header("Authorization", "Bearer " + tokenFor(resident1User)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/contracts")
                        .header("Authorization", "Bearer " + tokenFor(techUser)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/contracts")
                        .header("Authorization", "Bearer " + tokenFor(accountantUser)))
                .andExpect(status().isForbidden());

        // Terminate RENT contract -> ends linked ApartmentResident while keeping history
        mockMvc.perform(post("/api/contracts/" + rentId + "/terminate")
                        .header("Authorization", "Bearer " + tokenFor(adminUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Người thuê trả căn hộ sớm\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("TERMINATED"));
        assertFalse(apartmentResidentRepository.existsByApartmentIdAndResidentIdAndActiveTrue(apt102.getId(), resident2.getId()));
        assertTrue(contractHistoryRepository.findByContractIdWithActorOrderByCreatedAtDesc(rentId).size() >= 3);
    }

    @Test
    @DisplayName("Pillar 2: Vietnamese Unicode PDF & PNG invoice export, exact filenames, edit/cancel guards, and IDOR checks")
    void invoicePdfPngExportEditCancelAndIdor() throws Exception {
        apartmentResidentRepository.save(ApartmentResident.builder()
                .apartment(apt101).resident(resident1).relationshipType(RelationshipType.OWNER)
                .startDate(LocalDate.now().minusMonths(2)).primaryResident(true).active(true).build());

        Invoice inv = Invoice.builder()
                .invoiceCode("HD20260401")
                .apartment(apt101)
                .billingMonth(4)
                .billingYear(2026)
                .dueDate(LocalDate.now().plusDays(15))
                .totalAmount(new BigDecimal("870000.00"))
                .paidAmount(BigDecimal.ZERO)
                .remainingAmount(new BigDecimal("870000.00"))
                .status(InvoiceStatus.UNPAID)
                .note("Hóa đơn phí dịch vụ tháng 4 tiếng Việt có dấu Ă Â Đ Ê Ô Ơ Ư")
                .createdBy(accountantUser)
                .build();
        inv.getItems().add(InvoiceItem.builder()
                .invoice(inv).feeType(mgmtFee).feeNameSnapshot("Phí quản lý chung cư (tiếng Việt)")
                .unitSnapshot("m2").calculationMethodSnapshot(CalculationMethod.PER_SQM)
                .quantity(new BigDecimal("72.50")).unitPriceSnapshot(new BigDecimal("12000.00"))
                .amount(new BigDecimal("870000.00")).build());
        inv = invoiceRepository.save(inv);

        // Resident1 downloads PDF & PNG with exact filenames HOADON_{invoiceCode}_{apartmentCode}.{pdf|png}
        MvcResult pdfRes = mockMvc.perform(get("/api/invoices/" + inv.getId() + "/pdf")
                        .header("Authorization", "Bearer " + tokenFor(resident1User)))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("HOADON_HD20260401_A0101.pdf")))
                .andReturn();
        byte[] pdfBytes = pdfRes.getResponse().getContentAsByteArray();
        assertTrue(new String(pdfBytes, 0, 8, StandardCharsets.ISO_8859_1).startsWith("%PDF-1.4"));

        MvcResult pngRes = mockMvc.perform(get("/api/invoices/" + inv.getId() + "/png")
                        .header("Authorization", "Bearer " + tokenFor(resident1User)))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_PNG))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("HOADON_HD20260401_A0101.png")))
                .andReturn();
        byte[] pngBytes = pngRes.getResponse().getContentAsByteArray();
        assertEquals((byte) 0x89, pngBytes[0]);
        assertEquals((byte) 'P', pngBytes[1]);
        assertEquals((byte) 'N', pngBytes[2]);
        assertEquals((byte) 'G', pngBytes[3]);

        // Export must NOT alter financial numbers or status
        Invoice reloaded = invoiceRepository.findById(inv.getId()).orElseThrow();
        assertEquals(InvoiceStatus.UNPAID, reloaded.getStatus());
        assertEquals(0, new BigDecimal("870000.00").compareTo(reloaded.getRemainingAmount()));

        // IDOR & RBAC: Resident2 and Technician blocked (403)
        mockMvc.perform(get("/api/invoices/" + inv.getId() + "/png")
                        .header("Authorization", "Bearer " + tokenFor(resident2User)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/invoices/" + inv.getId() + "/pdf")
                        .header("Authorization", "Bearer " + tokenFor(techUser)))
                .andExpect(status().isForbidden());

        // Accountant adjusts dueDate & note while UNPAID -> then cancels with reason
        mockMvc.perform(put("/api/invoices/" + inv.getId())
                        .header("Authorization", "Bearer " + tokenFor(accountantUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"note\":\"Điều chỉnh ghi chú hợp lệ\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.note").value("Điều chỉnh ghi chú hợp lệ"));

        mockMvc.perform(post("/api/invoices/" + inv.getId() + "/cancel")
                        .header("Authorization", "Bearer " + tokenFor(accountantUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Lập nhầm kỳ cước\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELLED"))
                .andExpect(jsonPath("$.data.remainingAmount").value(0));
    }

    @Test
    @DisplayName("Pillar 3: Google Sheets two-way sync, allowlist privacy, dedupe, prohibited edits rejection, conflicts & RBAC")
    void googleSheetsTwoWaySyncSecurityAndConflicts() throws Exception {
        ApartmentContract contract = contractRepository.save(ApartmentContract.builder()
                .contractCode("GS-CONTRACT-01")
                .contractType(ContractType.SALE)
                .apartment(apt101)
                .signerResident(resident1)
                .signerName(resident1.getFullName())
                .signerRole(ContractSignerRole.BUYER)
                .startDate(LocalDate.now())
                .status(ContractStatus.ACTIVE)
                .documentStoredPath("/private/secret-contract.pdf")
                .signerIdCard("001090000111")
                .note("Initial note")
                .createdBy(adminUser)
                .build());

        // 1. Admin configures & triggers full export for CONTRACTS and RESIDENTS
        mockMvc.perform(post("/api/integrations/google-sheets/sync")
                        .header("Authorization", "Bearer " + tokenFor(adminUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"moduleName\":\"CONTRACTS\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].syncedCount").value(1));

        mockMvc.perform(post("/api/integrations/google-sheets/sync")
                        .header("Authorization", "Bearer " + tokenFor(adminUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"moduleName\":\"RESIDENTS\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].syncedCount").value(2));

        // Ensure NO sensitive data (CCCD, private document path) ever exported to Sheets
        List<List<String>> contractSheet = mockSheets.get("Contracts");
        assertNotNull(contractSheet);
        assertEquals(2, contractSheet.size());
        String flatContracts = contractSheet.toString();
        assertFalse(flatContracts.contains("/private/secret-contract.pdf"));
        assertFalse(flatContracts.contains("001090000111"));

        String flatResidents = mockSheets.get("Residents").toString();
        assertFalse(flatResidents.contains("001090000111"));
        assertFalse(flatResidents.contains("001090000222"));

        // Re-running sync must NOT duplicate rows
        mockMvc.perform(post("/api/integrations/google-sheets/sync")
                        .header("Authorization", "Bearer " + tokenFor(adminUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"moduleName\":\"CONTRACTS\"}"))
                .andExpect(status().isOk());
        contractSheet = mockSheets.get("Contracts");
        assertEquals(2, contractSheet.size());

        // 2. Prohibited Sheet edit (attempting to change status on Contracts from Sheet) -> REJECTED
        int statusCol = contractSheet.get(0).indexOf("status");
        int noteCol = contractSheet.get(0).indexOf("note");
        contractSheet.get(1).set(statusCol, "TERMINATED");

        mockMvc.perform(post("/api/integrations/google-sheets/import/apply")
                        .header("Authorization", "Bearer " + tokenFor(adminUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"moduleName\":\"CONTRACTS\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.rejectedCount").value(1));
        assertEquals(ContractStatus.ACTIVE, contractRepository.findById(contract.getId()).orElseThrow().getStatus());

        // 3. Allowed Sheet edit (modifying only note) -> APPLIED & logged
        contractSheet.get(1).set(statusCol, "ACTIVE");
        contractSheet.get(1).set(noteCol, "Updated cleanly from Sheet");
        mockMvc.perform(post("/api/integrations/google-sheets/import/apply")
                        .header("Authorization", "Bearer " + tokenFor(adminUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"moduleName\":\"CONTRACTS\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.appliedCount").value(1));
        assertEquals("Updated cleanly from Sheet", contractRepository.findById(contract.getId()).orElseThrow().getNote());

        // 4. Simultaneous local + remote edit -> Conflict detected & Admin resolves with KEEP_HOMEHUB
        ApartmentContract fresh = contractRepository.findById(contract.getId()).orElseThrow();
        fresh.setNote("Updated in HomeHub");
        contractRepository.save(fresh);
        contractSheet = mockSheets.get("Contracts");
        contractSheet.get(1).set(noteCol, "Conflicting Sheet Edit");

        mockMvc.perform(post("/api/integrations/google-sheets/import/apply")
                        .header("Authorization", "Bearer " + tokenFor(adminUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"moduleName\":\"CONTRACTS\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.conflictCount").value(1));

        MvcResult conflictsRes = mockMvc.perform(get("/api/integrations/google-sheets/conflicts")
                        .header("Authorization", "Bearer " + tokenFor(adminUser)))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode conflictsArr = objectMapper.readTree(conflictsRes.getResponse().getContentAsString()).path("data");
        assertEquals(1, conflictsArr.size());
        long conflictId = conflictsArr.get(0).path("id").asLong();

        mockMvc.perform(post("/api/integrations/google-sheets/conflicts/" + conflictId + "/resolve")
                        .header("Authorization", "Bearer " + tokenFor(adminUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"resolution\":\"KEEP_HOMEHUB\",\"note\":\"Giữ dữ liệu chuẩn HomeHub\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("RESOLVED_KEEP_HOMEHUB"));

        // 5. RBAC checks: RESIDENT completely blocked; ACCOUNTANT scoped only to Finance; TECHNICIAN blocked from Invoices
        mockMvc.perform(get("/api/integrations/google-sheets/overview")
                        .header("Authorization", "Bearer " + tokenFor(resident1User)))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/integrations/google-sheets/sync")
                        .header("Authorization", "Bearer " + tokenFor(accountantUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"moduleName\":\"CONTRACTS\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/integrations/google-sheets/sync")
                        .header("Authorization", "Bearer " + tokenFor(accountantUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"moduleName\":\"INVOICES\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/integrations/google-sheets/sync")
                        .header("Authorization", "Bearer " + tokenFor(techUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"moduleName\":\"INVOICES\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Pillar 4: Sheet inspection, safe missing-tab init, non-destructive export, bidirectional & scheduled sync")
    void googleSheetsInspectEnsureNonDestructiveAndScheduledSync() throws Exception {
        // Pre-existing custom tab + pre-existing Building sheet with extra column & legacy non-HomeHub row
        mockSheets.put("TongHopRieng", new ArrayList<>(List.of(
                new ArrayList<>(List.of("HangMuc", "GiaTri")),
                new ArrayList<>(List.of("BaoCaoCu", "123456"))
        )));
        mockSheets.put("Buildings", new ArrayList<>(List.of(
                new ArrayList<>(List.of("stableKey", "code", "name", "ghiChuNoiBo")),
                new ArrayList<>(List.of("", "OLD-01", "Dữ liệu cũ ngoài HomeHub", "Giữ nguyên dòng này"))
        )));

        // 1. Inspect detects missing tabs, extra user tab, legacy row, and extra header
        mockMvc.perform(get("/api/integrations/google-sheets/inspect")
                        .header("Authorization", "Bearer " + tokenFor(adminUser)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.missingTabCount").value(19))
                .andExpect(jsonPath("$.data.extraTabs[0]").value("TongHopRieng"))
                .andExpect(jsonPath("$.data.modules[0].sheetName").value("Buildings"))
                .andExpect(jsonPath("$.data.modules[0].existsInSpreadsheet").value(true))
                .andExpect(jsonPath("$.data.modules[0].unmappedExistingRowCount").value(1))
                .andExpect(jsonPath("$.data.modules[0].extraHeaders[0]").value("ghiChuNoiBo"));

        // Resident & Accountant cannot call ensure-tabs (ADMIN only)
        mockMvc.perform(post("/api/integrations/google-sheets/ensure-tabs")
                        .header("Authorization", "Bearer " + tokenFor(resident1User)))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/integrations/google-sheets/ensure-tabs")
                        .header("Authorization", "Bearer " + tokenFor(accountantUser)))
                .andExpect(status().isForbidden());

        // 2. Ensure missing tabs creates all missing tabs without erasing TongHopRieng or Buildings legacy row
        mockMvc.perform(post("/api/integrations/google-sheets/ensure-tabs")
                        .header("Authorization", "Bearer " + tokenFor(adminUser)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.missingTabCount").value(0));

        assertEquals(2, mockSheets.get("TongHopRieng").size());
        assertEquals("BaoCaoCu", mockSheets.get("TongHopRieng").get(1).get(0));
        assertTrue(mockSheets.containsKey("Utility Tariffs"));
        assertTrue(mockSheets.containsKey("Utility Readings"));
        assertTrue(mockSheets.containsKey("Building Assets"));

        // 3. Non-destructive export preserves legacy row & extra column on Buildings
        mockMvc.perform(post("/api/integrations/google-sheets/sync")
                        .header("Authorization", "Bearer " + tokenFor(adminUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"moduleName\":\"BUILDINGS\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].syncedCount").value(1));

        List<List<String>> buildingsSheet = mockSheets.get("Buildings");
        assertTrue(buildingsSheet.get(0).contains("ghiChuNoiBo"));
        assertTrue(buildingsSheet.stream().anyMatch(r -> r.contains("Dữ liệu cũ ngoài HomeHub") && r.contains("Giữ nguyên dòng này")));
        assertTrue(buildingsSheet.stream().anyMatch(r -> r.contains("BUILDING:" + apt101.getBuilding().getId())));

        // 4. Bidirectional sync imports allowed Sheet edit into HomeHub and exports HomeHub state
        mockMvc.perform(post("/api/integrations/google-sheets/sync")
                        .header("Authorization", "Bearer " + tokenFor(adminUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"moduleName\":\"APARTMENTS\"}"))
                .andExpect(status().isOk());

        List<List<String>> aptSheet = mockSheets.get("Apartments");
        int noteCol = aptSheet.get(0).indexOf("note");
        int apt101Row = -1;
        for (int i = 1; i < aptSheet.size(); i++) {
            if (aptSheet.get(i).contains("APARTMENT:" + apt101.getId())) {
                apt101Row = i;
                break;
            }
        }
        assertTrue(apt101Row > 0);
        aptSheet.get(apt101Row).set(noteCol, "Ghi chú 2 chiều từ Sheet");

        mockMvc.perform(post("/api/integrations/google-sheets/sync")
                        .header("Authorization", "Bearer " + tokenFor(adminUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"moduleName\":\"APARTMENTS\",\"direction\":\"BIDIRECTIONAL\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].importedCount").value(1));

        assertEquals("Ghi chú 2 chiều từ Sheet", apartmentRepository.findById(apt101.getId()).orElseThrow().getNote());

        // 5. Scheduled sync executes when syncMode=SCHEDULED and interval elapsed
        mockMvc.perform(put("/api/integrations/google-sheets/config")
                        .header("Authorization", "Bearer " + tokenFor(adminUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "enabled": true,
                                  "paused": false,
                                  "spreadsheetId": "sheet-e2e-mock-001",
                                  "spreadsheetName": "HOMEHUB - TEST",
                                  "syncMode": "SCHEDULED",
                                  "syncIntervalSeconds": 60,
                                  "enabledModules": ["BUILDINGS", "APARTMENTS"]
                                }
                                """))
                .andExpect(status().isOk());

        GoogleSheetsConfig cfg = gsConfigRepository.findFirstByOrderByIdAsc().orElseThrow();
        cfg.setLastSyncAt(java.time.LocalDateTime.now().minusMinutes(5));
        gsConfigRepository.save(cfg);

        int scheduledModules = googleSheetsSyncService.runScheduledSyncIfDue();
        assertEquals(2, scheduledModules);
        assertTrue(gsLogRepository.findAll().stream().anyMatch(l -> "SCHEDULED".equals(l.getSyncMode())));

        // 6. Overview reports 20 modules, accessStatus, spreadsheetUrl & ENV/DB source, incremental sync, and RBAC scopes
        mockMvc.perform(get("/api/integrations/google-sheets/overview")
                        .header("Authorization", "Bearer " + tokenFor(adminUser)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.modules.length()").value(20))
                .andExpect(jsonPath("$.data.accessStatus").value("EDITOR_VERIFIED"))
                .andExpect(jsonPath("$.data.spreadsheetUrl").value("https://docs.google.com/spreadsheets/d/sheet-e2e-mock-001/edit"));

        // Incremental sync (fullSync=false) updates only changed/unmapped rows
        mockMvc.perform(post("/api/integrations/google-sheets/sync")
                        .header("Authorization", "Bearer " + tokenFor(adminUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"moduleName\":\"APARTMENTS\",\"fullSync\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].status").value("SUCCESS"));

        mockMvc.perform(post("/api/integrations/google-sheets/sync")
                        .header("Authorization", "Bearer " + tokenFor(techUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"moduleName\":\"UTILITY_TARIFFS\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/integrations/google-sheets/sync")
                        .header("Authorization", "Bearer " + tokenFor(accountantUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"moduleName\":\"UTILITY_TARIFFS\"}"))
                .andExpect(status().isOk());

        // 7. Verify HttpGoogleSheetsClient resolves credentials & client_email from GOOGLE_APPLICATION_CREDENTIALS file path
        java.nio.file.Path tmpSa = java.nio.file.Files.createTempFile("homehub-sa-test", ".json");
        try {
            java.nio.file.Files.writeString(tmpSa,
                    "{\"type\":\"service_account\",\"client_email\":\"test-sa@homehub.iam.gserviceaccount.com\",\"private_key\":\"\"}");
            GoogleSheetsProperties props = new GoogleSheetsProperties();
            props.setApplicationCredentials(tmpSa.toString());
            HttpGoogleSheetsClient realClient = new HttpGoogleSheetsClient(props, objectMapper);
            assertTrue(realClient.isCredentialsConfigured());
            assertEquals("test-sa@homehub.iam.gserviceaccount.com", realClient.getServiceAccountEmail());
        } finally {
            java.nio.file.Files.deleteIfExists(tmpSa);
        }
    }

    private User createUser(String username, String phone, RoleCode roleCode) {
        Role role = roleRepository.findByCode(roleCode)
                .orElseGet(() -> roleRepository.save(Role.builder().code(roleCode).name(roleCode.name()).build()));
        User user = User.builder()
                .username(username)
                .passwordHash(passwordEncoder.encode("StrongPass@2026"))
                .fullName("User " + username)
                .email(username + "@test.local")
                .phone(phone)
                .status(UserStatus.ACTIVE)
                .build();
        user.getUserRoles().add(UserRole.builder().user(user).role(role).build());
        return userRepository.save(user);
    }

    private String tokenFor(User user) {
        return jwtService.generateAccessToken(new CustomUserDetails(user));
    }
}
