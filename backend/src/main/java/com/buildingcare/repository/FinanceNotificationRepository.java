package com.buildingcare.repository;

import com.buildingcare.entity.FinanceNotification;
import com.buildingcare.entity.enums.FinanceNotificationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FinanceNotificationRepository extends JpaRepository<FinanceNotification, Long> {

    @Query("""
            SELECT fn FROM FinanceNotification fn
            LEFT JOIN FETCH fn.createdBy cb
            LEFT JOIN FETCH fn.reviewedBy rb
            LEFT JOIN FETCH fn.sentBy sb
            WHERE (:billingMonth IS NULL OR fn.billingMonth = :billingMonth)
              AND (:billingYear IS NULL OR fn.billingYear = :billingYear)
              AND (:status IS NULL OR fn.status = :status)
            ORDER BY fn.createdAt DESC
            """)
    Page<FinanceNotification> search(
            @Param("billingMonth") Integer billingMonth,
            @Param("billingYear") Integer billingYear,
            @Param("status") FinanceNotificationStatus status,
            Pageable pageable);

    long countByStatus(FinanceNotificationStatus status);
}
