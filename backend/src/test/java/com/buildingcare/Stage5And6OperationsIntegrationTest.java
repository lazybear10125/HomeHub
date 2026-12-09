package com.buildingcare;

import com.buildingcare.entity.*;
import com.buildingcare.entity.enums.*;
import com.buildingcare.repository.*;
import com.buildingcare.security.CustomUserDetails;
import com.buildingcare.security.JwtService;
import com.buildingcare.service.ScheduledOperationsService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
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

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:stage5_6_test;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_UPPER=false"
})
class Stage5And6OperationsIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;
    @Autowired private ScheduledOperationsService scheduledOperationsService;
    @Autowired private com.buildingcare.service.ActivityLogService activityLogService;

    @Autowired private RoleRepository roleRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordResetTokenRepository passwordResetTokenRepository;
    @Autowired private RefreshTokenRepository refreshTokenRepository;
    @Autowired private BuildingRepository buildingRepository;
    @Autowired private FloorRepository floorRepository;
    @Autowired private ApartmentRepository apartmentRepository;
    @Autowired private ResidentRepository residentRepository;
    @Autowired private ApartmentOwnerRepository apartmentOwnerRepository;
    @Autowired private ApartmentResidentRepository apartmentResidentRepository;
    @Autowired private VehicleRepository vehicleRepository;
    @Autowired private FeeTypeRepository feeTypeRepository;
    @Autowired private UtilityMeterReadingRepository utilityMeterReadingRepository;
    @Autowired private InvoiceRepository invoiceRepository;
    @Autowired private PaymentRepository paymentRepository;
    @Autowired private ComplaintCategoryRepository categoryRepository;
    @Autowired private ComplaintStatusHistoryRepository historyRepository;
    @Autowired private ComplaintAttachmentRepository attachmentRepository;
    @Autowired private ComplaintAssignmentRepository assignmentRepository;
    @Autowired private ComplaintRepository complaintRepository;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private ActivityLogRepository activityLogRepository;
    @Autowired private MaintenanceLogRepository maintenanceLogRepository;
    @Autowired private MaintenanceScheduleRepository maintenanceScheduleRepository;
    @Autowired private BuildingAssetRepository buildingAssetRepository;

    private User adminUser;
    private User managerUser;
    private User accountantUser;
    private User techUser;
    private User residentUser;
    private Building buildingA;
    private Floor floor1;
    private Apartment apt101;
    private Resident resident1;
    private ApartmentResident residency1;
    private ComplaintCategory catTech;

    @BeforeEach
    void setUp() {
        maintenanceLogRepository.deleteAll();
        maintenanceScheduleRepository.deleteAll();
        buildingAssetRepository.deleteAll();
        notificationRepository.deleteAll();
        activityLogRepository.deleteAll();
        passwordResetTokenRepository.deleteAll();
        refreshTokenRepository.deleteAll();
        paymentRepository.deleteAll();
        invoiceRepository.deleteAll();
        utilityMeterReadingRepository.deleteAll();
        vehicleRepository.deleteAll();
        historyRepository.deleteAll();
        attachmentRepository.deleteAll();
        assignmentRepository.deleteAll();
        complaintRepository.deleteAll();
        apartmentOwnerRepository.deleteAll();
        apartmentResidentRepository.deleteAll();
        residentRepository.deleteAll();
        apartmentRepository.deleteAll();
        floorRepository.deleteAll();
        buildingRepository.deleteAll();
        userRepository.deleteAll();

        adminUser = createUser("s56_adm", "0956000001", RoleCode.ADMIN);
        managerUser = createUser("s56_mgr", "0956000002", RoleCode.MANAGER);
        accountantUser = createUser("s56_acc", "0956000003", RoleCode.ACCOUNTANT);
        techUser = createUser("s56_tech", "0956000004", RoleCode.TECHNICIAN);
        residentUser = createUser("s56_res", "0956000005", RoleCode.RESIDENT);

        buildingA = buildingRepository.save(Building.builder().code("A").name("Tòa A").status("ACTIVE").build());
        floor1 = floorRepository.save(Floor.builder().building(buildingA).floorNumber(1).name("Tầng 1").status("ACTIVE").build());
        apt101 = apartmentRepository.save(Apartment.builder()
                .building(buildingA).floor(floor1).floorNumber(1).apartmentNumber("01").apartmentCode("A0101")
                .area(new BigDecimal("70.00")).roomCount(2).status(ApartmentStatus.OCCUPIED).build());

        resident1 = residentRepository.save(Resident.builder()
                .user(residentUser)
                .fullName("Lê Cư Dân")
                .email(residentUser.getEmail())
                .phone(residentUser.getPhone())
                .idCardNumber("079095600001")
                .status("ACTIVE")
                .build());
        residency1 = apartmentResidentRepository.save(ApartmentResident.builder()
                .apartment(apt101)
                .resident(resident1)
                .relationshipType(RelationshipType.TENANT)
                .startDate(LocalDate.now().minusMonths(3))
                .primaryResident(true)
                .active(true)
                .build());

        catTech = categoryRepository.findByCode("TECHNICAL").orElseThrow();
    }

    @Test
    @DisplayName("Stage 5: Utility meter readings integrate into batch invoicing, schedulers alert SLA/overdue, and Accountant gets payment alerts")
    void utilityReadingsBatchBillingSchedulersAndNotifications() throws Exception {
        // Ensure OTHER vehicle parking fee exists
        if (feeTypeRepository.findByCode("OTHER_VEHICLE_PARKING").isEmpty()) {
            feeTypeRepository.save(FeeType.builder()
                    .code("OTHER_VEHICLE_PARKING")
                    .name("Phí gửi xe đạp / xe điện")
                    .unit("xe/tháng")
                    .calculationMethod(CalculationMethod.PER_VEHICLE)
                    .defaultUnitPrice(new BigDecimal("50000.00"))
                    .category(FeeCategory.OTHER)
                    .active(true)
                    .build());
        }

        // Register an OTHER vehicle
        mockMvc.perform(post("/api/vehicles")
                        .header("Authorization", "Bearer " + tokenFor(residentUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "apartmentId", apt101.getId(),
                                "vehicleType", "OTHER",
                                "licensePlate", "XD-001",
                                "brand", "VinFast"
                        ))))
                .andExpect(status().isCreated());

        // Invalid reading (current < previous) -> 400
        mockMvc.perform(post("/api/utility-readings/batch")
                        .header("Authorization", "Bearer " + tokenFor(accountantUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "utilityType", "ELECTRICITY",
                                "billingMonth", 2,
                                "billingYear", 2026,
                                "readings", List.of(Map.of(
                                        "apartmentId", apt101.getId(),
                                        "previousIndex", 200,
                                        "currentIndex", 150
                                ))
                        ))))
                .andExpect(status().isBadRequest());

        // Save valid ELECTRICITY & WATER readings for 2/2026
        mockMvc.perform(post("/api/utility-readings/batch")
                        .header("Authorization", "Bearer " + tokenFor(accountantUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "utilityType", "ELECTRICITY",
                                "billingMonth", 2,
                                "billingYear", 2026,
                                "readings", List.of(Map.of(
                                        "apartmentId", apt101.getId(),
                                        "previousIndex", 100,
                                        "currentIndex", 220
                                ))
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].consumption").value(120));

        mockMvc.perform(post("/api/utility-readings/batch")
                        .header("Authorization", "Bearer " + tokenFor(managerUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "utilityType", "WATER",
                                "billingMonth", 2,
                                "billingYear", 2026,
                                "readings", List.of(Map.of(
                                        "apartmentId", apt101.getId(),
                                        "previousIndex", 10,
                                        "currentIndex", 25
                                ))
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].consumption").value(15));

        // Next month auto-suggests previousIndex = 220
        mockMvc.perform(get("/api/utility-readings?year=2026&month=3&utilityType=ELECTRICITY")
                        .header("Authorization", "Bearer " + tokenFor(accountantUser)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].previousIndex").value(220))
                .andExpect(jsonPath("$.data[0].recorded").value(false));

        // Resident can view my readings; Technician is forbidden
        mockMvc.perform(get("/api/utility-readings/my")
                        .header("Authorization", "Bearer " + tokenFor(residentUser)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(2)));
        mockMvc.perform(get("/api/utility-readings?year=2026&month=2&utilityType=ELECTRICITY")
                        .header("Authorization", "Bearer " + tokenFor(techUser)))
                .andExpect(status().isForbidden());

        // Batch generate invoice for 2/2026 automatically bills Electricity (120 * 3000), Water (15 * 18000), and OTHER vehicle (1 * 50000)
        mockMvc.perform(post("/api/invoices/generate-batch")
                        .header("Authorization", "Bearer " + tokenFor(accountantUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "billingMonth", 2,
                                "billingYear", 2026,
                                "dueDate", LocalDate.now().minusDays(2).toString()
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.createdCount").value(1));

        Invoice createdInv = invoiceRepository.findByApartmentIdAndBillingYearAndBillingMonth(apt101.getId(), 2026, 2)
                .orElseThrow();

        // Resident submits PENDING bank transfer -> Accountant receives notification!
        mockMvc.perform(post("/api/payments")
                        .header("Authorization", "Bearer " + tokenFor(residentUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "invoiceId", createdInv.getId(),
                                "amount", 100000,
                                "paymentMethod", "BANK_TRANSFER",
                                "transactionReference", "TX-ACC-ALERT-01"
                        ))))
                .andExpect(status().isCreated());

        List<Notification> accNotifs = notificationRepository
                .findByUserIdOrderByCreatedAtDesc(accountantUser.getId(), PageRequest.of(0, 10))
                .getContent();
        assertTrue(accNotifs.stream().anyMatch(n -> n.getType() == NotificationType.PAYMENT && n.getTitle().contains(createdInv.getInvoiceCode())));

        // Scheduled overdue invoice sweep marks dueDate < today invoice OVERDUE and notifies resident
        int overdueUpdated = scheduledOperationsService.runOverdueInvoiceSweep();
        assertEquals(1, overdueUpdated);
        assertEquals(InvoiceStatus.OVERDUE, invoiceRepository.findById(createdInv.getId()).orElseThrow().getStatus());

        // Scheduled complaint SLA sweep alerts manager + assigned technician idempotently
        Complaint overdueComplaint = complaintRepository.save(Complaint.builder()
                .code("PA-SLA-001")
                .apartment(apt101)
                .resident(resident1)
                .category(catTech)
                .title("Hỏng thang máy khẩn")
                .description("Kẹt cửa thang máy tầng 1")
                .priority(ComplaintPriority.URGENT)
                .status(ComplaintStatus.ASSIGNED)
                .dueDate(LocalDateTime.now().minusHours(2))
                .build());
        assignmentRepository.save(ComplaintAssignment.builder()
                .complaint(overdueComplaint)
                .technician(techUser)
                .assignedBy(managerUser)
                .current(true)
                .status(AssignmentStatus.ASSIGNED)
                .build());

        assertEquals(1, scheduledOperationsService.scanOverdueComplaintSla());
        assertEquals(0, scheduledOperationsService.scanOverdueComplaintSla(), "Idempotent SLA scan must not duplicate notifications");
        assertTrue(notificationRepository.existsByUserIdAndTitle(techUser.getId(), "Cảnh báo quá hạn SLA: PA-SLA-001"));
    }

    @Test
    @DisplayName("Stage 6: Vehicle validation + auto-deactivate on residency end, task return, building/floor delete, user reset, maintenance")
    void vehicleLifecycleTaskReturnCrudAndPreventiveMaintenance() throws Exception {
        // Strict license plate check
        mockMvc.perform(post("/api/vehicles")
                        .header("Authorization", "Bearer " + tokenFor(residentUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "apartmentId", apt101.getId(),
                                "vehicleType", "MOTORBIKE",
                                "licensePlate", "123"
                        ))))
                .andExpect(status().isBadRequest());

        MvcResult vehRes = mockMvc.perform(post("/api/vehicles")
                        .header("Authorization", "Bearer " + tokenFor(residentUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "apartmentId", apt101.getId(),
                                "vehicleType", "MOTORBIKE",
                                "licensePlate", "29B1-56789",
                                "brand", "Honda"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        long vehicleId = objectMapper.readTree(vehRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        // Ending residency automatically deactivates resident's active vehicle
        mockMvc.perform(post("/api/residents/residencies/" + residency1.getId() + "/end")
                        .header("Authorization", "Bearer " + tokenFor(managerUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "endDate", LocalDate.now().toString(),
                                "note", "Chuyển đi"
                        ))))
                .andExpect(status().isOk());
        assertEquals(VehicleStatus.INACTIVE, vehicleRepository.findById(vehicleId).orElseThrow().getStatus());

        // Technician task return flow
        Complaint complaint = complaintRepository.save(Complaint.builder()
                .code("PA-RET-001")
                .apartment(apt101)
                .resident(resident1)
                .category(catTech)
                .title("Sự cố ống nước")
                .description("Rò rỉ ống kỹ thuật")
                .priority(ComplaintPriority.HIGH)
                .status(ComplaintStatus.ASSIGNED)
                .build());
        ComplaintAssignment assign = assignmentRepository.save(ComplaintAssignment.builder()
                .complaint(complaint)
                .technician(techUser)
                .assignedBy(managerUser)
                .current(true)
                .status(AssignmentStatus.ASSIGNED)
                .build());

        mockMvc.perform(get("/api/complaint-assignments/my-tasks?status=ASSIGNED")
                        .header("Authorization", "Bearer " + tokenFor(techUser)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content", hasSize(1)));

        mockMvc.perform(post("/api/complaint-assignments/" + assign.getId() + "/return")
                        .header("Authorization", "Bearer " + tokenFor(techUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("reason", "Cần thợ chuyên ngành PCCC"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("RETURNED"))
                .andExpect(jsonPath("$.data.current").value(false));
        assertEquals(ComplaintStatus.CONFIRMED, complaintRepository.findById(complaint.getId()).orElseThrow().getStatus());

        // Building / floor safe delete + Admin send-reset
        mockMvc.perform(delete("/api/floors/" + floor1.getId())
                        .header("Authorization", "Bearer " + tokenFor(adminUser)))
                .andExpect(status().isBadRequest());

        Building emptyB = buildingRepository.save(Building.builder().code("Z").name("Tòa Z").status("ACTIVE").build());
        Floor emptyF = floorRepository.save(Floor.builder().building(emptyB).floorNumber(1).name("Tầng 1 Z").status("ACTIVE").build());
        mockMvc.perform(delete("/api/buildings/" + emptyB.getId())
                        .header("Authorization", "Bearer " + tokenFor(adminUser)))
                .andExpect(status().isBadRequest());
        mockMvc.perform(delete("/api/floors/" + emptyF.getId())
                        .header("Authorization", "Bearer " + tokenFor(adminUser)))
                .andExpect(status().isOk());
        mockMvc.perform(delete("/api/buildings/" + emptyB.getId())
                        .header("Authorization", "Bearer " + tokenFor(adminUser)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/users/" + techUser.getId() + "/send-reset")
                        .header("Authorization", "Bearer " + tokenFor(adminUser)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.resetLink", containsString("token=")));

        // Building Asset & Maintenance Schedule & Log flow
        MvcResult assetRes = mockMvc.perform(post("/api/maintenance/assets")
                        .header("Authorization", "Bearer " + tokenFor(managerUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "code", "ELV-A01",
                                "name", "Thang máy Mitsubishi 01",
                                "category", "ELEVATOR",
                                "buildingId", buildingA.getId(),
                                "location", "Sảnh A"
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        long assetId = objectMapper.readTree(assetRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        LocalDate dueSoon = LocalDate.now().plusDays(1);
        MvcResult schedRes = mockMvc.perform(post("/api/maintenance/schedules")
                        .header("Authorization", "Bearer " + tokenFor(managerUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "assetId", assetId,
                                "title", "Kiểm tra cáp và phanh thang máy định kỳ",
                                "frequencyDays", 30,
                                "nextDueDate", dueSoon.toString(),
                                "assignedTechnicianId", techUser.getId()
                        ))))
                .andExpect(status().isCreated())
                .andReturn();
        long schedId = objectMapper.readTree(schedRes.getResponse().getContentAsString()).path("data").path("id").asLong();

        assertEquals(1, scheduledOperationsService.scanUpcomingMaintenanceSchedules());

        mockMvc.perform(post("/api/maintenance/logs")
                        .header("Authorization", "Bearer " + tokenFor(techUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "assetId", assetId,
                                "scheduleId", schedId,
                                "result", "ISSUE_FOUND",
                                "cost", 450000,
                                "summary", "Đã tra dầu và phát hiện cảm biến cửa cần thay thế"
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.result").value("ISSUE_FOUND"));

        MaintenanceSchedule advanced = maintenanceScheduleRepository.findById(schedId).orElseThrow();
        assertEquals(LocalDate.now().plusDays(30), advanced.getNextDueDate());
    }

    @Test
    @DisplayName("Creating RESIDENT user without phone does not fail NOT NULL constraint & ActivityLog truncates long details")
    void createResidentUserWithoutPhoneAndLongActivityLog() throws Exception {
        mockMvc.perform(post("/api/users")
                        .header("Authorization", "Bearer " + tokenFor(adminUser))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", "nophoneres",
                                "password", "SecretPass123",
                                "fullName", "No Phone Resident",
                                "email", "nophoneres@buildingcare.test",
                                "roles", List.of("RESIDENT")
                        ))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.username").value("nophoneres"));

        mockMvc.perform(get("/api/residents")
                        .param("keyword", "nophoneres")
                        .header("Authorization", "Bearer " + tokenFor(adminUser)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].fullName").value("No Phone Resident"))
                .andExpect(jsonPath("$.data.content[0].phone").doesNotExist());

        String longDetail = "A".repeat(1500);
        activityLogService.log(adminUser.getId(), adminUser.getUsername(), "AUDIT_LONG_DETAILS", "SYSTEM", 1L, longDetail);
        List<ActivityLog> logs = activityLogRepository.findAll();
        assertTrue(logs.stream().anyMatch(l -> "AUDIT_LONG_DETAILS".equals(l.getAction()) && l.getDetails().length() == 1000));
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
