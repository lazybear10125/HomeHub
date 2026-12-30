package com.buildingcare.repository;

import com.buildingcare.entity.ApartmentContract;
import com.buildingcare.entity.enums.ContractStatus;
import com.buildingcare.entity.enums.ContractType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

public interface ApartmentContractRepository extends JpaRepository<ApartmentContract, Long> {
    boolean existsByContractCodeIgnoreCaseAndDeletedAtIsNull(String contractCode);

    Optional<ApartmentContract> findByIdAndDeletedAtIsNull(Long id);

    @Query("""
            SELECT c FROM ApartmentContract c
            JOIN FETCH c.apartment a
            LEFT JOIN FETCH c.signerResident sr
            LEFT JOIN FETCH c.createdBy cb
            LEFT JOIN FETCH c.verifiedBy vb
            WHERE c.id = :id AND c.deletedAt IS NULL
            """)
    Optional<ApartmentContract> findDetailById(@Param("id") Long id);

    default Page<ApartmentContract> searchContracts(String keyword,
                                                    Long apartmentId,
                                                    ContractType contractType,
                                                    ContractStatus status,
                                                    LocalDate startFrom,
                                                    LocalDate startTo,
                                                    Pageable pageable) {
        boolean hasKeyword = keyword != null && !keyword.isBlank();
        String pattern = hasKeyword ? "%" + keyword.trim().toLowerCase(Locale.ROOT) + "%" : "%";
        return searchContractsByPattern(hasKeyword, pattern, apartmentId, contractType, status, startFrom, startTo, pageable);
    }

    @Query(value = """
            SELECT c FROM ApartmentContract c
            JOIN FETCH c.apartment a
            LEFT JOIN FETCH c.signerResident sr
            LEFT JOIN FETCH c.verifiedBy vb
            WHERE c.deletedAt IS NULL
              AND (:hasKeyword = false OR LOWER(c.contractCode) LIKE :pattern
                   OR LOWER(a.apartmentCode) LIKE :pattern
                   OR LOWER(c.signerName) LIKE :pattern)
              AND (:apartmentId IS NULL OR a.id = :apartmentId)
              AND (:contractType IS NULL OR c.contractType = :contractType)
              AND (:status IS NULL OR c.status = :status)
              AND (:startFrom IS NULL OR c.startDate >= :startFrom)
              AND (:startTo IS NULL OR c.startDate <= :startTo)
            """,
            countQuery = """
            SELECT COUNT(c) FROM ApartmentContract c
            JOIN c.apartment a
            WHERE c.deletedAt IS NULL
              AND (:hasKeyword = false OR LOWER(c.contractCode) LIKE :pattern
                   OR LOWER(a.apartmentCode) LIKE :pattern
                   OR LOWER(c.signerName) LIKE :pattern)
              AND (:apartmentId IS NULL OR a.id = :apartmentId)
              AND (:contractType IS NULL OR c.contractType = :contractType)
              AND (:status IS NULL OR c.status = :status)
              AND (:startFrom IS NULL OR c.startDate >= :startFrom)
              AND (:startTo IS NULL OR c.startDate <= :startTo)
            """)
    Page<ApartmentContract> searchContractsByPattern(@Param("hasKeyword") boolean hasKeyword,
                                                     @Param("pattern") String pattern,
                                                     @Param("apartmentId") Long apartmentId,
                                                     @Param("contractType") ContractType contractType,
                                                     @Param("status") ContractStatus status,
                                                     @Param("startFrom") LocalDate startFrom,
                                                     @Param("startTo") LocalDate startTo,
                                                     Pageable pageable);

    @Query("""
            SELECT c FROM ApartmentContract c
            JOIN FETCH c.apartment a
            LEFT JOIN FETCH c.verifiedBy vb
            WHERE c.deletedAt IS NULL
              AND ((c.signerResident IS NOT NULL AND c.signerResident.id = :residentId)
                   OR a.id IN :ownedApartmentIds)
            ORDER BY c.createdAt DESC
            """)
    List<ApartmentContract> findVisibleForResident(@Param("residentId") Long residentId,
                                                   @Param("ownedApartmentIds") List<Long> ownedApartmentIds);

    @Query("""
            SELECT c FROM ApartmentContract c
            JOIN FETCH c.apartment a
            LEFT JOIN FETCH c.signerResident sr
            LEFT JOIN FETCH sr.user u
            WHERE c.deletedAt IS NULL
              AND c.status = 'ACTIVE'
              AND c.endDate IS NOT NULL
              AND c.endDate < :today
            """)
    List<ApartmentContract> findExpiredActiveContracts(@Param("today") LocalDate today);

    @Query("""
            SELECT c FROM ApartmentContract c
            JOIN FETCH c.apartment a
            LEFT JOIN FETCH c.signerResident sr
            LEFT JOIN FETCH sr.user u
            WHERE c.deletedAt IS NULL
              AND c.status = 'ACTIVE'
              AND c.endDate IS NOT NULL
              AND c.endDate >= :today
              AND c.endDate <= :deadline
            """)
    List<ApartmentContract> findExpiringActiveContracts(@Param("today") LocalDate today,
                                                        @Param("deadline") LocalDate deadline);

    @Query("SELECT COUNT(c) FROM ApartmentContract c WHERE c.deletedAt IS NULL AND c.status = :status")
    long countByStatusAndDeletedAtIsNull(@Param("status") ContractStatus status);

    List<ApartmentContract> findByDeletedAtIsNullOrderByUpdatedAtDesc();

    boolean existsBySignerResidentIdAndStatusAndDeletedAtIsNull(Long signerResidentId, ContractStatus status);

    long countBySignerResidentIdAndStatusAndDeletedAtIsNull(Long signerResidentId, ContractStatus status);
}
