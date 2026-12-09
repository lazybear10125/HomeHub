package com.buildingcare.repository;

import com.buildingcare.entity.GoogleSheetsEntityMapping;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface GoogleSheetsEntityMappingRepository extends JpaRepository<GoogleSheetsEntityMapping, Long> {
    Optional<GoogleSheetsEntityMapping> findByModuleNameAndEntityId(String moduleName, Long entityId);

    Optional<GoogleSheetsEntityMapping> findByStableKey(String stableKey);

    List<GoogleSheetsEntityMapping> findByModuleName(String moduleName);

    long countByModuleName(String moduleName);
}
