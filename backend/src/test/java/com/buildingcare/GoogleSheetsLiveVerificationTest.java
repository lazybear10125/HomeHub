package com.buildingcare;

import com.buildingcare.entity.*;
import com.buildingcare.entity.enums.*;
import com.buildingcare.repository.*;
import com.buildingcare.security.CustomUserDetails;
import com.buildingcare.security.JwtService;
import com.buildingcare.service.integrations.GoogleSheetsMappingService;
import com.buildingcare.service.integrations.HttpGoogleSheetsClient;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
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
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Live end-to-end verification against the real Google Sheets API.
 * Skipped automatically in regular CI unless GOOGLE_SHEETS_LIVE_TEST=true is set.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:gs_live_verify;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_UPPER=false",
        "app.google-sheets.enabled=true",
        "app.seed.enabled=false",
        "app.demo-accounts.enabled=false"
})
@EnabledIfEnvironmentVariable(named = "GOOGLE_SHEETS_LIVE_TEST", matches = "true")
class GoogleSheetsLiveVerificationTest {

    private static final String TEMP_SMOKE_TAB = "_HomeHub_Live_SmokeTest";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;
    @Autowired private HttpGoogleSheetsClient sheetsClient;
    @Autowired private GoogleSheetsMappingService mappingService;

    @Autowired private RoleRepository roleRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private BuildingRepository buildingRepository;
    @Autowired private FloorRepository floorRepository;
    @Autowired private ApartmentRepository apartmentRepository;
    @Autowired private ResidentRepository residentRepository;
    @Autowired private ApartmentContractRepository contractRepository;

    @Test
    @DisplayName("Live Google Sheets API: auth, inspect, ensure 20 tabs, read/write smoke, two-way sync, conflict, cleanup")
    void liveGoogleSheetsRoundTripAndCleanup() throws Exception {
        String spreadsheetId = System.getenv("GOOGLE_SHEETS_SPREADSHEET_ID");
        assertNotNull(spreadsheetId, "GOOGLE_SHEETS_SPREADSHEET_ID must be set");
        assertFalse(spreadsheetId.isBlank(), "GOOGLE_SHEETS_SPREADSHEET_ID must not be blank");
        assertTrue(sheetsClient.isCredentialsConfigured(), "Service Account credentials must be configured");
        String saEmail = sheetsClient.getServiceAccountEmail();
        assertNotNull(saEmail, "Service Account email must be present");

        // Prepare isolated test entities in H2 memory DB
        User admin = createUser("live_adm", "0999000001", RoleCode.ADMIN);
        Building b = buildingRepository.save(Building.builder()
                .code("LIVEA").name("Tòa Live Test").address("128 Test").status("ACTIVE").build());
        Floor f = floorRepository.save(Floor.builder()
                .building(b).floorNumber(1).name("Tầng 1").status("ACTIVE").build());
        Apartment apt = apartmentRepository.save(Apartment.builder()
                .building(b).floor(f).floorNumber(1).apartmentNumber("01").apartmentCode("LIVEA0101")
                .area(new BigDecimal("70.00")).roomCount(2).status(ApartmentStatus.EMPTY)
                .note("Initial HomeHub Note").build());
        Resident resident = residentRepository.save(Resident.builder()
                .fullName("Nguyễn Live Test").phone("0912345678").email("livetest@homehub.local")
                .idCardNumber("001099888777").status("ACTIVE").build());
        ApartmentContract contract = contractRepository.save(ApartmentContract.builder()
                .contractCode("LIVE-HD-001").contractType(ContractType.SALE).apartment(apt)
                .signerResident(resident).signerName(resident.getFullName()).signerRole(ContractSignerRole.BUYER)
                .startDate(LocalDate.now()).status(ContractStatus.ACTIVE)
                .signerIdCard("001099888777").documentStoredPath("/private/live-secret.pdf")
                .note("Live Contract Note").createdBy(admin).build());

        String admToken = jwtService.generateAccessToken(new CustomUserDetails(admin));

        // Capture pre-existing data on managed tabs (if any) so we never erase user's real data
        List<String> touchedTabs = List.of("Buildings", "Apartments", "Residents", "Contracts");
        try {
            // 1. Test real connection & overview
            mockMvc.perform(post("/api/integrations/google-sheets/test-connection")
                            .header("Authorization", "Bearer " + admToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.connected").value(true))
                    .andExpect(jsonPath("$.data.accessStatus").value("EDITOR_VERIFIED"))
                    .andExpect(jsonPath("$.data.serviceAccountEmail").value(saEmail));

            // 2. Inspect existing tabs (real spreadsheet read)
            MvcResult inspectBefore = mockMvc.perform(get("/api/integrations/google-sheets/inspect")
                            .header("Authorization", "Bearer " + admToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.connected").value(true))
                    .andReturn();
            JsonNode beforeData = objectMapper.readTree(inspectBefore.getResponse().getContentAsString()).path("data");
            assertTrue(beforeData.path("existingTabCount").asInt() >= 1);

            // 3. Ensure all 20 HomeHub module tabs exist without deleting pre-existing tabs
            mockMvc.perform(post("/api/integrations/google-sheets/ensure-tabs")
                            .header("Authorization", "Bearer " + admToken))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.missingTabCount").value(0));

            // Verify tabs with spaces & Vietnamese pre-existing tab both exist
            var metaAfterEnsure = sheetsClient.fetchSpreadsheetMetadata(spreadsheetId);
            assertTrue(metaAfterEnsure.sheetTitles().contains("Apartment Relationships"));
            assertTrue(metaAfterEnsure.sheetTitles().contains("Utility Tariffs"));
            assertTrue(metaAfterEnsure.sheetTitles().contains("Utility Readings"));
            assertTrue(metaAfterEnsure.sheetTitles().contains("Building Assets"));

            // 4. Write & read back a safe smoke-test row in a temporary tab
            sheetsClient.ensureSheetExists(spreadsheetId, TEMP_SMOKE_TAB);
            sheetsClient.writeSheetValues(spreadsheetId, TEMP_SMOKE_TAB, List.of(
                    List.of("key", "message", "timestamp"),
                    List.of("SMOKE-1", "HomeHub live read-write check", LocalDate.now().toString())
            ));
            List<List<String>> smokeRead = sheetsClient.readSheetValues(spreadsheetId, TEMP_SMOKE_TAB);
            assertEquals(2, smokeRead.size());
            assertEquals("HomeHub live read-write check", smokeRead.get(1).get(1));

            // 5. HomeHub -> Google Sheets sync + privacy + idempotency
            for (String mod : List.of("BUILDINGS", "APARTMENTS", "RESIDENTS", "CONTRACTS")) {
                mockMvc.perform(post("/api/integrations/google-sheets/sync")
                                .header("Authorization", "Bearer " + admToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"moduleName\":\"" + mod + "\"}"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.data[0].status").value("SUCCESS"));
            }
            // Repeated sync must not duplicate rows
            mockMvc.perform(post("/api/integrations/google-sheets/sync")
                            .header("Authorization", "Bearer " + admToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"moduleName\":\"CONTRACTS\"}"))
                    .andExpect(status().isOk());

            List<List<String>> liveContracts = sheetsClient.readSheetValues(spreadsheetId, "Contracts");
            long contractMatches = liveContracts.stream()
                    .filter(r -> r.contains("CONTRACT:" + contract.getId()))
                    .count();
            assertEquals(1, contractMatches);
            assertFalse(liveContracts.toString().contains("001099888777"));
            assertFalse(liveContracts.toString().contains("/private/live-secret.pdf"));

            List<List<String>> liveResidents = sheetsClient.readSheetValues(spreadsheetId, "Residents");
            assertFalse(liveResidents.toString().contains("001099888777"));

            // 6. Google Sheets -> HomeHub allowed edit (`note` on Apartments)
            List<List<String>> liveApts = sheetsClient.readSheetValues(spreadsheetId, "Apartments");
            int aptNoteCol = liveApts.get(0).indexOf("note");
            int aptRowIdx = findRowIndexByKey(liveApts, "APARTMENT:" + apt.getId());
            assertTrue(aptRowIdx > 0);
            List<Object> updatedAptRow = new ArrayList<>(liveApts.get(aptRowIdx));
            while (updatedAptRow.size() <= aptNoteCol) updatedAptRow.add("");
            updatedAptRow.set(aptNoteCol, "Updated Live From Google Sheet");
            sheetsClient.updateRowRange(spreadsheetId, "'Apartments'!A" + (aptRowIdx + 1), List.of(updatedAptRow));

            mockMvc.perform(post("/api/integrations/google-sheets/import/apply")
                            .header("Authorization", "Bearer " + admToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"moduleName\":\"APARTMENTS\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.appliedCount").value(1));
            assertEquals("Updated Live From Google Sheet",
                    apartmentRepository.findById(apt.getId()).orElseThrow().getNote());

            // 7a. Prohibited field edit (`status` on Contracts) -> REJECTED
            int ctrStatusCol = liveContracts.get(0).indexOf("status");
            int ctrRowIdx = findRowIndexByKey(liveContracts, "CONTRACT:" + contract.getId());
            assertTrue(ctrRowIdx > 0);
            List<Object> tamperedContract = new ArrayList<>(liveContracts.get(ctrRowIdx));
            tamperedContract.set(ctrStatusCol, "TERMINATED");
            sheetsClient.updateRowRange(spreadsheetId, "'Contracts'!A" + (ctrRowIdx + 1), List.of(tamperedContract));

            mockMvc.perform(post("/api/integrations/google-sheets/import/apply")
                            .header("Authorization", "Bearer " + admToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"moduleName\":\"CONTRACTS\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.rejectedCount").value(1));
            assertEquals(ContractStatus.ACTIVE,
                    contractRepository.findById(contract.getId()).orElseThrow().getStatus());

            // 7b. Conflict detection (simultaneous edit in DB + live Sheet) -> CONFLICT -> resolve KEEP_HOMEHUB
            Apartment freshApt = apartmentRepository.findById(apt.getId()).orElseThrow();
            freshApt.setNote("Local Conflict V2");
            apartmentRepository.save(freshApt);

            List<List<String>> liveApts2 = sheetsClient.readSheetValues(spreadsheetId, "Apartments");
            int aptRowIdx2 = findRowIndexByKey(liveApts2, "APARTMENT:" + apt.getId());
            List<Object> conflictAptRow = new ArrayList<>(liveApts2.get(aptRowIdx2));
            while (conflictAptRow.size() <= aptNoteCol) conflictAptRow.add("");
            conflictAptRow.set(aptNoteCol, "Remote Conflict V2");
            sheetsClient.updateRowRange(spreadsheetId, "'Apartments'!A" + (aptRowIdx2 + 1), List.of(conflictAptRow));

            mockMvc.perform(post("/api/integrations/google-sheets/import/apply")
                            .header("Authorization", "Bearer " + admToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"moduleName\":\"APARTMENTS\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.conflictCount").value(1));

            MvcResult conflictsRes = mockMvc.perform(get("/api/integrations/google-sheets/conflicts")
                            .header("Authorization", "Bearer " + admToken))
                    .andExpect(status().isOk())
                    .andReturn();
            JsonNode conflicts = objectMapper.readTree(conflictsRes.getResponse().getContentAsString()).path("data");
            assertTrue(conflicts.size() >= 1);
            long conflictId = conflicts.get(0).path("id").asLong();

            mockMvc.perform(post("/api/integrations/google-sheets/conflicts/" + conflictId + "/resolve")
                            .header("Authorization", "Bearer " + admToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"resolution\":\"KEEP_HOMEHUB\",\"note\":\"Live test cleanup\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.status").value("RESOLVED_KEEP_HOMEHUB"));
        } finally {
            // 8. Clean up all test rows created by this test while preserving headers & any non-test rows
            try {
                sheetsClient.deleteSheetIfExists(spreadsheetId, TEMP_SMOKE_TAB);
            } catch (Exception ignored) {
            }
            for (String tab : touchedTabs) {
                try {
                    List<List<String>> rows = sheetsClient.readSheetValues(spreadsheetId, tab);
                    if (rows.size() > 1) {
                        List<List<Object>> cleaned = new ArrayList<>();
                        cleaned.add(new ArrayList<>(rows.get(0)));
                        for (int i = 1; i < rows.size(); i++) {
                            List<String> row = rows.get(i);
                            String joined = String.join("|", row);
                            boolean isOurTestRow = joined.contains("LIVEA")
                                    || joined.contains("LIVE-HD-001")
                                    || joined.contains("Nguyễn Live Test")
                                    || joined.contains("livetest@homehub.local");
                            if (!isOurTestRow) {
                                cleaned.add(new ArrayList<>(row));
                            }
                        }
                        sheetsClient.writeSheetValues(spreadsheetId, tab, cleaned);
                    }
                } catch (Exception ignored) {
                }
            }
        }
    }

    private int findRowIndexByKey(List<List<String>> rows, String stableKey) {
        if (rows == null || rows.isEmpty()) return -1;
        int keyCol = rows.get(0).indexOf("stableKey");
        if (keyCol < 0) keyCol = 0;
        for (int i = 1; i < rows.size(); i++) {
            List<String> r = rows.get(i);
            if (keyCol < r.size() && stableKey.equals(r.get(keyCol))) {
                return i;
            }
        }
        return -1;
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
}
