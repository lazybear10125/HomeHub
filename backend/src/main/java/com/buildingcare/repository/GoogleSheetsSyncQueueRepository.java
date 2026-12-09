package com.buildingcare.repository;

import com.buildingcare.entity.GoogleSheetsSyncQueue;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface GoogleSheetsSyncQueueRepository extends JpaRepository<GoogleSheetsSyncQueue, Long> {
    Optional<GoogleSheetsSyncQueue> findFirstByModuleNameAndEntityIdAndStatusInOrderByIdDesc(
            String moduleName, Long entityId, List<String> statuses);

    @Query("""
            SELECT q FROM GoogleSheetsSyncQueue q
            WHERE (q.status = 'PENDING' OR (q.status = 'FAILED' AND q.retryCount < :maxRetries))
              AND (q.nextRetryAt IS NULL OR q.nextRetryAt <= :now)
            ORDER BY q.createdAt ASC, q.id ASC
            """)
    List<GoogleSheetsSyncQueue> findReadyBatch(@Param("now") LocalDateTime now,
                                               @Param("maxRetries") int maxRetries,
                                               Pageable pageable);

    long countByStatus(String status);
}
