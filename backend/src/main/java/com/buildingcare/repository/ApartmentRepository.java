package com.buildingcare.repository;

import com.buildingcare.entity.Apartment;
import com.buildingcare.entity.enums.ApartmentStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

public interface ApartmentRepository extends JpaRepository<Apartment, Long> {
    Optional<Apartment> findByIdAndDeletedAtIsNull(Long id);
    boolean existsByApartmentCode(String apartmentCode);
    boolean existsByApartmentCodeAndDeletedAtIsNull(String apartmentCode);
    boolean existsByApartmentCodeAndIdNotAndDeletedAtIsNull(String apartmentCode, Long id);
    boolean existsByBuildingIdAndFloorNumberAndApartmentNumber(Long buildingId, Integer floorNumber, String apartmentNumber);
    boolean existsByBuildingIdAndFloorNumberAndApartmentNumberAndDeletedAtIsNull(Long buildingId, Integer floorNumber, String apartmentNumber);
    boolean existsByBuildingIdAndFloorNumberAndApartmentNumberAndIdNot(Long buildingId, Integer floorNumber, String apartmentNumber, Long id);
    boolean existsByBuildingIdAndFloorNumberAndApartmentNumberAndIdNotAndDeletedAtIsNull(Long buildingId, Integer floorNumber, String apartmentNumber, Long id);
    Optional<Apartment> findByApartmentCodeAndDeletedAtIsNull(String apartmentCode);
    Optional<Apartment> findByBuildingIdAndFloorNumberAndApartmentNumberAndDeletedAtIsNull(Long buildingId, Integer floorNumber, String apartmentNumber);
    List<Apartment> findByFloorIdAndDeletedAtIsNullOrderByApartmentCodeAsc(Long floorId);
    List<Apartment> findByStatusAndDeletedAtIsNull(ApartmentStatus status);
    long countByDeletedAtIsNull();
    long countByStatusAndDeletedAtIsNull(ApartmentStatus status);
    long countByFloorIdAndDeletedAtIsNull(Long floorId);

    @Query("SELECT COUNT(a) FROM Apartment a JOIN a.floor f WHERE a.deletedAt IS NULL AND f.zoneType = com.buildingcare.entity.enums.FloorZoneType.RESIDENTIAL")
    long countResidentialApartments();

    @Query("SELECT COUNT(a) FROM Apartment a JOIN a.floor f WHERE a.deletedAt IS NULL AND f.zoneType = com.buildingcare.entity.enums.FloorZoneType.RESIDENTIAL AND a.status = :status")
    long countResidentialApartmentsByStatus(@Param("status") ApartmentStatus status);

    default Page<Apartment> searchApartments(String keyword,
                                             Long buildingId,
                                             Long floorId,
                                             Integer floorNumber,
                                             ApartmentStatus status,
                                             Pageable pageable) {
        boolean hasKeyword = keyword != null && !keyword.isBlank();
        String pattern = hasKeyword ? "%" + keyword.trim().toLowerCase(Locale.ROOT) + "%" : "%";
        return searchApartmentsByPattern(hasKeyword, pattern, buildingId, floorId, floorNumber, status, pageable);
    }

    @Query(value = """
            SELECT a FROM Apartment a JOIN FETCH a.building b JOIN FETCH a.floor f
            WHERE a.deletedAt IS NULL
              AND f.zoneType = com.buildingcare.entity.enums.FloorZoneType.RESIDENTIAL
              AND (:hasKeyword = false OR LOWER(a.apartmentCode) LIKE :pattern
                   OR LOWER(a.apartmentNumber) LIKE :pattern
                   OR LOWER(b.code) LIKE :pattern
                   OR LOWER(b.name) LIKE :pattern
                   OR LOWER(COALESCE(a.note, '')) LIKE :pattern)
              AND (:buildingId IS NULL OR b.id = :buildingId)
              AND (:floorId IS NULL OR f.id = :floorId)
              AND (:floorNumber IS NULL OR a.floorNumber = :floorNumber)
              AND (:status IS NULL OR a.status = :status)
            """,
            countQuery = """
            SELECT COUNT(a) FROM Apartment a JOIN a.building b JOIN a.floor f
            WHERE a.deletedAt IS NULL
              AND f.zoneType = com.buildingcare.entity.enums.FloorZoneType.RESIDENTIAL
              AND (:hasKeyword = false OR LOWER(a.apartmentCode) LIKE :pattern
                   OR LOWER(a.apartmentNumber) LIKE :pattern
                   OR LOWER(b.code) LIKE :pattern
                   OR LOWER(b.name) LIKE :pattern
                   OR LOWER(COALESCE(a.note, '')) LIKE :pattern)
              AND (:buildingId IS NULL OR b.id = :buildingId)
              AND (:floorId IS NULL OR a.floor.id = :floorId)
              AND (:floorNumber IS NULL OR a.floorNumber = :floorNumber)
              AND (:status IS NULL OR a.status = :status)
            """)
    Page<Apartment> searchApartmentsByPattern(@Param("hasKeyword") boolean hasKeyword,
                                              @Param("pattern") String pattern,
                                              @Param("buildingId") Long buildingId,
                                              @Param("floorId") Long floorId,
                                              @Param("floorNumber") Integer floorNumber,
                                              @Param("status") ApartmentStatus status,
                                              Pageable pageable);
}
