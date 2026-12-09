package com.buildingcare.repository;

import com.buildingcare.entity.GoogleSheetsConfig;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface GoogleSheetsConfigRepository extends JpaRepository<GoogleSheetsConfig, Long> {
    Optional<GoogleSheetsConfig> findFirstByOrderByIdAsc();
}
