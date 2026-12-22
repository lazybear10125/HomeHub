package com.buildingcare.repository;

import com.buildingcare.entity.HvacMaintenanceHistory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface HvacMaintenanceHistoryRepository extends JpaRepository<HvacMaintenanceHistory, Long> {
    long countByEquipmentId(Long equipmentId);

    List<HvacMaintenanceHistory> findByEquipmentIdOrderByMaintenanceDateDesc(Long equipmentId);

    Page<HvacMaintenanceHistory> findByEquipmentIdOrderByMaintenanceDateDesc(Long equipmentId, Pageable pageable);

    Page<HvacMaintenanceHistory> findAllByOrderByMaintenanceDateDesc(Pageable pageable);
}
