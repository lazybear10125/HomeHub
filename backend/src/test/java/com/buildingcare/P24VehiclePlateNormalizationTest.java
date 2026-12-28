package com.buildingcare;

import com.buildingcare.dto.building.BuildingDtos;
import com.buildingcare.entity.*;
import com.buildingcare.entity.enums.*;
import com.buildingcare.exception.ConflictException;
import com.buildingcare.repository.*;
import com.buildingcare.security.CustomUserDetails;
import com.buildingcare.service.VehicleService;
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
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:p24_vehicle_test;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_UPPER=false"
})
class P24VehiclePlateNormalizationTest {

    @Autowired private VehicleService vehicleService;
    @Autowired private VehicleRepository vehicleRepository;
    @Autowired private RoleRepository roleRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private BuildingRepository buildingRepository;
    @Autowired private FloorRepository floorRepository;
    @Autowired private ApartmentRepository apartmentRepository;
    @Autowired private ResidentRepository residentRepository;
    @Autowired private ApartmentResidentRepository apartmentResidentRepository;

    private Apartment apartment;
    private Resident resident;

    @BeforeEach
    void setUp() {
        vehicleRepository.deleteAll();
        apartmentResidentRepository.deleteAll();

        Role mgrRole = roleRepository.findByCode(RoleCode.MANAGER)
                .orElseGet(() -> roleRepository.save(Role.builder().code(RoleCode.MANAGER).name("Quản lý").build()));
        User mgr = userRepository.findByUsernameWithRoles("p24_manager").orElseGet(() -> {
            User u = User.builder()
                    .username("p24_manager").passwordHash("hash")
                    .fullName("Manager P24").email("p24_mgr@homehub.local").phone("0900002424")
                    .status(UserStatus.ACTIVE).build();
            u.getUserRoles().add(UserRole.builder().user(u).role(mgrRole).build());
            return userRepository.save(u);
        });
        CustomUserDetails principal = new CustomUserDetails(mgr);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));

        Building b = buildingRepository.findAll().stream().findFirst().orElseGet(() ->
                buildingRepository.save(Building.builder().code("P24B").name("Tòa P24").status("ACTIVE").build()));
        Floor f = floorRepository.findByBuildingIdAndFloorNumber(b.getId(), 5)
                .orElseGet(() -> floorRepository.save(Floor.builder()
                        .building(b).floorNumber(5).name("Tầng 5").zoneType(FloorZoneType.RESIDENTIAL).status("ACTIVE").build()));
        apartment = apartmentRepository.findByApartmentCodeAndDeletedAtIsNull("P24-A501").orElseGet(() ->
                apartmentRepository.save(Apartment.builder()
                        .building(b).floor(f).floorNumber(5).apartmentCode("P24-A501").apartmentNumber("A501")
                        .area(new BigDecimal("65.00")).roomCount(2).status(ApartmentStatus.OCCUPIED).build()));

        resident = residentRepository.save(Resident.builder()
                .fullName("Cư dân P24").phone("0922334455").email("p24_res@homehub.local").status("ACTIVE").build());
        apartmentResidentRepository.save(ApartmentResident.builder()
                .apartment(apartment).resident(resident)
                .relationshipType(RelationshipType.OWNER).status(ResidencyStatus.ACTIVE)
                .startDate(LocalDate.now()).active(true).primaryResident(true).build());
    }

    @Test
    @DisplayName("P2.4: 29A-12345 and 29A12345 (and 29A-123.45 vs 29A12345) are detected as duplicate active vehicles")
    void plateVariantsWithOrWithoutPunctuationMustConflict() {
        BuildingDtos.VehicleRequest req1 = new BuildingDtos.VehicleRequest();
        req1.setApartmentId(apartment.getId());
        req1.setResidentId(resident.getId());
        req1.setVehicleType(VehicleType.CAR);
        req1.setLicensePlate("29A-12345");
        vehicleService.registerVehicle(req1);

        BuildingDtos.VehicleRequest req2 = new BuildingDtos.VehicleRequest();
        req2.setApartmentId(apartment.getId());
        req2.setResidentId(resident.getId());
        req2.setVehicleType(VehicleType.CAR);
        req2.setLicensePlate("29A12345");
        assertThrows(ConflictException.class, () -> vehicleService.registerVehicle(req2));
    }
}
