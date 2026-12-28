package com.buildingcare.repository;

import com.buildingcare.entity.WorkOrderAssignmentLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface WorkOrderAssignmentLogRepository extends JpaRepository<WorkOrderAssignmentLog, Long> {
    @Query("""
            SELECT l FROM WorkOrderAssignmentLog l
            JOIN FETCH l.technician t
            JOIN FETCH l.assignedBy ab
            LEFT JOIN FETCH l.team tm
            WHERE l.complaint.id = :complaintId
            ORDER BY l.createdAt DESC
            """)
    List<WorkOrderAssignmentLog> findByComplaintIdOrderByCreatedAtDesc(@Param("complaintId") Long complaintId);
}
