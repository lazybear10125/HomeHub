package com.buildingcare.repository;

import com.buildingcare.entity.Vehicle;
import com.buildingcare.entity.enums.VehicleStatus;
import com.buildingcare.entity.enums.VehicleType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Locale;

public interface VehicleRepository extends JpaRepository<Vehicle, Long> {
    boolean existsByLicensePlateIgnoreCaseAndStatus(String licensePlate, VehicleStatus status);

    boolean existsByLicensePlateIgnoreCaseAndStatusAndIdNot(String licensePlate, VehicleStatus status, Long id);

    @Query("""
            SELECT COUNT(v) > 0 FROM Vehicle v
            WHERE v.status = com.buildingcare.entity.enums.VehicleStatus.ACTIVE
              AND REPLACE(REPLACE(REPLACE(UPPER(v.licensePlate), '-', ''), '.', ''), ' ', '') = :canonicalPlate
            """)
    boolean existsActiveByCanonicalPlate(@Param("canonicalPlate") String canonicalPlate);

    @Query("""
            SELECT COUNT(v) > 0 FROM Vehicle v
            WHERE v.status = com.buildingcare.entity.enums.VehicleStatus.ACTIVE
              AND v.id <> :id
              AND REPLACE(REPLACE(REPLACE(UPPER(v.licensePlate), '-', ''), '.', ''), ' ', '') = :canonicalPlate
            """)
    boolean existsActiveByCanonicalPlateAndIdNot(@Param("canonicalPlate") String canonicalPlate, @Param("id") Long id);

    List<Vehicle> findByApartmentIdAndStatus(Long apartmentId, VehicleStatus status);

    List<Vehicle> findByApartmentIdAndResidentIdAndStatus(Long apartmentId, Long residentId, VehicleStatus status);

    List<Vehicle> findByResidentIdAndStatus(Long residentId, VehicleStatus status);

    long countByApartmentIdAndVehicleTypeAndStatus(Long apartmentId, VehicleType vehicleType, VehicleStatus status);

    default Page<Vehicle> searchVehicles(String keyword,
                                         Long apartmentId,
                                         VehicleType vehicleType,
                                         VehicleStatus status,
                                         Pageable pageable) {
        boolean hasKeyword = keyword != null && !keyword.isBlank();
        String pattern = hasKeyword ? "%" + keyword.trim().toLowerCase(Locale.ROOT) + "%" : "%";
        return searchVehiclesByPattern(hasKeyword, pattern, apartmentId, vehicleType, status, pageable);
    }

    @Query(value = """
            SELECT v FROM Vehicle v JOIN FETCH v.apartment a JOIN FETCH v.resident r
            WHERE (:hasKeyword = false OR LOWER(v.licensePlate) LIKE :pattern
                   OR LOWER(COALESCE(v.brand, '')) LIKE :pattern
                   OR LOWER(a.apartmentCode) LIKE :pattern
                   OR LOWER(r.fullName) LIKE :pattern)
              AND (:apartmentId IS NULL OR a.id = :apartmentId)
              AND (:vehicleType IS NULL OR v.vehicleType = :vehicleType)
              AND (:status IS NULL OR v.status = :status)
            """,
            countQuery = """
            SELECT COUNT(v) FROM Vehicle v JOIN v.apartment a JOIN v.resident r
            WHERE (:hasKeyword = false OR LOWER(v.licensePlate) LIKE :pattern
                   OR LOWER(COALESCE(v.brand, '')) LIKE :pattern
                   OR LOWER(a.apartmentCode) LIKE :pattern
                   OR LOWER(r.fullName) LIKE :pattern)
              AND (:apartmentId IS NULL OR a.id = :apartmentId)
              AND (:vehicleType IS NULL OR v.vehicleType = :vehicleType)
              AND (:status IS NULL OR v.status = :status)
            """)
    Page<Vehicle> searchVehiclesByPattern(@Param("hasKeyword") boolean hasKeyword,
                                          @Param("pattern") String pattern,
                                          @Param("apartmentId") Long apartmentId,
                                          @Param("vehicleType") VehicleType vehicleType,
                                          @Param("status") VehicleStatus status,
                                          Pageable pageable);

    boolean existsByApartmentId(Long apartmentId);

    @Query("SELECT v FROM Vehicle v JOIN FETCH v.apartment a JOIN FETCH v.resident r WHERE v.apartment.id IN :apartmentIds ORDER BY v.createdAt DESC")
    List<Vehicle> findByApartmentIds(@Param("apartmentIds") List<Long> apartmentIds);
}
