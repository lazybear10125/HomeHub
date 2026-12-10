package com.buildingcare.entity;

import com.buildingcare.entity.enums.ChatMemberRole;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.time.LocalDateTime;

@Entity
@Table(
    name = "chat_members",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_chat_members_room_user", columnNames = {"room_id", "user_id"})
    }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatMember {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "room_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private ChatRoom room;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(name = "member_role", nullable = false, length = 20)
    @Builder.Default
    private ChatMemberRole memberRole = ChatMemberRole.MEMBER;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private boolean active = true;

    @Column(name = "is_auto_managed", nullable = false)
    @Builder.Default
    private boolean autoManaged = false;

    @Column(nullable = false)
    @Builder.Default
    private boolean muted = false;

    @Column(name = "is_banned", nullable = false)
    @Builder.Default
    private boolean banned = false;

    @Column(name = "is_restricted", nullable = false)
    @Builder.Default
    private boolean restricted = false;

    @Column(name = "restricted_reason", length = 300)
    private String restrictedReason;

    @Column(name = "restricted_by_user_id")
    private Long restrictedByUserId;

    @Column(name = "restricted_at")
    private LocalDateTime restrictedAt;

    @Column(name = "last_read_message_id")
    private Long lastReadMessageId;

    @Column(name = "last_read_at")
    private LocalDateTime lastReadAt;

    @Column(name = "joined_at", nullable = false, updatable = false)
    private LocalDateTime joinedAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.joinedAt = now;
        this.updatedAt = now;
        if (this.memberRole == null) {
            this.memberRole = ChatMemberRole.MEMBER;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
