package com.buildingcare.entity;

import com.buildingcare.entity.enums.OwnershipType;
import com.buildingcare.entity.enums.RegistrationChannel;
import com.buildingcare.entity.enums.RelationshipType;
import com.buildingcare.entity.enums.ResidencyRequestStatus;
import com.buildingcare.entity.enums.ResidencyRequestType;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "residency_requests")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResidencyRequest {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "resident_id", nullable = false)
    private Resident resident;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "apartment_id", nullable = false)
    private Apartment apartment;

    @Enumerated(EnumType.STRING)
    @Column(name = "request_type", nullable = false, length = 30)
    private ResidencyRequestType requestType;

    @Enumerated(EnumType.STRING)
    @Column(name = "relationship_type", nullable = false, length = 20)
    private RelationshipType relationshipType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private ResidencyRequestStatus status = ResidencyRequestStatus.PENDING;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private RegistrationChannel channel = RegistrationChannel.ONLINE;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by")
    private User createdBy;

    @Column(name = "active_dedupe_key", unique = true, length = 120)
    private String activeDedupeKey;

    @Column(name = "also_residing", nullable = false)
    @Builder.Default
    private boolean alsoResiding = false;

    @Enumerated(EnumType.STRING)
    @Column(name = "ownership_type", length = 20)
    private OwnershipType ownershipType;

    @Column(name = "ownership_percentage", precision = 5, scale = 2)
    private BigDecimal ownershipPercentage;

    @Column(name = "ownership_certificate_no", length = 100)
    private String ownershipCertificateNo;

    @Column(name = "sponsor_name", length = 120)
    private String sponsorName;

    @Column(name = "landlord_name", length = 120)
    private String landlordName;

    @Column(name = "landlord_phone", length = 20)
    private String landlordPhone;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date")
    private LocalDate endDate;

    @Column(name = "id_card_number", length = 30)
    private String idCardNumber;

    @Column(length = 500)
    private String note;

    @Column(name = "submitted_at", nullable = false)
    private LocalDateTime submittedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewed_by")
    private User reviewedBy;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @Column(name = "rejection_reason", length = 500)
    private String rejectionReason;

    @Column(name = "resubmitted_count", nullable = false)
    @Builder.Default
    private int resubmittedCount = 0;

    @Version
    @Builder.Default
    private Long version = 0L;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    public static String buildDedupeKey(Long residentId, Long apartmentId, ResidencyRequestType type) {
        return residentId + ":" + apartmentId + ":" + type.name();
    }

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
        if (this.submittedAt == null) {
            this.submittedAt = now;
        }
        if (this.status == null) {
            this.status = ResidencyRequestStatus.PENDING;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
