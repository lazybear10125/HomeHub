package com.buildingcare.repository;

import com.buildingcare.entity.GoogleSheetsSyncLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface GoogleSheetsSyncLogRepository extends JpaRepository<GoogleSheetsSyncLog, Long> {
    Page<GoogleSheetsSyncLog> findAllByOrderByStartedAtDescIdDesc(Pageable pageable);

    Page<GoogleSheetsSyncLog> findByModuleNameInOrderByStartedAtDescIdDesc(List<String> moduleNames, Pageable pageable);

    long countByStatus(String status);
}
