package com.buildingcare.repository;

import com.buildingcare.entity.ResidencyRequest;
import com.buildingcare.entity.enums.ResidencyRequestStatus;
import com.buildingcare.entity.enums.ResidencyRequestType;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

public interface ResidencyRequestRepository extends JpaRepository<ResidencyRequest, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT rr FROM ResidencyRequest rr WHERE rr.id = :id")
    Optional<ResidencyRequest> findByIdForUpdate(@Param("id") Long id);
    @Query("""
            SELECT rr FROM ResidencyRequest rr
            JOIN FETCH rr.resident r
            JOIN FETCH rr.apartment a
            JOIN FETCH a.building
            JOIN FETCH a.floor
            LEFT JOIN FETCH rr.createdBy
            LEFT JOIN FETCH rr.reviewedBy
            WHERE rr.id = :id
            """)
    Optional<ResidencyRequest> findByIdWithDetails(@Param("id") Long id);

    @Query("""
            SELECT rr FROM ResidencyRequest rr
            JOIN FETCH rr.resident r
            JOIN FETCH rr.apartment a
            JOIN FETCH a.building
            JOIN FETCH a.floor
            LEFT JOIN FETCH rr.createdBy
            LEFT JOIN FETCH rr.reviewedBy
            WHERE rr.resident.id = :residentId
            ORDER BY rr.submittedAt DESC, rr.id DESC
            """)
    List<ResidencyRequest> findByResidentIdWithDetails(@Param("residentId") Long residentId);

    @Query("""
            SELECT rr FROM ResidencyRequest rr
            JOIN FETCH rr.resident r
            JOIN FETCH rr.apartment a
            JOIN FETCH a.building
            JOIN FETCH a.floor
            LEFT JOIN FETCH rr.createdBy
            LEFT JOIN FETCH rr.reviewedBy
            WHERE a.id = :apartmentId AND rr.status IN :statuses
            ORDER BY rr.submittedAt DESC, rr.id DESC
            """)
    List<ResidencyRequest> findByApartmentIdAndStatusInWithDetails(
            @Param("apartmentId") Long apartmentId,
            @Param("statuses") List<ResidencyRequestStatus> statuses);

    boolean existsByResidentIdAndApartmentIdAndRequestTypeAndStatus(
            Long residentId, Long apartmentId, ResidencyRequestType requestType, ResidencyRequestStatus status);

    List<ResidencyRequest> findByResidentIdAndStatusIn(Long residentId, List<ResidencyRequestStatus> statuses);

    boolean existsByApartmentIdAndStatus(Long apartmentId, ResidencyRequestStatus status);

    boolean existsByApartmentId(Long apartmentId);

    default Page<ResidencyRequest> searchRequests(String keyword,
                                                  ResidencyRequestType requestType,
                                                  ResidencyRequestStatus status,
                                                  Pageable pageable) {
        boolean hasKeyword = keyword != null && !keyword.isBlank();
        String pattern = hasKeyword ? "%" + keyword.trim().toLowerCase(Locale.ROOT) + "%" : "%";
        return searchRequestsByPattern(hasKeyword, pattern, requestType, status, pageable);
    }

    @Query(value = """
            SELECT rr FROM ResidencyRequest rr
            JOIN FETCH rr.resident r
            JOIN FETCH rr.apartment a
            JOIN FETCH a.building b
            JOIN FETCH a.floor f
            LEFT JOIN FETCH rr.createdBy
            LEFT JOIN FETCH rr.reviewedBy
            WHERE (:hasKeyword = false OR LOWER(r.fullName) LIKE :pattern
                   OR LOWER(COALESCE(r.email, '')) LIKE :pattern
                   OR LOWER(r.phone) LIKE :pattern
                   OR LOWER(a.apartmentCode) LIKE :pattern
                   OR LOWER(a.apartmentNumber) LIKE :pattern)
              AND (:requestType IS NULL OR rr.requestType = :requestType)
              AND (:status IS NULL OR rr.status = :status)
            """,
            countQuery = """
            SELECT COUNT(rr) FROM ResidencyRequest rr
            JOIN rr.resident r
            JOIN rr.apartment a
            WHERE (:hasKeyword = false OR LOWER(r.fullName) LIKE :pattern
                   OR LOWER(COALESCE(r.email, '')) LIKE :pattern
                   OR LOWER(r.phone) LIKE :pattern
                   OR LOWER(a.apartmentCode) LIKE :pattern
                   OR LOWER(a.apartmentNumber) LIKE :pattern)
              AND (:requestType IS NULL OR rr.requestType = :requestType)
              AND (:status IS NULL OR rr.status = :status)
            """)
    Page<ResidencyRequest> searchRequestsByPattern(@Param("hasKeyword") boolean hasKeyword,
                                                   @Param("pattern") String pattern,
                                                   @Param("requestType") ResidencyRequestType requestType,
                                                   @Param("status") ResidencyRequestStatus status,
                                                   Pageable pageable);
}
