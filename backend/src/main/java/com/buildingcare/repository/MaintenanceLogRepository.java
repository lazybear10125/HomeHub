package com.buildingcare.repository;

import com.buildingcare.entity.MaintenanceLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface MaintenanceLogRepository extends JpaRepository<MaintenanceLog, Long> {
    @Query("SELECT l FROM MaintenanceLog l JOIN FETCH l.asset a LEFT JOIN FETCH l.schedule s JOIN FETCH l.performedBy u ORDER BY l.performedAt DESC")
    List<MaintenanceLog> findAllWithDetailsOrderByPerformedAtDesc();

    @Query("SELECT l FROM MaintenanceLog l JOIN FETCH l.asset a LEFT JOIN FETCH l.schedule s JOIN FETCH l.performedBy u WHERE a.id = :assetId ORDER BY l.performedAt DESC")
    List<MaintenanceLog> findByAssetIdOrderByPerformedAtDesc(@Param("assetId") Long assetId);
}
