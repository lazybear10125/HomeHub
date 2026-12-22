package com.buildingcare.repository;

import com.buildingcare.entity.HvacMaintenancePlan;
import com.buildingcare.entity.enums.HvacMaintenanceStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface HvacMaintenancePlanRepository extends JpaRepository<HvacMaintenancePlan, Long> {

    long countByEquipmentId(Long equipmentId);

    List<HvacMaintenancePlan> findByEquipmentIdOrderByScheduledDateAsc(Long equipmentId);

    @Query("""
            SELECT p FROM HvacMaintenancePlan p
            WHERE (:equipmentId IS NULL OR p.equipment.id = :equipmentId)
              AND (:status IS NULL OR p.status = :status)
              AND (:technicianId IS NULL OR p.assignedTechnician.id = :technicianId)
              AND (:fromDate IS NULL OR p.scheduledDate >= :fromDate)
              AND (:toDate IS NULL OR p.scheduledDate <= :toDate)
            ORDER BY p.scheduledDate ASC, p.id DESC
            """)
    Page<HvacMaintenancePlan> searchPlans(
            @Param("equipmentId") Long equipmentId,
            @Param("status") HvacMaintenanceStatus status,
            @Param("technicianId") Long technicianId,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate,
            Pageable pageable);

    @Query("""
            SELECT p FROM HvacMaintenancePlan p
            WHERE p.status IN (com.buildingcare.entity.enums.HvacMaintenanceStatus.PLANNED,
                               com.buildingcare.entity.enums.HvacMaintenanceStatus.IN_PROGRESS)
              AND p.scheduledDate <= :dueThreshold
            ORDER BY p.scheduledDate ASC
            """)
    List<HvacMaintenancePlan> findDueOrUpcoming(@Param("dueThreshold") LocalDate dueThreshold);
}
