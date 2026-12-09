package com.buildingcare.entity;

import com.buildingcare.entity.enums.ContractSignerRole;
import com.buildingcare.entity.enums.ContractStatus;
import com.buildingcare.entity.enums.ContractType;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "apartment_contracts")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApartmentContract {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "contract_code", nullable = false, unique = true, length = 50)
    private String contractCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "contract_type", nullable = false, length = 20)
    private ContractType contractType;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "apartment_id", nullable = false)
    private Apartment apartment;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "signer_resident_id")
    private Resident signerResident;

    @Column(name = "signer_name", nullable = false, length = 120)
    private String signerName;

    @Column(name = "signer_phone", length = 20)
    private String signerPhone;

    @Column(name = "signer_email", length = 120)
    private String signerEmail;

    @Column(name = "signer_id_card", length = 30)
    private String signerIdCard;

    @Enumerated(EnumType.STRING)
    @Column(name = "signer_role", nullable = false, length = 30)
    private ContractSignerRole signerRole;

    @Column(name = "signed_date")
    private LocalDate signedDate;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date")
    private LocalDate endDate;

    @Column(name = "contract_value", precision = 18, scale = 2)
    private BigDecimal contractValue;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 25)
    @Builder.Default
    private ContractStatus status = ContractStatus.DRAFT;

    @Column(name = "also_residing", nullable = false)
    @Builder.Default
    private boolean alsoResiding = true;

    @Column(name = "ownership_percentage", precision = 5, scale = 2)
    private BigDecimal ownershipPercentage;

    @Column(name = "document_stored_path", length = 500)
    private String documentStoredPath;

    @Column(name = "document_file_name", length = 255)
    private String documentFileName;

    @Column(name = "document_content_type", length = 100)
    private String documentContentType;

    @Column(name = "document_file_size")
    @Builder.Default
    private Long documentFileSize = 0L;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "residency_request_id")
    private ResidencyRequest residencyRequest;

    @Column(name = "linked_owner_id")
    private Long linkedOwnerId;

    @Column(name = "linked_residency_id")
    private Long linkedResidencyId;

    @Column(name = "rejection_reason", length = 500)
    private String rejectionReason;

    @Column(name = "termination_reason", length = 500)
    private String terminationReason;

    @Column(length = 1000)
    private String note;

    @Column(name = "last_expiry_alert_days")
    private Integer lastExpiryAlertDays;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "created_by_user_id", nullable = false)
    private User createdBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "verified_by_user_id")
    private User verifiedBy;

    @Column(name = "verified_at")
    private LocalDateTime verifiedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "terminated_by_user_id")
    private User terminatedBy;

    @Column(name = "terminated_at")
    private LocalDateTime terminatedAt;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    @Version
    @Column(nullable = false)
    @Builder.Default
    private Long version = 0L;

    @Column(name = "sync_source", nullable = false, length = 30)
    @Builder.Default
    private String syncSource = "HOMEHUB";

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
        if (this.status == null) {
            this.status = ContractStatus.DRAFT;
        }
        if (this.syncSource == null || this.syncSource.isBlank()) {
            this.syncSource = "HOMEHUB";
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
