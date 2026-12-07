package com.buildingcare.repository;

import com.buildingcare.entity.ComplaintStatusHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ComplaintStatusHistoryRepository extends JpaRepository<ComplaintStatusHistory, Long> {
    @Query("SELECT h FROM ComplaintStatusHistory h JOIN FETCH h.changedBy u WHERE h.complaint.id = :complaintId ORDER BY h.createdAt ASC")
    List<ComplaintStatusHistory> findByComplaintIdWithUser(@Param("complaintId") Long complaintId);
}
