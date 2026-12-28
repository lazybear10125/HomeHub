package com.buildingcare.repository;

import com.buildingcare.entity.FinanceNotificationRecipient;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface FinanceNotificationRecipientRepository extends JpaRepository<FinanceNotificationRecipient, Long> {

    boolean existsByFinanceNotificationIdAndResidentUserIdAndApartmentId(
            Long financeNotificationId, Long residentUserId, Long apartmentId);

    List<FinanceNotificationRecipient> findByFinanceNotificationId(Long financeNotificationId);

    @Query(value = """
            SELECT r FROM FinanceNotificationRecipient r
            JOIN FETCH r.financeNotification fn
            JOIN FETCH r.apartment a
            LEFT JOIN FETCH r.notification n
            WHERE r.residentUser.id = :userId
              AND fn.status = 'SENT'
            ORDER BY r.createdAt DESC
            """,
            countQuery = """
            SELECT COUNT(r) FROM FinanceNotificationRecipient r
            JOIN r.financeNotification fn
            WHERE r.residentUser.id = :userId
              AND fn.status = 'SENT'
            """)
    Page<FinanceNotificationRecipient> findResidentNotifications(
            @Param("userId") Long userId, Pageable pageable);

    @Query("""
            SELECT r FROM FinanceNotificationRecipient r
            JOIN FETCH r.financeNotification fn
            JOIN FETCH r.apartment a
            LEFT JOIN FETCH r.notification n
            WHERE r.id = :id
            """)
    Optional<FinanceNotificationRecipient> findByIdWithDetails(@Param("id") Long id);

    @Query("""
            SELECT r FROM FinanceNotificationRecipient r
            JOIN FETCH r.financeNotification fn
            JOIN FETCH r.apartment a
            LEFT JOIN FETCH r.notification n
            WHERE r.notification.id = :notificationId AND r.residentUser.id = :userId
            """)
    Optional<FinanceNotificationRecipient> findByNotificationIdAndResidentUserId(
            @Param("notificationId") Long notificationId, @Param("userId") Long userId);

    @Query("SELECT COUNT(DISTINCT r.residentUser.id) FROM FinanceNotificationRecipient r WHERE r.deliveryStatus = 'SENT'")
    long countDistinctDeliveredResidents();

    @Query("SELECT COUNT(r) FROM FinanceNotificationRecipient r JOIN r.notification n WHERE r.deliveryStatus = 'SENT' AND n.read = true")
    long countReadDeliveries();

    @Query("SELECT COUNT(r) FROM FinanceNotificationRecipient r JOIN r.notification n WHERE r.deliveryStatus = 'SENT' AND n.read = false")
    long countUnreadDeliveries();

    @Query("SELECT COUNT(r) FROM FinanceNotificationRecipient r WHERE r.deliveryStatus = 'FAILED'")
    long countFailedDeliveries();
}
