package com.buildingcare.repository;

import com.buildingcare.entity.ResidentInvitation;
import com.buildingcare.entity.enums.InvitationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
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

    @Query("""
            SELECT ri FROM ResidentInvitation ri
            JOIN FETCH ri.apartment a
            JOIN FETCH a.floor
            JOIN FETCH ri.invitedByUser
            LEFT JOIN FETCH ri.inviteeResident
            WHERE ri.invitedByUser.id = :userId
               OR (ri.inviteeResident IS NOT NULL AND ri.inviteeResident.id = :residentId)
               OR (:email IS NOT NULL AND LOWER(ri.inviteeEmail) = LOWER(:email))
               OR (:phone IS NOT NULL AND ri.inviteePhone = :phone)
            ORDER BY ri.createdAt DESC
            """)
    List<ResidentInvitation> findMyInvitations(@Param("userId") Long userId,
                                               @Param("residentId") Long residentId,
                                               @Param("email") String email,
                                               @Param("phone") String phone);

    @Query("""
            SELECT ri FROM ResidentInvitation ri
            WHERE ri.status = :status
              AND ((:email IS NOT NULL AND LOWER(ri.inviteeEmail) = LOWER(:email))
                   OR (:phone IS NOT NULL AND ri.inviteePhone = :phone))
            """)
    List<ResidentInvitation> findPendingMatchingInvitee(@Param("status") InvitationStatus status,
                                                        @Param("email") String email,
                                                        @Param("phone") String phone);

    boolean existsByApartmentIdAndInviteePhoneAndStatus(Long apartmentId, String inviteePhone, InvitationStatus status);

    boolean existsByApartmentIdAndInviteePhone(Long apartmentId, String inviteePhone);
}
