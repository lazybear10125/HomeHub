package com.buildingcare.repository;

import com.buildingcare.entity.MaintenanceSchedule;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface MaintenanceScheduleRepository extends JpaRepository<MaintenanceSchedule, Long> {
    @Query("SELECT s FROM MaintenanceSchedule s JOIN FETCH s.asset a LEFT JOIN FETCH s.assignedTechnician t ORDER BY s.nextDueDate ASC, s.id DESC")
    List<MaintenanceSchedule> findAllWithDetailsOrderByNextDueDate();

    @Query("SELECT s FROM MaintenanceSchedule s JOIN FETCH s.asset a LEFT JOIN FETCH s.assignedTechnician t WHERE s.active = true AND s.nextDueDate <= :deadline ORDER BY s.nextDueDate ASC")
    List<MaintenanceSchedule> findDueSchedules(@Param("deadline") LocalDate deadline);
}
