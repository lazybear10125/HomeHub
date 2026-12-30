package com.buildingcare.repository;

import com.buildingcare.entity.Resident;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Locale;
import java.util.Optional;

public interface ResidentRepository extends JpaRepository<Resident, Long> {
    Optional<Resident> findByIdAndDeletedAtIsNull(Long id);
    Optional<Resident> findByUserIdAndDeletedAtIsNull(Long userId);
    Optional<Resident> findFirstByPhoneAndUserIsNullAndDeletedAtIsNull(String phone);
    Optional<Resident> findFirstByEmailIgnoreCaseAndUserIsNullAndDeletedAtIsNull(String email);
    Optional<Resident> findFirstByPhoneAndDeletedAtIsNull(String phone);
    Optional<Resident> findFirstByEmailIgnoreCaseAndDeletedAtIsNull(String email);
    Optional<Resident> findFirstByIdCardNumberAndDeletedAtIsNull(String idCardNumber);
    boolean existsByPhoneAndDeletedAtIsNull(String phone);
    boolean existsByIdCardNumberAndDeletedAtIsNull(String idCardNumber);
    boolean existsByIdCardNumberAndDeletedAtIsNotNull(String idCardNumber);
    long countByDeletedAtIsNull();

    default Page<Resident> searchResidents(String keyword, String status, Pageable pageable) {
        boolean hasKeyword = keyword != null && !keyword.isBlank();
        String pattern = hasKeyword ? "%" + keyword.trim().toLowerCase(Locale.ROOT) + "%" : "%";
        String normalizedStatus = (status == null || status.isBlank()) ? null : status.trim();
        return searchResidentsByPattern(hasKeyword, pattern, normalizedStatus, pageable);
    }

    @Query("""
            SELECT r FROM Resident r
            WHERE r.deletedAt IS NULL
              AND (:hasKeyword = false OR LOWER(r.fullName) LIKE :pattern
                   OR LOWER(COALESCE(r.idCardNumber, '')) LIKE :pattern
                   OR LOWER(COALESCE(r.phone, '')) LIKE :pattern
                   OR LOWER(COALESCE(r.email, '')) LIKE :pattern)
              AND (:status IS NULL OR r.status = :status)
            """)
    Page<Resident> searchResidentsByPattern(@Param("hasKeyword") boolean hasKeyword,
                                            @Param("pattern") String pattern,
                                            @Param("status") String status,
                                            Pageable pageable);
}
