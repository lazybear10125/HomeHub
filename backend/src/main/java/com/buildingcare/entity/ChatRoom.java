package com.buildingcare.entity;

import com.buildingcare.entity.enums.ChatRoomType;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "chat_rooms")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatRoom {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "room_code", nullable = false, unique = true, length = 80)
    private String roomCode;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(length = 500)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "room_type", nullable = false, length = 30)
    private ChatRoomType roomType;

    @Column(name = "floor_number")
    private Integer floorNumber;

    @Column(name = "building_id")
    private Long buildingId;

    @Column(name = "is_system_default", nullable = false)
    @Builder.Default
    private boolean systemDefault = false;

    @Column(name = "is_private", nullable = false)
    @Builder.Default
    private boolean privateRoom = false;

    @Column(name = "created_by_user_id")
    private Long createdByUserId;

    @Column(name = "avatar_url", length = 600)
    private String avatarUrl;

    @Column(name = "last_message_id")
    private Long lastMessageId;

    @Column(name = "last_message_sender_name", length = 150)
    private String lastMessageSenderName;

    @Column(name = "last_message_preview", length = 255)
    private String lastMessagePreview;

    @Column(name = "last_message_at")
    private LocalDateTime lastMessageAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }
}
