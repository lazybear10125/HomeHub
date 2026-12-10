package com.buildingcare;

import com.buildingcare.entity.enums.AnnouncementType;
import com.buildingcare.entity.enums.ApartmentStatus;
import com.buildingcare.entity.enums.ComplaintPriority;
import com.buildingcare.entity.enums.ComplaintStatus;
import com.buildingcare.entity.enums.InvitationStatus;
import com.buildingcare.entity.enums.ContractStatus;
import com.buildingcare.entity.enums.ContractType;
import com.buildingcare.entity.enums.InvoiceStatus;
import com.buildingcare.entity.enums.UtilityType;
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

import java.time.LocalDate;
import java.time.LocalDateTime;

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
    @Autowired private UtilityMeterReadingRepository utilityMeterReadingRepository;
    @Autowired private BuildingAssetRepository buildingAssetRepository;
    @Autowired private MaintenanceScheduleRepository maintenanceScheduleRepository;
    @Autowired private MaintenanceLogRepository maintenanceLogRepository;
    @Autowired private BuildingDocumentRepository buildingDocumentRepository;
    @Autowired private ApartmentContractRepository contractRepository;
    @Autowired private ContractHistoryRepository contractHistoryRepository;
    @Autowired private GoogleSheetsSyncQueueRepository syncQueueRepository;
    @Autowired private UtilityTariffRepository utilityTariffRepository;
    @Autowired private UtilityBillingPeriodRepository utilityBillingPeriodRepository;
    @Autowired private ChatRoomRepository chatRoomRepository;
    @Autowired private ChatMemberRepository chatMemberRepository;
    @Autowired private ChatMessageRepository chatMessageRepository;
    @Autowired private ChatMessageReadRepository chatMessageReadRepository;
    @Autowired private ChatPinnedMessageRepository chatPinnedMessageRepository;
    @Autowired private ChatUserBlockRepository chatUserBlockRepository;
    @Autowired private NotificationRepository notificationRepository;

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
            announcementRepository.searchVisibleAnnouncements(kw, (AnnouncementType) null, java.util.List.of(), java.util.Set.of(), page);
            announcementRepository.searchVisibleAnnouncements(kw, (AnnouncementType) null, java.util.List.of(1L), java.util.Set.of("RESIDENT"), page);
            residencyRequestRepository.searchRequests(kw, (ResidencyRequestType) null, (ResidencyRequestStatus) null, page);
            activityLogRepository.searchLogs(kw, null, page);
            activityLogRepository.searchLogs(kw, null, (LocalDate) null, (LocalDate) null, page);
            activityLogRepository.searchLogs(kw, "INVOICE", LocalDate.now().minusDays(1), LocalDate.now(), page);
        }

        utilityMeterReadingRepository.findByPeriodWithApartment(2026, 4, null);
        utilityMeterReadingRepository.findByPeriodWithApartment(2026, 4, UtilityType.ELECTRICITY);
        utilityMeterReadingRepository.findByApartmentIdsOrderByPeriodDesc(java.util.List.of(1L));
        utilityMeterReadingRepository.findRecordedBefore(1L, UtilityType.ELECTRICITY, 2026, 4);
        utilityMeterReadingRepository.findTechnicianTasks(1L, null, null, null);
        utilityMeterReadingRepository.findBillableReadings(2026, 4, UtilityType.ELECTRICITY, java.util.List.of(com.buildingcare.entity.enums.UtilityReadingStatus.CONFIRMED));
        utilityMeterReadingRepository.findSincePeriod(null, 2026, 1);
        utilityTariffRepository.findAllWithTiersOrderByEffective();
        utilityTariffRepository.findEffectiveTariffs(UtilityType.ELECTRICITY, LocalDate.now());
        utilityBillingPeriodRepository.findAllWithAssigneeOrderByPeriodDesc();
        buildingAssetRepository.findAllWithBuildingOrderByCode();
        maintenanceScheduleRepository.findAllWithDetailsOrderByNextDueDate();
        maintenanceScheduleRepository.findDueSchedules(LocalDate.now().plusDays(7));
        maintenanceLogRepository.findAllWithDetailsOrderByPerformedAtDesc();
        maintenanceLogRepository.findByAssetIdOrderByPerformedAtDesc(1L);
        buildingDocumentRepository.findDocuments(true, null);
        buildingDocumentRepository.findDocuments(false, "REGULATION");
        invoiceRepository.findWithItemsByPeriod(null, null);
        invoiceRepository.findWithItemsByPeriod(2026, 4);
        contractRepository.searchContracts(null, null, (ContractType) null, (ContractStatus) null, null, null, page);
        contractRepository.searchContracts("HD", 1L, ContractType.SALE, ContractStatus.ACTIVE, LocalDate.now().minusDays(7), LocalDate.now(), page);
        contractRepository.findVisibleForResident(1L, java.util.List.of(1L));
        contractRepository.findExpiredActiveContracts(LocalDate.now());
        contractRepository.findExpiringActiveContracts(LocalDate.now(), LocalDate.now().plusDays(30));
        contractHistoryRepository.findByContractIdWithActorOrderByCreatedAtDesc(1L);
        syncQueueRepository.findReadyBatch(LocalDateTime.now(), 3, page);

        residentInvitationRepository.findMyInvitations(1L, -1L, null, null);
        residentInvitationRepository.findMyInvitations(1L, -1L, "Test@BuildingCare.vn", "0901000001");
        residentInvitationRepository.findPendingMatchingInvitee(InvitationStatus.PENDING, null, null);
        residentInvitationRepository.findPendingMatchingInvitee(InvitationStatus.PENDING, "Test@BuildingCare.vn", "0901000001");

        chatRoomRepository.findActiveRoomsForUser(1L);
        chatMemberRepository.findActiveWithUsersByRoomId(1L);
        chatMemberRepository.findBannedWithUsersByRoomId(1L);
        chatMemberRepository.countActiveMembersByRoomIds(java.util.List.of(1L));
        chatMessageRepository.findRoomMessagesBefore(1L, null, page);
        chatMessageRepository.findRoomMessagesBefore(1L, 10L, page);
        chatMessageRepository.findLatestNonDeletedMessages(1L, page);
        chatMessageRepository.findUnreadIncomingMessages(1L, 0L, 1L);
        chatMessageRepository.findLatestIncomingMessageId(1L, 1L);
        chatMessageRepository.countUnreadMessages(1L, 0L, 1L);
        chatMessageReadRepository.findReadMessageIdsByUser(1L, 1L, java.util.List.of(1L));
        chatPinnedMessageRepository.findActivePinnedByRoomId(1L);
        chatUserBlockRepository.existsBlockBetween(1L, 2L);
        chatUserBlockRepository.findByBlockerUserIdWithBlockedUser(1L);
        notificationRepository.existsByUserIdAndTypeAndReferenceTypeAndReferenceIdAndReadFalseAndCreatedAtAfter(
                1L, com.buildingcare.entity.enums.NotificationType.CHAT, "CHAT_ROOM", 1L, java.time.LocalDateTime.now().minusMinutes(1));
    }
}
