package com.buildingcare.repository;

import com.buildingcare.entity.Apartment;
import com.buildingcare.entity.enums.ApartmentStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ApartmentRepository extends JpaRepository<Apartment, Long> {
    Optional<Apartment> findByIdAndDeletedAtIsNull(Long id);
    boolean existsByApartmentCodeAndDeletedAtIsNull(String apartmentCode);
    Optional<Apartment> findByApartmentCodeAndDeletedAtIsNull(String apartmentCode);
    List<Apartment> findByFloorIdAndDeletedAtIsNullOrderByApartmentCodeAsc(Long floorId);
    List<Apartment> findByStatusAndDeletedAtIsNull(ApartmentStatus status);
    long countByDeletedAtIsNull();
    long countByStatusAndDeletedAtIsNull(ApartmentStatus status);
    long countByFloorIdAndDeletedAtIsNull(Long floorId);

    @Query(value = """
            SELECT a FROM Apartment a JOIN FETCH a.floor f
            WHERE a.deletedAt IS NULL
              AND (:keyword IS NULL OR LOWER(a.apartmentCode) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(COALESCE(a.note, '')) LIKE LOWER(CONCAT('%', :keyword, '%')))
              AND (:floorId IS NULL OR f.id = :floorId)
              AND (:status IS NULL OR a.status = :status)
            """,
            countQuery = """
            SELECT COUNT(a) FROM Apartment a
            WHERE a.deletedAt IS NULL
              AND (:keyword IS NULL OR LOWER(a.apartmentCode) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(COALESCE(a.note, '')) LIKE LOWER(CONCAT('%', :keyword, '%')))
              AND (:floorId IS NULL OR a.floor.id = :floorId)
              AND (:status IS NULL OR a.status = :status)
            """)
    Page<Apartment> searchApartments(@Param("keyword") String keyword,
                                     @Param("floorId") Long floorId,
                                     @Param("status") ApartmentStatus status,
                                     Pageable pageable);
}
