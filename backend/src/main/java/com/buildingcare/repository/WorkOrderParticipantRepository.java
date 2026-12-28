package com.buildingcare.repository;

import com.buildingcare.entity.WorkOrderParticipant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface WorkOrderParticipantRepository extends JpaRepository<WorkOrderParticipant, Long> {

    @Query("""
            SELECT p FROM WorkOrderParticipant p
            JOIN FETCH p.complaint c
            LEFT JOIN FETCH c.category cat
            LEFT JOIN FETCH c.apartment a
            JOIN FETCH p.technician t
            JOIN FETCH p.assignedBy ab
            WHERE p.technician.id = :techId AND p.active = true
            ORDER BY p.assignedAt DESC
            """)
    List<WorkOrderParticipant> findActiveByTechnicianId(@Param("techId") Long techId);

    @Query("""
            SELECT p FROM WorkOrderParticipant p
            JOIN FETCH p.technician t
            WHERE p.complaint.id = :complaintId AND p.active = true
            ORDER BY p.primaryAssignee DESC, p.assignedAt ASC
            """)
    List<WorkOrderParticipant> findActiveByComplaintId(@Param("complaintId") Long complaintId);

    Optional<WorkOrderParticipant> findByComplaintIdAndTechnicianId(Long complaintId, Long technicianId);
}
