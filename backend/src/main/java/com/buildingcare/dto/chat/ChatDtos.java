package com.buildingcare.dto.chat;

import com.buildingcare.entity.enums.ChatAttachmentKind;
import com.buildingcare.entity.enums.ChatMemberRole;
import com.buildingcare.entity.enums.ChatMessageType;
import com.buildingcare.entity.enums.ChatRoomType;
import com.buildingcare.entity.enums.RoleCode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

public class ChatDtos {

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ChatUserSummaryDto {
        private Long userId;
        private String username;
        private String fullName;
        private String avatarUrl;
        private RoleCode primaryRole;
        private List<RoleCode> roles;
        private boolean online;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ChatMemberDto {
        private Long userId;
        private String username;
        private String fullName;
        private String avatarUrl;
        private RoleCode primaryRole;
        private List<RoleCode> roles;
        private ChatMemberRole memberRole;
        private boolean autoManaged;
        private boolean online;
        private boolean banned;
        private boolean restricted;
        private String restrictedReason;
        private LocalDateTime joinedAt;
        private Long lastReadMessageId;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ChatRoomDto {
        private Long id;
        private String roomCode;
        private String name;
        private String description;
        private String avatarUrl;
        private ChatRoomType roomType;
        private Integer floorNumber;
        private boolean systemDefault;
        private boolean privateRoom;
        private long memberCount;
        private long unreadCount;
        private ChatMemberRole myRole;
        private boolean muted;
        private boolean restricted;
        private String restrictedReason;
        private boolean blockedByMe;
        private boolean blockedByOther;
        private ChatUserSummaryDto otherUser;
        private Long lastMessageId;
        private String lastMessageSenderName;
        private String lastMessagePreview;
        private LocalDateTime lastMessageAt;
        private int pinnedCount;
        private boolean canManageMembers;
        private boolean canEditRoom;
        private boolean canModerate;
        private boolean canLeave;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ChatAttachmentDto {
        private Long id;
        private String fileName;
        private String contentType;
        private long fileSize;
        private ChatAttachmentKind attachmentKind;
        private String downloadUrl;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ChatReplyPreviewDto {
        private Long id;
        private Long senderUserId;
        private String senderName;
        private ChatMessageType messageType;
        private String content;
        private boolean recalled;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ChatMessageDto {
        private Long id;
        private Long roomId;
        private Long senderUserId;
        private String senderUsername;
        private String senderName;
        private String senderAvatarUrl;
        private List<RoleCode> senderRoles;
        private ChatMessageType messageType;
        private String content;
        private boolean recalled;
        private LocalDateTime recalledAt;
        private boolean edited;
        private LocalDateTime editedAt;
        private boolean deleted;
        private String clientMessageId;
        private LocalDateTime createdAt;
        private ChatReplyPreviewDto replyTo;
        private List<ChatAttachmentDto> attachments;
        private List<Long> mentionedUserIds;
        private boolean pinned;
        private long readCount;
        private boolean readByMe;
        private String deliveryStatus; // SENT | DELIVERED | READ
        private boolean canEdit;
        private boolean canDelete;
        private boolean canRecall;
        private boolean canPin;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ChatPinnedMessageDto {
        private Long id;
        private Long roomId;
        private Long messageId;
        private Long pinnedByUserId;
        private String pinnedByName;
        private LocalDateTime pinnedAt;
        private ChatMessageDto message;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ChatMessagePageDto {
        private Long roomId;
        private List<ChatMessageDto> messages;
        private boolean hasMore;
        private Long oldestMessageId;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ChatSocketEventDto {
        private String eventType;
        private Long roomId;
        private ChatMessageDto message;
        private Long messageId;
        private Long pinnedMessageId;
        private Boolean pinned;
        private Long readerUserId;
        private Long lastReadMessageId;
        private Long presenceUserId;
        private Boolean online;
        private LocalDateTime timestamp;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ChatUserBlockDto {
        private Long userId;
        private String username;
        private String fullName;
        private String avatarUrl;
        private String reason;
        private LocalDateTime createdAt;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CreateDirectRoomRequest {
        @NotNull(message = "Vui lòng chọn người nhận")
        private Long targetUserId;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CreateCustomGroupRequest {
        @NotBlank(message = "Tên nhóm không được để trống")
        @Size(max = 120, message = "Tên nhóm tối đa 120 ký tự")
        private String name;

        @Size(max = 300, message = "Mô tả nhóm tối đa 300 ký tự")
        private String description;

        private List<Long> memberUserIds;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UpdateRoomRequest {
        @NotBlank(message = "Tên nhóm không được để trống")
        @Size(max = 120, message = "Tên nhóm tối đa 120 ký tự")
        private String name;

        @Size(max = 300, message = "Mô tả nhóm tối đa 300 ký tự")
        private String description;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AddRoomMembersRequest {
        @NotEmpty(message = "Vui lòng chọn ít nhất một thành viên")
        private List<Long> userIds;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class UpdateMemberRoleRequest {
        @NotNull(message = "Vui lòng chọn vai trò")
        private ChatMemberRole memberRole;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RestrictMemberRequest {
        @Size(max = 300, message = "Lý do tối đa 300 ký tự")
        private String reason;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class BlockUserRequest {
        @Size(max = 300, message = "Lý do tối đa 300 ký tự")
        private String reason;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MuteRoomRequest {
        private boolean muted;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SendChatMessageRequest {
        @Size(max = 4000, message = "Nội dung tin nhắn tối đa 4000 ký tự")
        private String content;

        private Long replyToMessageId;

        @Size(max = 80, message = "Mã tin nhắn client tối đa 80 ký tự")
        private String clientMessageId;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class EditChatMessageRequest {
        @NotBlank(message = "Nội dung tin nhắn không được để trống")
        @Size(max = 4000, message = "Nội dung tin nhắn tối đa 4000 ký tự")
        private String content;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MarkRoomReadRequest {
        private Long lastReadMessageId;
    }
}
