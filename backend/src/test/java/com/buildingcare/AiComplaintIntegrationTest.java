package com.buildingcare;

import com.buildingcare.dto.complaint.ComplaintDtos;
import com.buildingcare.entity.*;
import com.buildingcare.entity.enums.*;
import com.buildingcare.repository.*;
import com.buildingcare.security.CustomUserDetails;
import com.buildingcare.service.ComplaintService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class AiComplaintIntegrationTest {

    @Autowired private ComplaintService complaintService;
    @Autowired private ComplaintRepository complaintRepository;
    @Autowired private ComplaintCategoryRepository categoryRepository;
    @Autowired private RoleRepository roleRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private BuildingRepository buildingRepository;
    @Autowired private FloorRepository floorRepository;
    @Autowired private ApartmentRepository apartmentRepository;
    @Autowired private ResidentRepository residentRepository;
    @Autowired private ApartmentResidentRepository apartmentResidentRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    @Test
    void createAiAssistedComplaintPersistsNullableMetadataAndIsIdempotentOnClientRequestId() {
        Role residentRole = roleRepository.findByCode(RoleCode.RESIDENT)
                .orElseGet(() -> roleRepository.save(Role.builder().code(RoleCode.RESIDENT).name("Cư dân").build()));
        User user = User.builder()
                .username("ai_resident_" + UUID.randomUUID().toString().substring(0, 6))
                .passwordHash(passwordEncoder.encode("Secret@123"))
                .fullName("Nguyễn AI Test")
                .email("ai_" + UUID.randomUUID().toString().substring(0, 6) + "@test.local")
                .phone("0909" + (int) (100000 + Math.random() * 800000))
                .status(UserStatus.ACTIVE)
                .build();
        user.getUserRoles().add(UserRole.builder().user(user).role(residentRole).build());
        user = userRepository.save(user);

        Building building = buildingRepository.save(Building.builder()
                .code("T" + UUID.randomUUID().toString().substring(0, 4).toUpperCase())
                .name("Tòa Test")
                .status("ACTIVE")
                .build());
        Floor floor = floorRepository.save(Floor.builder()
                .building(building)
                .floorNumber(3)
                .name("Tầng 3")
                .status("ACTIVE")
                .build());
        Apartment apt = apartmentRepository.save(Apartment.builder()
                .building(building)
                .floor(floor)
                .floorNumber(3)
                .apartmentNumber("01")
                .apartmentCode(building.getCode() + "0301")
                .area(BigDecimal.valueOf(70))
                .roomCount(2)
                .status(ApartmentStatus.OCCUPIED)
                .build());
        Resident resident = residentRepository.save(Resident.builder()
                .user(user)
                .fullName(user.getFullName())
                .phone(user.getPhone())
                .email(user.getEmail())
                .status("ACTIVE")
                .build());
        apartmentResidentRepository.save(ApartmentResident.builder()
                .apartment(apt)
                .resident(resident)
                .relationshipType(RelationshipType.OWNER)
                .startDate(LocalDate.now())
                .active(true)
                .build());

        ComplaintCategory cat = categoryRepository.findByCode("UTILITIES")
                .orElseGet(() -> categoryRepository.save(ComplaintCategory.builder()
                        .code("UTILITIES").name("Điện nước").active(true).build()));

        CustomUserDetails details = new CustomUserDetails(user);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(details, null, details.getAuthorities()));

        try {
            ComplaintDtos.CreateComplaintRequest req = new ComplaintDtos.CreateComplaintRequest();
            req.setApartmentId(apt.getId());
            req.setCategoryId(cat.getId());
            req.setTitle("Rò rỉ nước bồn rửa");
            req.setDescription("Nước chảy nhiều dưới tủ bếp");
            req.setLocationDetail("Phòng bếp");
            req.setPriority(ComplaintPriority.HIGH);

            String clientRequestId = "req-" + UUID.randomUUID();
            long countBefore = complaintRepository.count();

            ComplaintDtos.ComplaintResponse first = complaintService.createAiAssistedComplaint(
                    req,
                    "Tóm tắt AI: Rò rỉ nước tủ bếp",
                    ComplaintPriority.HIGH,
                    "UTILITIES",
                    clientRequestId
            );
            ComplaintDtos.ComplaintResponse second = complaintService.createAiAssistedComplaint(
                    req,
                    "Tóm tắt AI: Rò rỉ nước tủ bếp",
                    ComplaintPriority.HIGH,
                    "UTILITIES",
                    clientRequestId
            );

            assertEquals(countBefore + 1, complaintRepository.count());
            assertEquals(first.getId(), second.getId());
            assertEquals(first.getCode(), second.getCode());
            assertEquals("Tóm tắt AI: Rò rỉ nước tủ bếp", first.getAiSummary());
            assertEquals(ComplaintPriority.HIGH, first.getAiSuggestedPriority());
            assertEquals("UTILITIES", first.getAiSuggestedCategoryCode());

            // Traditional complaint with NULL clientRequestId still works multiple times
            complaintService.createComplaint(req);
            complaintService.createComplaint(req);
            assertEquals(countBefore + 3, complaintRepository.count());
        } finally {
            SecurityContextHolder.clearContext();
        }
    }
}
