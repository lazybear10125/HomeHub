package com.buildingcare.repository;

import com.buildingcare.entity.Notification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;

public interface NotificationRepository extends JpaRepository<Notification, Long> {
    boolean existsByUserIdAndTitle(Long userId, String title);

    Page<Notification> findByUserIdOrderByCreatedAtDesc(Long userId, Pageable pageable);

    long countByUserIdAndReadFalse(Long userId);

    boolean existsByUserIdAndTypeAndReferenceTypeAndReferenceIdAndReadFalseAndCreatedAtAfter(
            Long userId,
            com.buildingcare.entity.enums.NotificationType type,
            String referenceType,
            Long referenceId,
            LocalDateTime after
    );

    @Modifying
    @Query("UPDATE Notification n SET n.read = true, n.readAt = :now WHERE n.user.id = :userId AND n.read = false")
    void markAllReadByUserId(@Param("userId") Long userId, @Param("now") LocalDateTime now);
}
