package com.buildingcare.repository;

import com.buildingcare.entity.ActivityLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Locale;

public interface ActivityLogRepository extends JpaRepository<ActivityLog, Long> {
    default Page<ActivityLog> searchLogs(String keyword, String entityType, Pageable pageable) {
        return searchLogs(keyword, entityType, null, null, pageable);
    }

    default Page<ActivityLog> searchLogs(String keyword, String entityType, LocalDate from, LocalDate to, Pageable pageable) {
        boolean hasKeyword = keyword != null && !keyword.isBlank();
        String pattern = hasKeyword ? "%" + keyword.trim().toLowerCase(Locale.ROOT) + "%" : "%";
        String normalizedEntityType = (entityType == null || entityType.isBlank()) ? null : entityType.trim();
        LocalDateTime fromTs = from != null ? from.atStartOfDay() : null;
        LocalDateTime toTs = to != null ? to.plusDays(1).atStartOfDay() : null;
        return searchLogsByPattern(hasKeyword, pattern, normalizedEntityType, fromTs, toTs, pageable);
    }

    @Query("""
            SELECT al FROM ActivityLog al
            WHERE (:hasKeyword = false OR LOWER(COALESCE(al.username, '')) LIKE :pattern
                   OR LOWER(al.action) LIKE :pattern
                   OR LOWER(COALESCE(al.details, '')) LIKE :pattern)
              AND (:entityType IS NULL OR al.entityType = :entityType)
              AND (:fromTs IS NULL OR al.createdAt >= :fromTs)
              AND (:toTs IS NULL OR al.createdAt < :toTs)
            """)
    Page<ActivityLog> searchLogsByPattern(@Param("hasKeyword") boolean hasKeyword,
                                          @Param("pattern") String pattern,
                                          @Param("entityType") String entityType,
                                          @Param("fromTs") LocalDateTime fromTs,
                                          @Param("toTs") LocalDateTime toTs,
                                          Pageable pageable);
}
