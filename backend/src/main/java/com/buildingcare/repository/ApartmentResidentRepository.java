package com.buildingcare.repository;

import com.buildingcare.entity.ApartmentResident;
import com.buildingcare.entity.enums.RelationshipType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface ApartmentResidentRepository extends JpaRepository<ApartmentResident, Long> {
    @Query("SELECT ar FROM ApartmentResident ar JOIN FETCH ar.resident r JOIN FETCH ar.apartment a WHERE ar.apartment.id = :apartmentId ORDER BY ar.active DESC, ar.startDate DESC")
    List<ApartmentResident> findHistoryByApartmentId(@Param("apartmentId") Long apartmentId);

    @Query("SELECT ar FROM ApartmentResident ar JOIN FETCH ar.apartment a JOIN FETCH a.floor WHERE ar.resident.id = :residentId ORDER BY ar.active DESC, ar.startDate DESC")
    List<ApartmentResident> findHistoryByResidentId(@Param("residentId") Long residentId);

    List<ApartmentResident> findByApartmentIdAndActiveTrue(Long apartmentId);

    List<ApartmentResident> findByResidentIdAndActiveTrue(Long residentId);

    Optional<ApartmentResident> findByApartmentIdAndResidentIdAndActiveTrue(Long apartmentId, Long residentId);

    boolean existsByApartmentIdAndResidentIdAndActiveTrue(Long apartmentId, Long residentId);

    boolean existsByResidentIdAndActiveTrue(Long residentId);

    long countByResidentIdAndActiveTrue(Long residentId);

    boolean existsByApartmentIdAndActiveTrue(Long apartmentId);

    boolean existsByApartmentId(Long apartmentId);

    @Query("SELECT ar FROM ApartmentResident ar JOIN FETCH ar.resident r WHERE ar.apartment.id = :apartmentId AND ar.active = true AND r.user IS NOT NULL")
    List<ApartmentResident> findActiveWithUserByApartmentId(@Param("apartmentId") Long apartmentId);

    @Query("SELECT ar FROM ApartmentResident ar JOIN FETCH ar.apartment a JOIN FETCH ar.resident r WHERE ar.active = true AND ar.relationshipType = :type AND ar.endDate IS NOT NULL AND ar.endDate < :today")
    List<ApartmentResident> findExpiredActiveTenancies(@Param("type") RelationshipType type, @Param("today") LocalDate today);
}
