package com.buildingcare.repository;

import com.buildingcare.entity.Resident;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ResidentRepository extends JpaRepository<Resident, Long> {
    Optional<Resident> findByIdAndDeletedAtIsNull(Long id);
    Optional<Resident> findByUserIdAndDeletedAtIsNull(Long userId);
    Optional<Resident> findFirstByPhoneAndUserIsNullAndDeletedAtIsNull(String phone);
    Optional<Resident> findFirstByEmailIgnoreCaseAndUserIsNullAndDeletedAtIsNull(String email);
    Optional<Resident> findFirstByPhoneAndDeletedAtIsNull(String phone);
    Optional<Resident> findFirstByEmailIgnoreCaseAndDeletedAtIsNull(String email);
    Optional<Resident> findFirstByIdCardNumberAndDeletedAtIsNull(String idCardNumber);
    boolean existsByIdCardNumberAndDeletedAtIsNull(String idCardNumber);
    long countByDeletedAtIsNull();

    @Query("""
            SELECT r FROM Resident r
            WHERE r.deletedAt IS NULL
              AND (:keyword IS NULL OR LOWER(r.fullName) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(r.idCardNumber) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(r.phone) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(COALESCE(r.email, '')) LIKE LOWER(CONCAT('%', :keyword, '%')))
              AND (:status IS NULL OR r.status = :status)
            """)
    Page<Resident> searchResidents(@Param("keyword") String keyword,
                                   @Param("status") String status,
                                   Pageable pageable);
}
