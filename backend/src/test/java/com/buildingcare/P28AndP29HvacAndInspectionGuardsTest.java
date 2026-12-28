package com.buildingcare;

import com.buildingcare.entity.*;
import com.buildingcare.entity.enums.*;
import com.buildingcare.exception.BusinessException;
import com.buildingcare.repository.*;
import com.buildingcare.security.CustomUserDetails;
import com.buildingcare.service.InspectionService;
import com.buildingcare.service.hvac.HvacAiService;
import com.buildingcare.service.hvac.HvacSimulationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:p28_p29_test;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_UPPER=false"
})
class P28AndP29HvacAndInspectionGuardsTest {

    @Autowired private HvacAiService hvacAiService;
    @Autowired private HvacSimulationService simulationService;
    @Autowired private HvacAiRecommendationRepository recommendationRepository;
    @Autowired private InspectionService inspectionService;
    @Autowired private InspectionRequestRepository inspectionRequestRepository;
    @Autowired private InspectionChecklistItemRepository checklistRepository;
    @Autowired private RoleRepository roleRepository;
    @Autowired private UserRepository userRepository;

    private User techUser;

    @BeforeEach
    void setUp() {
        Role techRole = roleRepository.findByCode(RoleCode.TECHNICIAN)
                .orElseGet(() -> roleRepository.save(Role.builder().code(RoleCode.TECHNICIAN).name("Kỹ thuật").build()));
        techUser = userRepository.findByUsernameWithRoles("p28_tech").orElseGet(() -> {
            User u = User.builder()
                    .username("p28_tech").passwordHash("hash")
                    .fullName("Tech P28").email("p28_tech@homehub.local").phone("0900002828")
                    .status(UserStatus.ACTIVE).build();
            u.getUserRoles().add(UserRole.builder().user(u).role(techRole).build());
            return userRepository.save(u);
        });
        CustomUserDetails principal = new CustomUserDetails(techUser);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }

    @Test
    @DisplayName("P2.8: Already APPLIED or EXPIRED HVAC AI recommendations cannot be re-applied")
    void appliedOrExpiredHvacRecommendationCannotBeReapplied() {
        HvacSimulation sim = simulationService.getOrCreateSimulation();
        HvacAiRecommendation applied = recommendationRepository.save(HvacAiRecommendation.builder()
                .simulation(sim)
                .recommendationType("ENERGY_OPTIMIZATION")
                .recommendedMode(HvacOperatingMode.COOLING)
                .targetTemperature(new BigDecimal("24.5"))
                .fanLevel(HvacLevel.MEDIUM)
                .ventilationLevel(HvacLevel.AUTO)
                .status(HvacRecommendationStatus.APPLIED)
                .sourceEngine("RULE_BASED")
                .build());

        HvacAiRecommendation expired = recommendationRepository.save(HvacAiRecommendation.builder()
                .simulation(sim)
                .recommendationType("ENERGY_OPTIMIZATION")
                .recommendedMode(HvacOperatingMode.COOLING)
                .targetTemperature(new BigDecimal("25.0"))
                .fanLevel(HvacLevel.LOW)
                .ventilationLevel(HvacLevel.AUTO)
                .status(HvacRecommendationStatus.EXPIRED)
                .sourceEngine("RULE_BASED")
                .build());

        assertThrows(BusinessException.class, () -> hvacAiService.applyRecommendation(applied.getId()));
        assertThrows(BusinessException.class, () -> hvacAiService.applyRecommendation(expired.getId()));
    }

    @Test
    @DisplayName("P2.9: Inspection in NEEDS_REWORK cannot be submitted for approval with old checklist results")
    void needsReworkInspectionCannotSubmitDirectlyWithOldResults() {
        InspectionRequest req = inspectionRequestRepository.save(InspectionRequest.builder()
                .requestCode("INSP-P29-" + System.nanoTime())
                .title("Kiểm tra P29")
                .workType(InspectionWorkType.ELECTRICAL_MAINTENANCE)
                .assignedTechnician(techUser)
                .createdBy(techUser)
                .workCompletedAt(LocalDateTime.now())
                .requestedAt(LocalDateTime.now())
                .executionSummary("Đã sửa")
                .status(InspectionStatus.NEEDS_REWORK)
                .reworkRound(2)
                .reworkReason("Cần kiểm tra lại")
                .build());

        checklistRepository.save(InspectionChecklistItem.builder()
                .inspectionRequest(req)
                .itemOrder(1)
                .criteriaName("Kiểm tra an toàn")
                .requirementDescription("Đo kiểm tra an toàn sau khắc phục")
                .mandatory(true)
                .result(ChecklistItemResult.PASS)
                .build());

        assertThrows(BusinessException.class, () -> inspectionService.submitForApproval(req.getId()));
    }
}
