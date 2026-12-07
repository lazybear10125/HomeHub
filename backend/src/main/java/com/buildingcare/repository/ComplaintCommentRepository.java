package com.buildingcare.repository;

import com.buildingcare.entity.ComplaintComment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ComplaintCommentRepository extends JpaRepository<ComplaintComment, Long> {
    @Query("SELECT cc FROM ComplaintComment cc JOIN FETCH cc.user u WHERE cc.complaint.id = :complaintId ORDER BY cc.createdAt ASC")
    List<ComplaintComment> findByComplaintIdWithUser(@Param("complaintId") Long complaintId);
}
