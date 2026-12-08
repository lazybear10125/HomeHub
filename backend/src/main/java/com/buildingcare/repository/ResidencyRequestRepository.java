package com.buildingcare.repository;

import com.buildingcare.entity.ResidencyRequest;
import com.buildingcare.entity.enums.ResidencyRequestStatus;
import com.buildingcare.entity.enums.ResidencyRequestType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ResidencyRequestRepository extends JpaRepository<ResidencyRequest, Long> {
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

    boolean existsByApartmentIdAndStatus(Long apartmentId, ResidencyRequestStatus status);

    boolean existsByApartmentId(Long apartmentId);

    @Query(value = """
            SELECT rr FROM ResidencyRequest rr
            JOIN FETCH rr.resident r
            JOIN FETCH rr.apartment a
            JOIN FETCH a.building b
            JOIN FETCH a.floor f
            LEFT JOIN FETCH rr.createdBy
            LEFT JOIN FETCH rr.reviewedBy
            WHERE (:keyword IS NULL OR LOWER(r.fullName) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(COALESCE(r.email, '')) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(r.phone) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(a.apartmentCode) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(a.apartmentNumber) LIKE LOWER(CONCAT('%', :keyword, '%')))
              AND (:requestType IS NULL OR rr.requestType = :requestType)
              AND (:status IS NULL OR rr.status = :status)
            """,
            countQuery = """
            SELECT COUNT(rr) FROM ResidencyRequest rr
            JOIN rr.resident r
            JOIN rr.apartment a
            WHERE (:keyword IS NULL OR LOWER(r.fullName) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(COALESCE(r.email, '')) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(r.phone) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(a.apartmentCode) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(a.apartmentNumber) LIKE LOWER(CONCAT('%', :keyword, '%')))
              AND (:requestType IS NULL OR rr.requestType = :requestType)
              AND (:status IS NULL OR rr.status = :status)
            """)
    Page<ResidencyRequest> searchRequests(@Param("keyword") String keyword,
                                          @Param("requestType") ResidencyRequestType requestType,
                                          @Param("status") ResidencyRequestStatus status,
                                          Pageable pageable);
}
