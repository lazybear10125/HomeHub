package com.buildingcare.repository;

import com.buildingcare.entity.UtilityTariff;
import com.buildingcare.entity.enums.UtilityType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface UtilityTariffRepository extends JpaRepository<UtilityTariff, Long> {

    boolean existsByCodeIgnoreCase(String code);

    boolean existsByCodeIgnoreCaseAndIdNot(String code, Long id);

    @Query("SELECT DISTINCT t FROM UtilityTariff t LEFT JOIN FETCH t.tiers ORDER BY t.utilityType ASC, t.active DESC, t.effectiveFrom DESC, t.id DESC")
    List<UtilityTariff> findAllWithTiersOrderByEffective();

    @Query("SELECT DISTINCT t FROM UtilityTariff t LEFT JOIN FETCH t.tiers WHERE t.id = :id")
    Optional<UtilityTariff> findByIdWithTiers(@Param("id") Long id);

    @Query("""
            SELECT DISTINCT t FROM UtilityTariff t
            LEFT JOIN FETCH t.tiers
            WHERE t.utilityType = :utilityType
              AND t.active = true
              AND t.effectiveFrom <= :refDate
              AND (t.effectiveTo IS NULL OR t.effectiveTo >= :refDate)
            ORDER BY t.effectiveFrom DESC, t.id DESC
            """)
    List<UtilityTariff> findEffectiveTariffs(@Param("utilityType") UtilityType utilityType,
                                             @Param("refDate") LocalDate refDate);
}
