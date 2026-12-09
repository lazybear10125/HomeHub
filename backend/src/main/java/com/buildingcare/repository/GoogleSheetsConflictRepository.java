package com.buildingcare.repository;

import com.buildingcare.entity.GoogleSheetsConflict;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface GoogleSheetsConflictRepository extends JpaRepository<GoogleSheetsConflict, Long> {
    List<GoogleSheetsConflict> findByStatusOrderByCreatedAtDesc(String status);

    Optional<GoogleSheetsConflict> findFirstByStableKeyAndStatus(String stableKey, String status);

    long countByStatus(String status);
}
