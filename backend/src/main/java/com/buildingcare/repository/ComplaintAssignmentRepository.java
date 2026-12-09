package com.buildingcare.repository;

import com.buildingcare.entity.ComplaintAssignment;
import com.buildingcare.entity.enums.ComplaintStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ComplaintAssignmentRepository extends JpaRepository<ComplaintAssignment, Long> {
    List<ComplaintAssignment> findByComplaintIdOrderByAssignedAtDesc(Long complaintId);

    Optional<ComplaintAssignment> findByComplaintIdAndCurrentTrue(Long complaintId);

    default Page<ComplaintAssignment> findTechnicianAssignments(Long technicianId,
                                                                boolean onlyCurrent,
                                                                Pageable pageable) {
        return findTechnicianAssignments(technicianId, onlyCurrent, null, pageable);
    }

    @Query(value = """
            SELECT ca FROM ComplaintAssignment ca
            JOIN FETCH ca.complaint c
            JOIN FETCH c.apartment a
            JOIN FETCH c.category cat
            JOIN FETCH ca.technician t
            WHERE ca.technician.id = :technicianId
              AND (:onlyCurrent = false OR ca.current = true)
              AND (:status IS NULL OR c.status = :status)
            """,
            countQuery = """
            SELECT COUNT(ca) FROM ComplaintAssignment ca
            JOIN ca.complaint c
            WHERE ca.technician.id = :technicianId
              AND (:onlyCurrent = false OR ca.current = true)
              AND (:status IS NULL OR c.status = :status)
            """)
    Page<ComplaintAssignment> findTechnicianAssignments(@Param("technicianId") Long technicianId,
                                                        @Param("onlyCurrent") boolean onlyCurrent,
                                                        @Param("status") ComplaintStatus status,
                                                        Pageable pageable);

    @Query("SELECT ca FROM ComplaintAssignment ca JOIN FETCH ca.complaint c JOIN FETCH ca.technician t WHERE ca.current = true")
    List<ComplaintAssignment> findAllCurrentAssignments();
}
