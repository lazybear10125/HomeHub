package com.buildingcare.repository;

import com.buildingcare.entity.ResidentInvitation;
import com.buildingcare.entity.enums.InvitationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

public interface ResidentInvitationRepository extends JpaRepository<ResidentInvitation, Long> {
    @Query("""
            SELECT ri FROM ResidentInvitation ri
            JOIN FETCH ri.apartment a
            JOIN FETCH a.floor
            JOIN FETCH ri.invitedByUser
            LEFT JOIN FETCH ri.inviteeResident
            WHERE ri.id = :id
            """)
    Optional<ResidentInvitation> findByIdWithDetails(@Param("id") Long id);

    default List<ResidentInvitation> findMyInvitations(Long userId,
                                                       Long residentId,
                                                       String email,
                                                       String phone) {
        boolean hasEmail = email != null && !email.isBlank();
        String normalizedEmail = hasEmail ? email.trim().toLowerCase(Locale.ROOT) : "";
        boolean hasPhone = phone != null && !phone.isBlank();
        String normalizedPhone = hasPhone ? phone.trim() : "";
        return findMyInvitationsNormalized(userId, residentId, hasEmail, normalizedEmail, hasPhone, normalizedPhone);
    }

    @Query("""
            SELECT ri FROM ResidentInvitation ri
            JOIN FETCH ri.apartment a
            JOIN FETCH a.floor
            JOIN FETCH ri.invitedByUser
            LEFT JOIN FETCH ri.inviteeResident
            WHERE ri.invitedByUser.id = :userId
               OR (ri.inviteeResident IS NOT NULL AND ri.inviteeResident.id = :residentId)
               OR (:hasEmail = true AND LOWER(ri.inviteeEmail) = :normalizedEmail)
               OR (:hasPhone = true AND ri.inviteePhone = :normalizedPhone)
            ORDER BY ri.createdAt DESC
            """)
    List<ResidentInvitation> findMyInvitationsNormalized(@Param("userId") Long userId,
                                                         @Param("residentId") Long residentId,
                                                         @Param("hasEmail") boolean hasEmail,
                                                         @Param("normalizedEmail") String normalizedEmail,
                                                         @Param("hasPhone") boolean hasPhone,
                                                         @Param("normalizedPhone") String normalizedPhone);

    default List<ResidentInvitation> findPendingMatchingInvitee(InvitationStatus status,
                                                                String email,
                                                                String phone) {
        boolean hasEmail = email != null && !email.isBlank();
        String normalizedEmail = hasEmail ? email.trim().toLowerCase(Locale.ROOT) : "";
        boolean hasPhone = phone != null && !phone.isBlank();
        String normalizedPhone = hasPhone ? phone.trim() : "";
        return findPendingMatchingInviteeNormalized(status, hasEmail, normalizedEmail, hasPhone, normalizedPhone);
    }

    @Query("""
            SELECT ri FROM ResidentInvitation ri
            WHERE ri.status = :status
              AND ((:hasEmail = true AND LOWER(ri.inviteeEmail) = :normalizedEmail)
                   OR (:hasPhone = true AND ri.inviteePhone = :normalizedPhone))
            """)
    List<ResidentInvitation> findPendingMatchingInviteeNormalized(@Param("status") InvitationStatus status,
                                                                  @Param("hasEmail") boolean hasEmail,
                                                                  @Param("normalizedEmail") String normalizedEmail,
                                                                  @Param("hasPhone") boolean hasPhone,
                                                                  @Param("normalizedPhone") String normalizedPhone);

    boolean existsByApartmentIdAndInviteePhoneAndStatus(Long apartmentId, String inviteePhone, InvitationStatus status);

    boolean existsByApartmentIdAndInviteePhone(Long apartmentId, String inviteePhone);

    default List<ResidentInvitation> findPendingForResident(Long residentId, String email, String phone) {
        boolean hasEmail = email != null && !email.isBlank();
        String normalizedEmail = hasEmail ? email.trim().toLowerCase(Locale.ROOT) : "";
        boolean hasPhone = phone != null && !phone.isBlank();
        String normalizedPhone = hasPhone ? phone.trim() : "";
        return findPendingForResidentNormalized(residentId, InvitationStatus.PENDING, hasEmail, normalizedEmail, hasPhone, normalizedPhone);
    }

    @Query("""
            SELECT ri FROM ResidentInvitation ri
            WHERE ri.status = :status
              AND ((ri.inviteeResident IS NOT NULL AND ri.inviteeResident.id = :residentId)
                   OR (:hasEmail = true AND LOWER(ri.inviteeEmail) = :normalizedEmail)
                   OR (:hasPhone = true AND ri.inviteePhone = :normalizedPhone))
            """)
    List<ResidentInvitation> findPendingForResidentNormalized(@Param("residentId") Long residentId,
                                                              @Param("status") InvitationStatus status,
                                                              @Param("hasEmail") boolean hasEmail,
                                                              @Param("normalizedEmail") String normalizedEmail,
                                                              @Param("hasPhone") boolean hasPhone,
                                                              @Param("normalizedPhone") String normalizedPhone);
}
