package com.buildingcare.repository;

import com.buildingcare.entity.HvacEquipment;
import com.buildingcare.entity.enums.HvacEquipmentType;
import com.buildingcare.entity.enums.HvacOperatingStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

public interface HvacEquipmentRepository extends JpaRepository<HvacEquipment, Long> {

    Optional<HvacEquipment> findByIdAndDeletedAtIsNull(Long id);

    Optional<HvacEquipment> findByEquipmentCodeIgnoreCaseAndDeletedAtIsNull(String equipmentCode);

    boolean existsByEquipmentCodeIgnoreCaseAndDeletedAtIsNull(String equipmentCode);

    boolean existsByEquipmentCodeIgnoreCaseAndIdNotAndDeletedAtIsNull(String equipmentCode, Long id);

    List<HvacEquipment> findAllByDeletedAtIsNullOrderByEquipmentCodeAsc();

    List<HvacEquipment> findByAssignedTechnicianIdAndDeletedAtIsNullOrderByEquipmentCodeAsc(Long technicianId);

    long countByDeletedAtIsNull();

    long countByOperatingStatusAndDeletedAtIsNull(HvacOperatingStatus status);

    default Page<HvacEquipment> searchEquipment(
            String keyword,
            HvacEquipmentType type,
            Integer floor,
            String zone,
            HvacOperatingStatus status,
            Long technicianId,
            Pageable pageable) {
        boolean hasKeyword = keyword != null && !keyword.isBlank();
        String kwPattern = hasKeyword ? "%" + keyword.trim().toLowerCase(Locale.ROOT) + "%" : "%";
        boolean hasZone = zone != null && !zone.isBlank();
        String zonePattern = hasZone ? "%" + zone.trim().toLowerCase(Locale.ROOT) + "%" : "%";
        return searchEquipmentByPatterns(hasKeyword, kwPattern, type, floor, hasZone, zonePattern, status, technicianId, pageable);
    }

    @Query("""
            SELECT e FROM HvacEquipment e
            WHERE e.deletedAt IS NULL
              AND (:hasKeyword = false
                   OR LOWER(e.equipmentCode) LIKE :kwPattern
                   OR LOWER(e.name) LIKE :kwPattern
                   OR LOWER(COALESCE(e.model, '')) LIKE :kwPattern)
              AND (:type IS NULL OR e.equipmentType = :type)
              AND (:floor IS NULL OR e.floor = :floor)
              AND (:hasZone = false OR LOWER(COALESCE(e.zone, '')) LIKE :zonePattern)
              AND (:status IS NULL OR e.operatingStatus = :status)
              AND (:technicianId IS NULL OR e.assignedTechnician.id = :technicianId)
            """)
    Page<HvacEquipment> searchEquipmentByPatterns(
            @Param("hasKeyword") boolean hasKeyword,
            @Param("kwPattern") String kwPattern,
            @Param("type") HvacEquipmentType type,
            @Param("floor") Integer floor,
            @Param("hasZone") boolean hasZone,
            @Param("zonePattern") String zonePattern,
            @Param("status") HvacOperatingStatus status,
            @Param("technicianId") Long technicianId,
            Pageable pageable);
}
