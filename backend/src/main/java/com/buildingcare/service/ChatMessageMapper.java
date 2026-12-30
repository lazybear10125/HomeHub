package com.buildingcare.service;

import com.buildingcare.common.TextNormalizeUtils;
import com.buildingcare.dto.chat.ChatDtos;
import com.buildingcare.entity.*;
import com.buildingcare.entity.enums.ChatMemberRole;
import com.buildingcare.entity.enums.ChatRoomType;
import com.buildingcare.entity.enums.RoleCode;
import com.buildingcare.repository.ChatMemberRepository;
import com.buildingcare.repository.ChatMessageAttachmentRepository;
import com.buildingcare.repository.ChatMessageReadRepository;
import com.buildingcare.repository.ChatPinnedMessageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.*;

@Component
@RequiredArgsConstructor
public class ChatMessageMapper {

    private final ChatMemberRepository chatMemberRepository;
    private final ChatMessageAttachmentRepository attachmentRepository;
    private final ChatMessageReadRepository readRepository;
    private final ChatPinnedMessageRepository pinnedMessageRepository;
    private final ChatPresenceService chatPresenceService;

    public List<ChatDtos.ChatMessageDto> mapMessagesBatch(List<ChatMessage> messages, ChatMember viewerMember) {
        return mapMessagesBatch(messages, viewerMember, null);
    }

    public List<ChatDtos.ChatMessageDto> mapMessagesBatch(List<ChatMessage> messages,
                                                          ChatMember viewerMember,
                                                          List<ChatMember> cachedMembers) {
        if (messages.isEmpty()) {
            return List.of();
        }
        Long roomId = viewerMember.getRoom().getId();
        Long viewerId = viewerMember.getUser().getId();
        boolean viewerCanPin = canPinInRoom(viewerMember.getRoom(), viewerMember);
        boolean viewerIsRoomAdmin = isRoomOrSystemModerator(viewerMember);

        List<Long> messageIds = messages.stream().map(ChatMessage::getId).toList();

        Map<Long, List<ChatDtos.ChatAttachmentDto>> attachmentsByMsg = new HashMap<>();
        for (ChatMessageAttachment att : attachmentRepository.findByMessageIdInOrderByIdAsc(messageIds)) {
            attachmentsByMsg.computeIfAbsent(att.getMessage().getId(), k -> new ArrayList<>())
                    .add(ChatDtos.ChatAttachmentDto.builder()
                            .id(att.getId())
                            .fileName(att.getFileName())
                            .contentType(att.getContentType())
                            .fileSize(att.getFileSize())
                            .attachmentKind(att.getAttachmentKind())
                            .downloadUrl("/api/chat/attachments/" + att.getId() + "/download")
                            .build());
        }

        Set<Long> pinnedIds = new HashSet<>(pinnedMessageRepository.findActivePinnedMessageIdsByRoomId(roomId));
        Set<Long> readByViewerIds = new HashSet<>(readRepository.findReadMessageIdsByUser(roomId, viewerId, messageIds));
        Map<Long, Long> readCounts = new HashMap<>();
        for (Object[] row : readRepository.countReadsByMessageIds(messageIds)) {
            readCounts.put(((Number) row[0]).longValue(), ((Number) row[1]).longValue());
        }

        List<ChatMember> membersForDelivery = cachedMembers != null
                ? cachedMembers
                : chatMemberRepository.findActiveWithUsersByRoomId(roomId);
        boolean anyOtherOnline = membersForDelivery.stream()
                .anyMatch(m -> !Objects.equals(m.getUser().getId(), viewerId)
                        && chatPresenceService.isUserOnline(m.getUser().getId()));

        return messages.stream().map(m -> {
            User sender = m.getSender();
            ChatDtos.ChatReplyPreviewDto replyDto = null;
            if (m.getReplyToMessage() != null) {
                ChatMessage r = m.getReplyToMessage();
                String replyText = r.isDeleted()
                        ? "Tin nhắn đã bị xóa"
                        : r.isRecalled()
                        ? "Tin nhắn đã được thu hồi"
                        : TextNormalizeUtils.truncate(r.getContent(), 140);
                replyDto = ChatDtos.ChatReplyPreviewDto.builder()
                        .id(r.getId())
                        .senderUserId(r.getSender().getId())
                        .senderName(r.getSender().getFullName())
                        .messageType(r.getMessageType())
                        .content(replyText)
                        .recalled(r.isRecalled() || r.isDeleted())
                        .build();
            }

            List<RoleCode> senderRoles = sender.getUserRoles() == null ? List.of()
                    : sender.getUserRoles().stream()
                    .map(ur -> ur.getRole().getCode())
                    .distinct()
                    .sorted()
                    .toList();

            boolean isMine = Objects.equals(sender.getId(), viewerId);
            boolean activeContent = !m.isRecalled() && !m.isDeleted();
            boolean canRecall = activeContent && (isMine || viewerIsRoomAdmin);
            boolean canDelete = !m.isDeleted() && (isMine || viewerIsRoomAdmin);
            boolean canEdit = activeContent && isMine && !viewerMember.isRestricted();
            long readCount = readCounts.getOrDefault(m.getId(), 0L);

            String deliveryStatus;
            if (readCount > 0) {
                deliveryStatus = "READ";
            } else if (anyOtherOnline) {
                deliveryStatus = "DELIVERED";
            } else {
                deliveryStatus = "SENT";
            }

            return ChatDtos.ChatMessageDto.builder()
                    .id(m.getId())
                    .roomId(roomId)
                    .senderUserId(sender.getId())
                    .senderUsername(sender.getUsername())
                    .senderName(sender.getFullName())
                    .senderAvatarUrl(sender.getAvatarUrl())
                    .senderRoles(senderRoles)
                    .messageType(m.getMessageType())
                    .content(m.isDeleted() ? "Tin nhắn đã bị xóa" : (m.isRecalled() ? "Tin nhắn đã được thu hồi" : m.getContent()))
                    .recalled(m.isRecalled())
                    .recalledAt(m.getRecalledAt())
                    .edited(m.isEdited())
                    .editedAt(m.getEditedAt())
                    .deleted(m.isDeleted())
                    .clientMessageId(m.getClientMessageId())
                    .createdAt(m.getCreatedAt())
                    .replyTo(replyDto)
                    .attachments(activeContent ? attachmentsByMsg.getOrDefault(m.getId(), List.of()) : List.of())
                    .pinned(activeContent && pinnedIds.contains(m.getId()))
                    .readCount(readCount)
                    .readByMe(isMine || readByViewerIds.contains(m.getId()))
                    .deliveryStatus(deliveryStatus)
                    .canEdit(canEdit)
                    .canDelete(canDelete)
                    .canRecall(canRecall)
                    .canPin(activeContent && viewerCanPin)
                    .build();
        }).toList();
    }

    public ChatDtos.ChatPinnedMessageDto toPinnedDto(ChatPinnedMessage pin, ChatMember viewer) {
        ChatDtos.ChatMessageDto msgDto = mapMessagesBatch(List.of(pin.getMessage()), viewer).get(0);
        return ChatDtos.ChatPinnedMessageDto.builder()
                .id(pin.getId())
                .roomId(pin.getRoom().getId())
                .messageId(pin.getMessage().getId())
                .pinnedByUserId(pin.getPinnedBy().getId())
                .pinnedByName(pin.getPinnedBy().getFullName())
                .pinnedAt(pin.getPinnedAt())
                .message(msgDto)
                .build();
    }

    public boolean canPinInRoom(ChatRoom room, ChatMember member) {
        if (room.getRoomType() == ChatRoomType.DIRECT) {
            return true;
        }
        return isRoomOrSystemModerator(member);
    }

    public boolean canRecallMessage(ChatMessage message, ChatMember member) {
        boolean isSender = Objects.equals(message.getSender().getId(), member.getUser().getId());
        return isSender || isRoomOrSystemModerator(member);
    }

    public boolean canDeleteMessage(ChatMessage message, ChatMember member) {
        boolean isSender = Objects.equals(message.getSender().getId(), member.getUser().getId());
        return isSender || isRoomOrSystemModerator(member);
    }

    public boolean isRoomOrSystemModerator(ChatMember member) {
        if (member.getMemberRole() == ChatMemberRole.OWNER || member.getMemberRole() == ChatMemberRole.ADMIN) {
            return true;
        }
        if (member.getUser().getUserRoles() == null) {
            return false;
        }
        return member.getUser().getUserRoles().stream()
                .map(ur -> ur.getRole().getCode())
                .anyMatch(code -> code == RoleCode.ADMIN || code == RoleCode.MANAGER);
    }
}
