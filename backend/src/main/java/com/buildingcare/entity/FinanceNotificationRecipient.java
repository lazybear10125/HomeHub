package com.buildingcare.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "finance_notification_recipients",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_fin_notif_recipient_apt",
                        columnNames = {"finance_notification_id", "resident_user_id", "apartment_id"}
                )
        },
        indexes = {
                @Index(name = "idx_fin_notif_rec_user", columnList = "resident_user_id"),
                @Index(name = "idx_fin_notif_rec_notif", columnList = "notification_id")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FinanceNotificationRecipient {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "finance_notification_id", nullable = false)
    private FinanceNotification financeNotification;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "resident_user_id", nullable = false)
    private User residentUser;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "apartment_id", nullable = false)
    private Apartment apartment;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "notification_id")
    private Notification notification;

    @Column(name = "invoice_ids_csv", nullable = false, length = 1000)
    private String invoiceIdsCsv;

    @Column(name = "delivery_status", nullable = false, length = 20)
    @Builder.Default
    private String deliveryStatus = "SENT";

    @Column(name = "error_message", length = 300)
    private String errorMessage;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }
}
