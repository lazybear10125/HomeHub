package com.buildingcare.repository;

import com.buildingcare.entity.ComplaintRating;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ComplaintRatingRepository extends JpaRepository<ComplaintRating, Long> {
    Optional<ComplaintRating> findByComplaintId(Long complaintId);
    boolean existsByComplaintId(Long complaintId);
}
