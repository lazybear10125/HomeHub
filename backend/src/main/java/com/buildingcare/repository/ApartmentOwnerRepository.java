package com.buildingcare.repository;

import com.buildingcare.entity.ApartmentOwner;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface ApartmentOwnerRepository extends JpaRepository<ApartmentOwner, Long> {
    @Query("SELECT ao FROM ApartmentOwner ao JOIN FETCH ao.apartment a JOIN FETCH a.floor JOIN FETCH ao.resident r WHERE ao.resident.id = :residentId ORDER BY ao.active DESC, ao.startDate DESC")
    List<ApartmentOwner> findHistoryByResidentId(@Param("residentId") Long residentId);

    @Query("SELECT ao FROM ApartmentOwner ao JOIN FETCH ao.resident r JOIN FETCH ao.apartment a WHERE ao.apartment.id = :apartmentId ORDER BY ao.active DESC, ao.startDate DESC")
    List<ApartmentOwner> findHistoryByApartmentId(@Param("apartmentId") Long apartmentId);

    List<ApartmentOwner> findByResidentIdAndActiveTrue(Long residentId);

    List<ApartmentOwner> findByApartmentIdAndActiveTrue(Long apartmentId);

    Optional<ApartmentOwner> findByApartmentIdAndResidentIdAndActiveTrue(Long apartmentId, Long residentId);

    boolean existsByApartmentIdAndResidentIdAndActiveTrue(Long apartmentId, Long residentId);

    boolean existsByResidentIdAndActiveTrue(Long residentId);

    long countByResidentIdAndActiveTrue(Long residentId);

    boolean existsByApartmentIdAndActiveTrue(Long apartmentId);

    boolean existsByApartmentId(Long apartmentId);

    @Query("SELECT COALESCE(SUM(ao.ownershipPercentage), 0) FROM ApartmentOwner ao WHERE ao.apartment.id = :apartmentId AND ao.active = true")
    BigDecimal sumActiveOwnershipPercentage(@Param("apartmentId") Long apartmentId);

    @Query("SELECT ao FROM ApartmentOwner ao JOIN FETCH ao.resident r WHERE ao.apartment.id = :apartmentId AND ao.active = true AND r.user IS NOT NULL")
    List<ApartmentOwner> findActiveWithUserByApartmentId(@Param("apartmentId") Long apartmentId);
}
