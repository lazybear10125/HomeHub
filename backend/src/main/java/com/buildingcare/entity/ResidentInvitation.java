package com.buildingcare.entity;

import com.buildingcare.entity.enums.InvitationStatus;
import com.buildingcare.entity.enums.RelationshipType;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "resident_invitations")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResidentInvitation {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "apartment_id", nullable = false)
    private Apartment apartment;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "invited_by_user_id", nullable = false)
    private User invitedByUser;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "invitee_resident_id")
    private Resident inviteeResident;

    @Column(name = "invitee_name", nullable = false, length = 120)
    private String inviteeName;

    @Column(name = "invitee_email", length = 120)
    private String inviteeEmail;

    @Column(name = "invitee_phone", nullable = false, length = 20)
    private String inviteePhone;

    @Enumerated(EnumType.STRING)
    @Column(name = "relationship_type", nullable = false, length = 20)
    @Builder.Default
    private RelationshipType relationshipType = RelationshipType.MEMBER;

    @Column(name = "invitation_token_hash", nullable = false, unique = true, length = 64)
    private String invitationTokenHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private InvitationStatus status = InvitationStatus.PENDING;

    @Column(name = "residency_request_id")
    private Long residencyRequestId;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @Column(name = "accepted_at")
    private LocalDateTime acceptedAt;

    @Column(length = 500)
    private String note;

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
            this.status = InvitationStatus.PENDING;
        }
        if (this.relationshipType == null) {
            this.relationshipType = RelationshipType.MEMBER;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
