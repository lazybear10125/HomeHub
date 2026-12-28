package com.buildingcare;

import com.buildingcare.entity.*;
import com.buildingcare.entity.enums.*;
import com.buildingcare.repository.*;
import com.buildingcare.security.CustomUserDetails;
import com.buildingcare.security.JwtService;
import com.buildingcare.service.ai.LlmProviderClient;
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
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:finance_notif_test;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_UPPER=false"
})
class FinanceNotificationIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;
    @Autowired private RoleRepository roleRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private BuildingRepository buildingRepository;
    @Autowired private FloorRepository floorRepository;
    @Autowired private ApartmentRepository apartmentRepository;
    @Autowired private ResidentRepository residentRepository;
    @Autowired private ApartmentResidentRepository apartmentResidentRepository;
    @Autowired private InvoiceRepository invoiceRepository;
    @Autowired private FinanceNotificationRepository financeNotificationRepository;
    @Autowired private FinanceNotificationRecipientRepository recipientRepository;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private ActivityLogRepository activityLogRepository;

    @MockitoBean private LlmProviderClient llmProviderClient;

    private String accountantToken;
    private String residentToken;
    private String otherResidentToken;
    private Invoice targetInvoice;

    @BeforeEach
    void setup() {
        recipientRepository.deleteAll();
        financeNotificationRepository.deleteAll();
        notificationRepository.deleteAll();
        activityLogRepository.deleteAll();
        invoiceRepository.deleteAll();
        apartmentResidentRepository.deleteAll();
        residentRepository.deleteAll();
        apartmentRepository.deleteAll();
        floorRepository.deleteAll();
        buildingRepository.deleteAll();
        userRepository.deleteAll();

        User accountant = createUser("fin_acc", "0920000001", RoleCode.ACCOUNTANT);
        User resident = createUser("fin_res1", "0920000002", RoleCode.RESIDENT);
        User otherResident = createUser("fin_res2", "0920000003", RoleCode.RESIDENT);

        accountantToken = jwtService.generateAccessToken(new CustomUserDetails(accountant));
        residentToken = jwtService.generateAccessToken(new CustomUserDetails(resident));
        otherResidentToken = jwtService.generateAccessToken(new CustomUserDetails(otherResident));

        Building building = buildingRepository.save(Building.builder()
                .code("A")
                .name("Tòa A")
                .address("128 Nguyễn Văn Cừ")
                .status("ACTIVE")
                .build());

        Floor floor5 = floorRepository.save(Floor.builder()
                .building(building)
                .floorNumber(5)
                .name("Tầng 5")
                .zoneType(FloorZoneType.RESIDENTIAL)
                .status("ACTIVE")
                .build());

        Apartment aptA0501 = apartmentRepository.save(Apartment.builder()
                .building(building)
                .floor(floor5)
                .floorNumber(5)
                .apartmentNumber("01")
                .apartmentCode("A0501")
                .area(new BigDecimal("72.5"))
                .roomCount(2)
                .status(ApartmentStatus.OCCUPIED)
                .build());

        Apartment aptA0502 = apartmentRepository.save(Apartment.builder()
                .building(building)
                .floor(floor5)
                .floorNumber(5)
                .apartmentNumber("02")
                .apartmentCode("A0502")
                .area(new BigDecimal("68.0"))
                .roomCount(2)
                .status(ApartmentStatus.OCCUPIED)
                .build());

        Resident res1 = residentRepository.save(Resident.builder()
                .user(resident)
                .fullName("Nguyễn Văn A")
                .phone("0920000002")
                .status("ACTIVE")
                .build());
        apartmentResidentRepository.save(ApartmentResident.builder()
                .apartment(aptA0501)
                .resident(res1)
                .relationshipType(RelationshipType.OWNER)
                .primaryResident(true)
                .active(true)
                .startDate(LocalDate.of(2025, 1, 1))
                .build());

        Resident res2 = residentRepository.save(Resident.builder()
                .user(otherResident)
                .fullName("Trần Thị B")
                .phone("0920000003")
                .status("ACTIVE")
                .build());
        apartmentResidentRepository.save(ApartmentResident.builder()
                .apartment(aptA0502)
                .resident(res2)
                .relationshipType(RelationshipType.OWNER)
                .primaryResident(true)
                .active(true)
                .startDate(LocalDate.of(2025, 1, 1))
                .build());

        targetInvoice = invoiceRepository.save(Invoice.builder()
                .invoiceCode("INV-FIN-TEST-0501")
                .apartment(aptA0501)
                .billingMonth(12)
                .billingYear(2026)
                .dueDate(LocalDate.of(2026, 12, 25))
                .totalAmount(new BigDecimal("1500000"))
                .paidAmount(BigDecimal.ZERO)
                .remainingAmount(new BigDecimal("1500000"))
                .status(InvoiceStatus.UNPAID)
                .createdBy(accountant)
                .build());
    }

    private User createUser(String username, String phone, RoleCode roleCode) {
        Role role = roleRepository.findByCode(roleCode)
                .orElseGet(() -> roleRepository.save(Role.builder().code(roleCode).name(roleCode.name()).build()));
        User user = User.builder()
                .username(username)
                .passwordHash(passwordEncoder.encode("123456"))
                .fullName("Test " + username)
                .email(username + "@homehub.test")
                .phone(phone)
                .status(UserStatus.ACTIVE)
                .build();
        user.getUserRoles().add(UserRole.builder().user(user).role(role).build());
        return userRepository.save(user);
    }

    @Test
    @DisplayName("AI Finance Analysis: valid JSON response and fallback on invalid JSON or API error")
    void aiAnalyzeSuccessAndFallbacks() throws Exception {
        when(llmProviderClient.isConfigured()).thenReturn(true);
        when(llmProviderClient.generateStructuredJson(any())).thenReturn("""
                {
                  "title": "Thông báo phí dịch vụ tháng 12/2026 - Căn hộ A0501",
                  "summary": "Kỳ thanh toán này vẫn còn khoản phí chưa được hoàn tất.",
                  "description": "Căn hộ A0501 có hóa đơn kỳ 12/2026 cần thanh toán trước hạn.",
                  "paymentReminder": "Vui lòng thanh toán số tiền còn lại đúng hạn.",
                  "suggestedTone": "NHAC_NHO_LICH_SU",
                  "recommendation": "Gửi thông báo nhắc nhở cho cư dân căn hộ A0501."
                }
                """);

        String reqBody = objectMapper.writeValueAsString(Map.of(
                "billingMonth", targetInvoice.getBillingMonth(),
                "billingYear", targetInvoice.getBillingYear(),
                "invoiceIds", List.of(targetInvoice.getId())
        ));

        mockMvc.perform(post("/api/finance/ai/analyze")
                        .header("Authorization", "Bearer " + accountantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reqBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.aiGenerated").value(true))
                .andExpect(jsonPath("$.data.title").value("Thông báo phí dịch vụ tháng 12/2026 - Căn hộ A0501"));

        // Invalid JSON -> graceful fallback
        when(llmProviderClient.generateStructuredJson(any())).thenReturn("{invalid json");
        mockMvc.perform(post("/api/finance/ai/analyze")
                        .header("Authorization", "Bearer " + accountantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reqBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.aiGenerated").value(false))
                .andExpect(jsonPath("$.data.fallbackReason").isNotEmpty());

        // API exception -> graceful fallback
        when(llmProviderClient.generateStructuredJson(any())).thenThrow(new RuntimeException("Gemini timeout"));
        mockMvc.perform(post("/api/finance/ai/analyze")
                        .header("Authorization", "Bearer " + accountantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reqBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.aiGenerated").value(false))
                .andExpect(jsonPath("$.data.modelName").value("RULE_BASED_FALLBACK"));
    }

    @Test
    @DisplayName("Workflow DRAFT -> REVIEWED -> SENT, no duplicate send, Resident read isolation & stats")
    void endToEndFinanceNotificationWorkflowAndSecurity() throws Exception {
        // 1. Resident cannot access Accountant AI/send endpoints
        mockMvc.perform(post("/api/finance/ai/analyze")
                        .header("Authorization", "Bearer " + residentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"billingMonth\":12,\"billingYear\":2026}"))
                .andExpect(status().isForbidden());

        // 2. Accountant saves DRAFT
        String draftBody = objectMapper.writeValueAsString(Map.of(
                "billingMonth", targetInvoice.getBillingMonth(),
                "billingYear", targetInvoice.getBillingYear(),
                "apartmentId", targetInvoice.getApartment().getId(),
                "invoiceIds", List.of(targetInvoice.getId()),
                "title", "Thông báo phí tháng 12/2026",
                "summary", "Vui lòng kiểm tra và thanh toán khoản phí kỳ 12/2026.",
                "description", "Chi tiết các khoản phí kỳ 12/2026 của căn hộ A0501.",
                "paymentReminder", "Hạn thanh toán: 25/12/2026",
                "aiGenerated", false
        ));

        MvcResult draftRes = mockMvc.perform(post("/api/finance/notifications/draft")
                        .header("Authorization", "Bearer " + accountantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(draftBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("DRAFT"))
                .andReturn();

        long draftId = objectMapper.readTree(draftRes.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        // 3. Cannot send without confirmed=true
        String unconfirmedBody = objectMapper.writeValueAsString(Map.of(
                "draftId", draftId,
                "billingMonth", targetInvoice.getBillingMonth(),
                "billingYear", targetInvoice.getBillingYear(),
                "apartmentId", targetInvoice.getApartment().getId(),
                "invoiceIds", List.of(targetInvoice.getId()),
                "title", "Thông báo phí tháng 12/2026",
                "summary", "Vui lòng kiểm tra và thanh toán khoản phí kỳ 12/2026.",
                "description", "Chi tiết các khoản phí kỳ 12/2026 của căn hộ A0501.",
                "confirmed", false
        ));
        mockMvc.perform(post("/api/finance/notifications/send")
                        .header("Authorization", "Bearer " + accountantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(unconfirmedBody))
                .andExpect(status().isBadRequest());

        // 4. Mark reviewed, then send with confirmed=true
        mockMvc.perform(post("/api/finance/notifications/" + draftId + "/review")
                        .header("Authorization", "Bearer " + accountantToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("REVIEWED"));

        String confirmedBody = objectMapper.writeValueAsString(Map.of(
                "draftId", draftId,
                "billingMonth", targetInvoice.getBillingMonth(),
                "billingYear", targetInvoice.getBillingYear(),
                "apartmentId", targetInvoice.getApartment().getId(),
                "invoiceIds", List.of(targetInvoice.getId()),
                "title", "Thông báo phí tháng 12/2026",
                "summary", "Vui lòng kiểm tra và thanh toán khoản phí kỳ 12/2026.",
                "description", "Chi tiết các khoản phí kỳ 12/2026 của căn hộ A0501.",
                "confirmed", true
        ));
        mockMvc.perform(post("/api/finance/notifications/send")
                        .header("Authorization", "Bearer " + accountantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(confirmedBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("SENT"))
                .andExpect(jsonPath("$.data.sentCount").value(1));

        // 5. Duplicate send on same draftId is rejected (409 Conflict)
        mockMvc.perform(post("/api/finance/notifications/send")
                        .header("Authorization", "Bearer " + accountantToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(confirmedBody))
                .andExpect(status().isConflict());

        // 6. Resident views their finance notification
        MvcResult residentListRes = mockMvc.perform(get("/api/resident/notifications")
                        .header("Authorization", "Bearer " + residentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].apartmentCode").value("A0501"))
                .andReturn();

        JsonNode firstItem = objectMapper.readTree(residentListRes.getResponse().getContentAsString())
                .path("data").path("content").get(0);
        long recipientId = firstItem.path("id").asLong();
        long linkedNotifId = firstItem.path("notificationId").asLong();

        // Resident can view detail
        mockMvc.perform(get("/api/resident/notifications/" + recipientId)
                        .header("Authorization", "Bearer " + residentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.invoices[0].id").value(targetInvoice.getId()));

        // Another resident CANNOT view this notification (403 Forbidden)
        mockMvc.perform(get("/api/resident/notifications/" + recipientId)
                        .header("Authorization", "Bearer " + otherResidentToken))
                .andExpect(status().isForbidden());

        // Resident marks notification as read -> invoice status remains UNPAID!
        InvoiceStatus beforeStatus = invoiceRepository.findById(targetInvoice.getId()).orElseThrow().getStatus();
        mockMvc.perform(patch("/api/notifications/" + linkedNotifId + "/read")
                        .header("Authorization", "Bearer " + residentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.read").value(true));
        InvoiceStatus afterStatus = invoiceRepository.findById(targetInvoice.getId()).orElseThrow().getStatus();
        assertEquals(beforeStatus, afterStatus, "Reading a notification must NOT change invoice payment status");

        // Accountant stats reflect readCount == 1
        mockMvc.perform(get("/api/finance/notifications/stats")
                        .header("Authorization", "Bearer " + accountantToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalSentBatches").value(1))
                .andExpect(jsonPath("$.data.readCount").value(1));
    }
}
