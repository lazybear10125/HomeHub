package com.buildingcare;

import com.buildingcare.entity.enums.AnnouncementType;
import com.buildingcare.entity.enums.ApartmentStatus;
import com.buildingcare.entity.enums.ComplaintPriority;
import com.buildingcare.entity.enums.ComplaintStatus;
import com.buildingcare.entity.enums.InvitationStatus;
import com.buildingcare.entity.enums.InvoiceStatus;
import com.buildingcare.entity.enums.PaymentMethod;
import com.buildingcare.entity.enums.PaymentStatus;
import com.buildingcare.entity.enums.ResidencyRequestStatus;
import com.buildingcare.entity.enums.ResidencyRequestType;
import com.buildingcare.entity.enums.RoleCode;
import com.buildingcare.entity.enums.UserStatus;
import com.buildingcare.entity.enums.VehicleStatus;
import com.buildingcare.entity.enums.VehicleType;
import com.buildingcare.repository.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:pg_compat;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.PostgreSQLDialect"
})
class PostgresQueryCompatibilityTest {

    @Autowired private UserRepository userRepository;
    @Autowired private ResidentRepository residentRepository;
    @Autowired private ApartmentRepository apartmentRepository;
    @Autowired private VehicleRepository vehicleRepository;
    @Autowired private ComplaintRepository complaintRepository;
    @Autowired private PaymentRepository paymentRepository;
    @Autowired private InvoiceRepository invoiceRepository;
    @Autowired private AnnouncementRepository announcementRepository;
    @Autowired private ResidencyRequestRepository residencyRequestRepository;
    @Autowired private ActivityLogRepository activityLogRepository;
    @Autowired private ResidentInvitationRepository residentInvitationRepository;

    @Test
    void verifyAllSearchAndLookupQueriesAvoidUntypedLowerParametersUnderPostgresDialect() {
        var page = PageRequest.of(0, 10);

        assertTrue(userRepository.findByUsernameWithRoles(null).isEmpty());
        assertTrue(userRepository.findByEmailWithRoles(null).isEmpty());
        userRepository.findByUsernameWithRoles("Admin");
        userRepository.findByEmailWithRoles("ADMIN@buildingcare.vn");

        for (String kw : new String[]{null, "   ", "A01"}) {
            userRepository.searchUsers(kw, (UserStatus) null, (RoleCode) null, page);
            residentRepository.searchResidents(kw, null, page);
            apartmentRepository.searchApartments(kw, null, null, null, (ApartmentStatus) null, page);
            vehicleRepository.searchVehicles(kw, null, (VehicleType) null, (VehicleStatus) null, page);
            complaintRepository.searchComplaints(kw, (ComplaintStatus) null, (ComplaintPriority) null, null, null, null, page);
            paymentRepository.searchPayments(kw, (PaymentStatus) null, (PaymentMethod) null, null, page);
            invoiceRepository.searchInvoices(kw, null, null, null, (InvoiceStatus) null, page);
            announcementRepository.searchAnnouncements(kw, (AnnouncementType) null, page);
            residencyRequestRepository.searchRequests(kw, (ResidencyRequestType) null, (ResidencyRequestStatus) null, page);
            activityLogRepository.searchLogs(kw, null, page);
        }

        residentInvitationRepository.findMyInvitations(1L, -1L, null, null);
        residentInvitationRepository.findMyInvitations(1L, -1L, "Test@BuildingCare.vn", "0901000001");
        residentInvitationRepository.findPendingMatchingInvitee(InvitationStatus.PENDING, null, null);
        residentInvitationRepository.findPendingMatchingInvitee(InvitationStatus.PENDING, "Test@BuildingCare.vn", "0901000001");
    }
}
