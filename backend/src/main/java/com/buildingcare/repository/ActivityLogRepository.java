package com.buildingcare.repository;

import com.buildingcare.entity.ActivityLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ActivityLogRepository extends JpaRepository<ActivityLog, Long> {
    @Query("""
            SELECT al FROM ActivityLog al
            WHERE (:keyword IS NULL OR LOWER(COALESCE(al.username, '')) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(al.action) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(COALESCE(al.details, '')) LIKE LOWER(CONCAT('%', :keyword, '%')))
              AND (:entityType IS NULL OR al.entityType = :entityType)
            """)
    Page<ActivityLog> searchLogs(@Param("keyword") String keyword,
                                 @Param("entityType") String entityType,
                                 Pageable pageable);
}
