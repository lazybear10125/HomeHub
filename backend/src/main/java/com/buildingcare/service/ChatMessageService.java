package com.buildingcare.service;

import com.buildingcare.dto.chat.ChatDtos;
import com.buildingcare.entity.*;
import com.buildingcare.entity.enums.*;
import com.buildingcare.exception.BusinessException;
import com.buildingcare.exception.ForbiddenException;
import com.buildingcare.exception.ResourceNotFoundException;
import com.buildingcare.repository.*;
import com.buildingcare.security.ChatRateLimiter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
@Service
@RequiredArgsConstructor
public class ChatMessageService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final int DEFAULT_PAGE_SIZE = 30;
    private static final int MAX_ATTACHMENTS_PER_MESSAGE = 5;
    private static final int MAX_ACTIVE_PINS_PER_ROOM = 10;
    private static final Pattern MENTION_PATTERN = Pattern.compile("(?<![\\w.])@([A-Za-z0-9_.-]{2,60})");

    private final ChatRoomRepository chatRoomRepository;
    private final ChatMemberRepository chatMemberRepository;
    private final ChatMessageRepository chatMessageRepository;
    private final ChatMessageAttachmentRepository attachmentRepository;
    private final ChatMessageReadRepository readRepository;
    private final ChatPinnedMessageRepository pinnedMessageRepository;
    private final ChatUserBlockRepository chatUserBlockRepository;
    private final NotificationRepository notificationRepository;
    private final ChatRoomService chatRoomService;
    private final ChatPresenceService chatPresenceService;
    private final ChatRateLimiter chatRateLimiter;
    private final FileStorageService fileStorageService;
    private final NotificationService notificationService;
    private final SimpMessagingTemplate messagingTemplate;

    @Transactional(readOnly = true)
    public ChatDtos.ChatMessagePageDto getMessages(Long currentUserId, Long roomId, Long beforeId, Integer size) {
        ChatMember myMember = chatRoomService.requireActiveMembership(roomId, currentUserId);
        int pageSize = size == null ? DEFAULT_PAGE_SIZE : Math.max(1, Math.min(size, MAX_PAGE_SIZE));

        List<ChatMessage> rows = chatMessageRepository.findRoomMessagesBefore(
                roomId, beforeId, PageRequest.of(0, pageSize + 1)
        );
        boolean hasMore = rows.size() > pageSize;
        List<ChatMessage> slice = hasMore ? new ArrayList<>(rows.subList(0, pageSize)) : new ArrayList<>(rows);
        Collections.reverse(slice);

        List<ChatDtos.ChatMessageDto> dtos = mapMessagesBatch(slice, myMember);
        Long oldestId = dtos.isEmpty() ? beforeId : dtos.get(0).getId();

        return ChatDtos.ChatMessagePageDto.builder()
                .roomId(roomId)
                .messages(dtos)
                .hasMore(hasMore)
                .oldestMessageId(oldestId)
                .build();
    }

    @Transactional
    public ChatDtos.ChatMessageDto sendMessage(Long currentUserId,
                                               Long roomId,
                                               ChatDtos.SendChatMessageRequest req,
                                               List<MultipartFile> files) {
        ChatMember myMember = chatRoomService.requireActiveMembership(roomId, currentUserId);
        ChatRoom room = myMember.getRoom();
        User sender = myMember.getUser();

        if (myMember.isRestricted()) {
            String reasonSuffix = myMember.getRestrictedReason() != null && !myMember.getRestrictedReason().isBlank()
                    ? ": " + myMember.getRestrictedReason()
                    : "";
            throw new ForbiddenException("Bạn đang bị hạn chế quyền gửi tin nhắn trong phòng này" + reasonSuffix);
        }

        if (room.getRoomType() == ChatRoomType.DIRECT) {
            List<ChatMember> dmMembers = chatMemberRepository.findActiveWithUsersByRoomId(roomId);
            for (ChatMember m : dmMembers) {
                if (!Objects.equals(m.getUser().getId(), currentUserId)
                        && chatUserBlockRepository.existsBlockBetween(currentUserId, m.getUser().getId())) {
                    throw new ForbiddenException("Không thể gửi tin nhắn do cuộc trò chuyện này đang bị chặn");
                }
            }
        }

        String clientMessageId = req != null && req.getClientMessageId() != null
                ? req.getClientMessageId().trim()
                : null;
        if (clientMessageId != null && clientMessageId.isEmpty()) {
            clientMessageId = null;
        }

        if (clientMessageId != null) {
            Optional<ChatMessage> duplicateOpt = chatMessageRepository
                    .findByRoomIdAndSenderIdAndClientMessageId(roomId, currentUserId, clientMessageId);
            if (duplicateOpt.isPresent()) {
                ChatMessage existing = chatMessageRepository.findByIdWithSenderAndReply(duplicateOpt.get().getId())
                        .orElse(duplicateOpt.get());
                return mapMessagesBatch(List.of(existing), myMember).get(0);
            }
        }

        String trimmedContent = sanitizeMessageContent(req != null ? req.getContent() : null);
        List<MultipartFile> validFiles = files == null ? List.of() : files.stream()
                .filter(f -> f != null && !f.isEmpty())
                .toList();

        if (trimmedContent.isEmpty() && validFiles.isEmpty()) {
            throw new BusinessException("Vui lòng nhập nội dung tin nhắn hoặc chọn tệp đính kèm");
        }
        if (validFiles.size() > MAX_ATTACHMENTS_PER_MESSAGE) {
            throw new BusinessException("Tối đa " + MAX_ATTACHMENTS_PER_MESSAGE + " tệp đính kèm mỗi lần gửi");
        }

        chatRateLimiter.checkAndRecordMessage(currentUserId, trimmedContent);

        ChatMessage replyTarget = null;
        if (req != null && req.getReplyToMessageId() != null) {
            replyTarget = chatMessageRepository.findByIdWithSenderAndReply(req.getReplyToMessageId())
                    .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tin nhắn được trả lời"));
            if (!Objects.equals(replyTarget.getRoom().getId(), roomId) || replyTarget.isDeleted()) {
                throw new ForbiddenException("Không thể trả lời tin nhắn này");
            }
        }

        List<PendingAttachment> storedFiles = new ArrayList<>();
        boolean hasImages = false;
        boolean hasDocs = false;
        for (MultipartFile file : validFiles) {
            FileStorageService.StoredProtectedFile stored = fileStorageService.storeChatAttachment(file);
            boolean isImage = fileStorageService.isChatImageExtension(stored.fileName(), stored.contentType());
            ChatAttachmentKind kind = isImage ? ChatAttachmentKind.IMAGE : ChatAttachmentKind.FILE;
            if (isImage) {
                hasImages = true;
            } else {
                hasDocs = true;
            }
            storedFiles.add(new PendingAttachment(stored, kind));
        }

        ChatMessageType msgType = resolveMessageType(!trimmedContent.isEmpty(), hasImages, hasDocs);

        ChatMessage message = ChatMessage.builder()
                .room(room)
                .sender(sender)
                .replyToMessage(replyTarget)
                .clientMessageId(clientMessageId)
                .messageType(msgType)
                .content(trimmedContent.isEmpty() ? null : trimmedContent)
                .recalled(false)
                .deleted(false)
                .edited(false)
                .build();

        try {
            message = chatMessageRepository.saveAndFlush(message);
        } catch (DataIntegrityViolationException ex) {
            if (clientMessageId != null) {
                Optional<ChatMessage> existing = chatMessageRepository
                        .findByRoomIdAndSenderIdAndClientMessageId(roomId, currentUserId, clientMessageId);
                if (existing.isPresent()) {
                    return mapMessagesBatch(List.of(existing.get()), myMember).get(0);
                }
            }
            throw ex;
        }

        for (PendingAttachment pa : storedFiles) {
            attachmentRepository.save(ChatMessageAttachment.builder()
                    .message(message)
                    .roomId(roomId)
                    .uploaderUserId(currentUserId)
                    .fileName(pa.stored().fileName())
                    .storedPath(pa.stored().storedPath())
                    .contentType(pa.stored().contentType())
                    .fileSize(pa.stored().size())
                    .attachmentKind(pa.kind())
                    .build());
        }

        String previewText = buildLastMessagePreview(sender.getFullName(), trimmedContent, storedFiles);
        room.setLastMessageId(message.getId());
        room.setLastMessageSenderName(sender.getFullName());
        room.setLastMessagePreview(previewText);
        room.setLastMessageAt(message.getCreatedAt());
        chatRoomRepository.save(room);

        if (myMember.getLastReadMessageId() == null || message.getId() > myMember.getLastReadMessageId()) {
            myMember.setLastReadMessageId(message.getId());
            myMember.setLastReadAt(LocalDateTime.now());
            chatMemberRepository.save(myMember);
        }

        List<ChatMember> activeMembers = chatMemberRepository.findActiveWithUsersByRoomId(roomId);
        Set<Long> mentionedUserIds = resolveMentionedUserIds(trimmedContent, activeMembers, currentUserId);

        ChatMessage hydrated = chatMessageRepository.findByIdWithSenderAndReply(message.getId()).orElse(message);
        ChatDtos.ChatMessageDto messageDto = mapMessagesBatch(List.of(hydrated), myMember, activeMembers).get(0);
        messageDto.setMentionedUserIds(new ArrayList<>(mentionedUserIds));

        broadcastRoomEvent(roomId, "MESSAGE_CREATED", messageDto, null, null, null, null, null);
        dispatchNotificationsAndMemberSync(room, sender, messageDto, previewText, activeMembers, mentionedUserIds);

        return messageDto;
    }

    @Transactional
    public ChatDtos.ChatMessageDto editMessage(Long currentUserId,
                                               Long roomId,
                                               Long messageId,
                                               ChatDtos.EditChatMessageRequest req) {
        ChatMember myMember = chatRoomService.requireActiveMembership(roomId, currentUserId);
        if (myMember.isRestricted()) {
            throw new ForbiddenException("Bạn đang bị hạn chế quyền gửi/sửa tin nhắn trong phòng này");
        }
        ChatRoom room = myMember.getRoom();

        ChatMessage message = chatMessageRepository.findByIdWithSenderAndReply(messageId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tin nhắn"));
        if (!Objects.equals(message.getRoom().getId(), roomId) || message.isDeleted()) {
            throw new ForbiddenException("Tin nhắn không thuộc phòng chat này hoặc đã bị xóa");
        }
        if (!Objects.equals(message.getSender().getId(), currentUserId)) {
            throw new ForbiddenException("Bạn chỉ có thể chỉnh sửa tin nhắn của chính mình");
        }
        if (message.isRecalled()) {
            throw new BusinessException("Không thể chỉnh sửa tin nhắn đã thu hồi");
        }

        String sanitized = sanitizeMessageContent(req != null ? req.getContent() : null);
        if (sanitized.isEmpty()) {
            throw new BusinessException("Nội dung tin nhắn không được để trống");
        }

        message.setContent(sanitized);
        message.setEdited(true);
        message.setEditedAt(LocalDateTime.now());
        chatMessageRepository.save(message);

        if (Objects.equals(room.getLastMessageId(), messageId)) {
            room.setLastMessagePreview(truncate(message.getSender().getFullName() + ": " + sanitized, 240));
            chatRoomRepository.save(room);
        }

        ChatDtos.ChatMessageDto updatedDto = mapMessagesBatch(List.of(message), myMember).get(0);
        broadcastRoomEvent(roomId, "MESSAGE_UPDATED", updatedDto, null, null, null, null, null);
        return updatedDto;
    }

    @Transactional
    public void deleteMessage(Long currentUserId, Long roomId, Long messageId) {
        ChatMember myMember = chatRoomService.requireActiveMembership(roomId, currentUserId);
        ChatRoom room = myMember.getRoom();

        ChatMessage message = chatMessageRepository.findByIdWithSenderAndReply(messageId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tin nhắn"));
        if (!Objects.equals(message.getRoom().getId(), roomId)) {
            throw new ForbiddenException("Tin nhắn không thuộc phòng chat này");
        }

        if (!canDeleteMessage(message, myMember)) {
            throw new ForbiddenException("Bạn không có quyền xóa tin nhắn này");
        }

        if (!message.isDeleted()) {
            message.setDeleted(true);
            message.setDeletedByUserId(currentUserId);
            message.setDeletedAt(LocalDateTime.now());
            message.setContent(null);
            chatMessageRepository.save(message);

            pinnedMessageRepository.findByRoomIdAndMessageId(roomId, messageId).ifPresent(pin -> {
                if (pin.isActive()) {
                    pin.setActive(false);
                    pin.setUnpinnedAt(LocalDateTime.now());
                    pinnedMessageRepository.save(pin);
                    broadcastRoomEvent(roomId, "PIN_UPDATED", null, messageId, messageId, false, null, null);
                }
            });

            if (Objects.equals(room.getLastMessageId(), messageId)) {
                List<ChatMessage> latestList = chatMessageRepository.findLatestNonDeletedMessages(roomId, PageRequest.of(0, 1));
                if (!latestList.isEmpty()) {
                    ChatMessage prevMsg = latestList.get(0);
                    room.setLastMessageId(prevMsg.getId());
                    room.setLastMessageSenderName(prevMsg.getSender().getFullName());
                    room.setLastMessagePreview(prevMsg.isRecalled()
                            ? prevMsg.getSender().getFullName() + ": Tin nhắn đã được thu hồi"
                            : truncate(prevMsg.getSender().getFullName() + ": "
                                    + (prevMsg.getContent() != null ? prevMsg.getContent() : "[Tệp đính kèm]"), 240));
                    room.setLastMessageAt(prevMsg.getCreatedAt());
                } else {
                    room.setLastMessageId(null);
                    room.setLastMessageSenderName(null);
                    room.setLastMessagePreview(null);
                    room.setLastMessageAt(null);
                }
                chatRoomRepository.save(room);
            }
        }

        broadcastRoomEvent(roomId, "MESSAGE_DELETED", null, messageId, null, null, null, null);
    }

    @Transactional
    public void markRoomRead(Long currentUserId, Long roomId, Long requestedLastReadId) {
        ChatMember myMember = chatRoomService.requireActiveMembership(roomId, currentUserId);
        Long latestId = requestedLastReadId != null
                ? requestedLastReadId
                : chatMessageRepository.findLatestMessageIdByRoomId(roomId).orElse(null);

        if (latestId == null) {
            return;
        }

        long previousWatermark = myMember.getLastReadMessageId() != null ? myMember.getLastReadMessageId() : 0L;
        if (latestId > previousWatermark) {
            myMember.setLastReadMessageId(latestId);
            myMember.setLastReadAt(LocalDateTime.now());
            chatMemberRepository.save(myMember);
        }

        long scanAfter = Math.max(0L, Math.min(previousWatermark, latestId - 1));
        List<ChatMessage> unreadMessages = chatMessageRepository
                .findUnreadIncomingMessages(roomId, scanAfter, currentUserId)
                .stream()
                .filter(m -> m.getId() <= latestId)
                .toList();

        if (!unreadMessages.isEmpty()) {
            List<Long> ids = unreadMessages.stream().map(ChatMessage::getId).toList();
            Set<Long> alreadyRead = new HashSet<>(readRepository.findReadMessageIdsByUser(roomId, currentUserId, ids));
            User reader = myMember.getUser();
            for (ChatMessage msg : unreadMessages) {
                if (!alreadyRead.contains(msg.getId())) {
                    readRepository.save(ChatMessageRead.builder()
                            .message(msg)
                            .roomId(roomId)
                            .user(reader)
                            .build());
                }
            }
        }

        broadcastRoomEvent(roomId, "READ_UPDATED", null, null, null, null, currentUserId, latestId);
    }

    @Transactional
    public long markRoomUnread(Long currentUserId, Long roomId, Long fromMessageId) {
        ChatMember myMember = chatRoomService.requireActiveMembership(roomId, currentUserId);
        long targetWatermark;
        if (fromMessageId != null) {
            ChatMessage msg = chatMessageRepository.findByIdWithSenderAndReply(fromMessageId)
                    .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tin nhắn"));
            if (!Objects.equals(msg.getRoom().getId(), roomId) || msg.isDeleted()) {
                throw new ForbiddenException("Tin nhắn không thuộc phòng chat này");
            }
            targetWatermark = Math.max(0L, fromMessageId - 1);
        } else {
            Optional<Long> latestIncoming = chatMessageRepository.findLatestIncomingMessageId(roomId, currentUserId);
            if (latestIncoming.isEmpty()) {
                throw new BusinessException("Chưa có tin nhắn nào từ người khác để đánh dấu chưa đọc");
            }
            targetWatermark = Math.max(0L, latestIncoming.get() - 1);
        }

        myMember.setLastReadMessageId(targetWatermark);
        myMember.setLastReadAt(null);
        chatMemberRepository.save(myMember);
        readRepository.deleteReadsAfterMessage(roomId, currentUserId, targetWatermark);

        return chatMessageRepository.countUnreadMessages(roomId, targetWatermark, currentUserId);
    }

    @Transactional
    public ChatDtos.ChatMessageDto recallMessage(Long currentUserId, Long roomId, Long messageId) {
        ChatMember myMember = chatRoomService.requireActiveMembership(roomId, currentUserId);
        ChatRoom room = myMember.getRoom();

        ChatMessage message = chatMessageRepository.findByIdWithSenderAndReply(messageId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tin nhắn"));
        if (!Objects.equals(message.getRoom().getId(), roomId) || message.isDeleted()) {
            throw new ForbiddenException("Tin nhắn không thuộc phòng chat này");
        }

        if (!canRecallMessage(message, myMember)) {
            throw new ForbiddenException("Bạn chỉ có thể thu hồi tin nhắn của chính mình hoặc với quyền quản trị nhóm");
        }

        if (!message.isRecalled()) {
            message.setRecalled(true);
            message.setRecalledByUserId(currentUserId);
            message.setRecalledAt(LocalDateTime.now());
            message.setContent(null);
            chatMessageRepository.save(message);

            pinnedMessageRepository.findByRoomIdAndMessageId(roomId, messageId).ifPresent(pin -> {
                if (pin.isActive()) {
                    pin.setActive(false);
                    pin.setUnpinnedAt(LocalDateTime.now());
                    pinnedMessageRepository.save(pin);
                    broadcastRoomEvent(roomId, "PIN_UPDATED", null, messageId, messageId, false, null, null);
                }
            });

            if (Objects.equals(room.getLastMessageId(), messageId)) {
                room.setLastMessagePreview(message.getSender().getFullName() + ": Tin nhắn đã được thu hồi");
                chatRoomRepository.save(room);
            }
        }

        ChatDtos.ChatMessageDto recalledDto = mapMessagesBatch(List.of(message), myMember).get(0);
        broadcastRoomEvent(roomId, "MESSAGE_RECALLED", recalledDto, messageId, null, null, null, null);
        return recalledDto;
    }

    @Transactional
    public ChatDtos.ChatPinnedMessageDto pinMessage(Long currentUserId, Long roomId, Long messageId) {
        ChatMember myMember = chatRoomService.requireActiveMembership(roomId, currentUserId);
        ChatRoom room = myMember.getRoom();
        if (!canPinInRoom(room, myMember)) {
            throw new ForbiddenException("Bạn không có quyền ghim tin nhắn trong phòng chat này");
        }

        ChatMessage message = chatMessageRepository.findByIdWithSenderAndReply(messageId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tin nhắn"));
        if (!Objects.equals(message.getRoom().getId(), roomId) || message.isDeleted()) {
            throw new ForbiddenException("Tin nhắn không thuộc phòng chat này");
        }
        if (message.isRecalled()) {
            throw new BusinessException("Không thể ghim tin nhắn đã thu hồi");
        }

        List<ChatPinnedMessage> existingPins = pinnedMessageRepository.findActivePinnedByRoomId(roomId);
        ChatPinnedMessage pin = pinnedMessageRepository.findByRoomIdAndMessageId(roomId, messageId)
                .map(existing -> {
                    existing.setActive(true);
                    existing.setPinnedBy(myMember.getUser());
                    existing.setUnpinnedAt(null);
                    return existing;
                })
                .orElseGet(() -> {
                    if (existingPins.size() >= MAX_ACTIVE_PINS_PER_ROOM) {
                        throw new BusinessException("Mỗi nhóm chỉ được ghim tối đa " + MAX_ACTIVE_PINS_PER_ROOM + " tin nhắn");
                    }
                    return ChatPinnedMessage.builder()
                            .room(room)
                            .message(message)
                            .pinnedBy(myMember.getUser())
                            .active(true)
                            .build();
                });

        pin = pinnedMessageRepository.save(pin);
        ChatDtos.ChatMessageDto messageDto = mapMessagesBatch(List.of(message), myMember).get(0);
        broadcastRoomEvent(roomId, "PIN_UPDATED", messageDto, messageId, messageId, true, null, null);

        notifyPinAnnouncement(room, myMember.getUser(), message);

        return toPinnedDto(pin, myMember);
    }

    @Transactional
    public void unpinMessage(Long currentUserId, Long roomId, Long messageId) {
        ChatMember myMember = chatRoomService.requireActiveMembership(roomId, currentUserId);
        ChatRoom room = myMember.getRoom();
        if (!canPinInRoom(room, myMember)) {
            throw new ForbiddenException("Bạn không có quyền bỏ ghim tin nhắn trong phòng chat này");
        }

        ChatPinnedMessage pin = pinnedMessageRepository.findByRoomIdAndMessageId(roomId, messageId)
                .orElseThrow(() -> new ResourceNotFoundException("Tin nhắn chưa được ghim"));
        if (pin.isActive()) {
            pin.setActive(false);
            pin.setUnpinnedAt(LocalDateTime.now());
            pinnedMessageRepository.save(pin);
            broadcastRoomEvent(roomId, "PIN_UPDATED", null, messageId, messageId, false, null, null);
        }
    }

    @Transactional(readOnly = true)
    public List<ChatDtos.ChatPinnedMessageDto> listPinnedMessages(Long currentUserId, Long roomId) {
        ChatMember myMember = chatRoomService.requireActiveMembership(roomId, currentUserId);
        return pinnedMessageRepository.findActivePinnedByRoomId(roomId).stream()
                .map(p -> toPinnedDto(p, myMember))
                .toList();
    }

    @Transactional(readOnly = true)
    public AttachmentDownloadResult loadAttachmentForDownload(Long currentUserId, Long attachmentId) {
        ChatMessageAttachment att = attachmentRepository.findById(attachmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy tệp đính kèm"));
        chatRoomService.requireActiveMembership(att.getRoomId(), currentUserId);
        if (att.getMessage().isRecalled() || att.getMessage().isDeleted()) {
            throw new ResourceNotFoundException("Tệp đính kèm thuộc tin nhắn đã bị thu hồi hoặc xóa");
        }
        Resource resource = fileStorageService.loadChatAttachment(att.getStoredPath());
        return new AttachmentDownloadResult(att, resource);
    }

    private List<ChatDtos.ChatMessageDto> mapMessagesBatch(List<ChatMessage> messages, ChatMember viewerMember) {
        return mapMessagesBatch(messages, viewerMember, null);
    }

    private List<ChatDtos.ChatMessageDto> mapMessagesBatch(List<ChatMessage> messages,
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
                        : truncate(r.getContent(), 140);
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

    private ChatDtos.ChatPinnedMessageDto toPinnedDto(ChatPinnedMessage pin, ChatMember viewer) {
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

    private boolean canPinInRoom(ChatRoom room, ChatMember member) {
        if (room.getRoomType() == ChatRoomType.DIRECT) {
            return true;
        }
        return isRoomOrSystemModerator(member);
    }

    private boolean canRecallMessage(ChatMessage message, ChatMember member) {
        boolean isSender = Objects.equals(message.getSender().getId(), member.getUser().getId());
        return isSender || isRoomOrSystemModerator(member);
    }

    private boolean canDeleteMessage(ChatMessage message, ChatMember member) {
        boolean isSender = Objects.equals(message.getSender().getId(), member.getUser().getId());
        return isSender || isRoomOrSystemModerator(member);
    }

    private boolean isRoomOrSystemModerator(ChatMember member) {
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

    private String sanitizeMessageContent(String raw) {
        if (raw == null) {
            return "";
        }
        return raw.replaceAll("[\\p{Cntrl}&&[^\n\r\t]]", "").trim();
    }

    private Set<Long> resolveMentionedUserIds(String content, List<ChatMember> activeMembers, Long senderId) {
        if (content == null || content.isBlank() || activeMembers.isEmpty()) {
            return Collections.emptySet();
        }
        Matcher matcher = MENTION_PATTERN.matcher(content);
        Set<String> tokens = new HashSet<>();
        while (matcher.find()) {
            tokens.add(matcher.group(1).toLowerCase(Locale.ROOT));
        }
        if (tokens.isEmpty()) {
            return Collections.emptySet();
        }
        Set<Long> mentionedIds = new LinkedHashSet<>();
        for (ChatMember m : activeMembers) {
            User u = m.getUser();
            if (Objects.equals(u.getId(), senderId) || u.getUsername() == null) {
                continue;
            }
            if (tokens.contains(u.getUsername().toLowerCase(Locale.ROOT))) {
                mentionedIds.add(u.getId());
            }
        }
        return mentionedIds;
    }

    private ChatMessageType resolveMessageType(boolean hasText, boolean hasImages, boolean hasDocs) {
        if ((hasImages && hasDocs) || (hasText && (hasImages || hasDocs))) {
            return ChatMessageType.MIXED;
        }
        if (hasImages) {
            return ChatMessageType.IMAGE;
        }
        if (hasDocs) {
            return ChatMessageType.FILE;
        }
        return ChatMessageType.TEXT;
    }

    private String buildLastMessagePreview(String senderName, String content, List<PendingAttachment> files) {
        String body;
        if (!content.isEmpty()) {
            body = content;
        } else if (!files.isEmpty()) {
            long imgCount = files.stream().filter(f -> f.kind() == ChatAttachmentKind.IMAGE).count();
            body = imgCount == files.size()
                    ? "[Hình ảnh]"
                    : "[Tệp đính kèm: " + files.get(0).stored().fileName() + "]";
        } else {
            body = "";
        }
        return truncate(senderName + ": " + body, 240);
    }

    private String truncate(String text, int maxLen) {
        if (text == null) {
            return null;
        }
        if (text.length() <= maxLen) {
            return text;
        }
        return text.substring(0, maxLen - 3) + "...";
    }

    private void broadcastRoomEvent(Long roomId,
                                    String eventType,
                                    ChatDtos.ChatMessageDto message,
                                    Long messageId,
                                    Long pinnedMessageId,
                                    Boolean pinned,
                                    Long readerUserId,
                                    Long lastReadMessageId) {
        try {
            messagingTemplate.convertAndSend(
                    "/topic/chat.room." + roomId,
                    ChatDtos.ChatSocketEventDto.builder()
                            .eventType(eventType)
                            .roomId(roomId)
                            .message(message)
                            .messageId(messageId)
                            .pinnedMessageId(pinnedMessageId)
                            .pinned(pinned)
                            .readerUserId(readerUserId)
                            .lastReadMessageId(lastReadMessageId)
                            .timestamp(LocalDateTime.now())
                            .build()
            );
        } catch (RuntimeException ex) {
            log.warn("Failed broadcasting chat event {} to room {}: {}", eventType, roomId, ex.getMessage());
        }
    }

    private void dispatchNotificationsAndMemberSync(ChatRoom room,
                                                    User sender,
                                                    ChatDtos.ChatMessageDto messageDto,
                                                    String previewText,
                                                    List<ChatMember> members,
                                                    Set<Long> mentionedUserIds) {
        boolean shouldCreateDbNotificationForRoom = room.getRoomType() == ChatRoomType.DIRECT
                || room.getRoomType() == ChatRoomType.CUSTOM_GROUP
                || room.getRoomType() == ChatRoomType.INTERNAL_MANAGEMENT
                || room.getRoomType() == ChatRoomType.INTERNAL_TECHNICIAN;

        ChatDtos.ChatSocketEventDto userQueueEvent = ChatDtos.ChatSocketEventDto.builder()
                .eventType("ROOM_MESSAGE_ALERT")
                .roomId(room.getId())
                .message(messageDto)
                .timestamp(LocalDateTime.now())
                .build();

        String notifTitle = room.getRoomType() == ChatRoomType.DIRECT
                ? "Tin nhắn mới từ " + sender.getFullName()
                : "Tin nhắn mới trong " + room.getName();
        LocalDateTime dedupeCutoff = LocalDateTime.now().minusSeconds(30);

        for (ChatMember member : members) {
            User recipient = member.getUser();
            if (Objects.equals(recipient.getId(), sender.getId())) {
                continue;
            }
            try {
                messagingTemplate.convertAndSendToUser(recipient.getUsername(), "/queue/chat", userQueueEvent);
            } catch (RuntimeException ignored) {
            }

            boolean isMentioned = mentionedUserIds.contains(recipient.getId());
            if (member.isMuted() && !isMentioned) {
                continue;
            }

            try {
                if (isMentioned) {
                    notificationService.notifyUser(
                            recipient,
                            sender.getFullName() + " đã nhắc đến bạn trong " + room.getName(),
                            truncate(previewText, 240),
                            NotificationType.CHAT,
                            "CHAT_ROOM",
                            room.getId()
                    );
                } else if (shouldCreateDbNotificationForRoom) {
                    boolean hasRecentUnread = notificationRepository
                            .existsByUserIdAndTypeAndReferenceTypeAndReferenceIdAndReadFalseAndCreatedAtAfter(
                                    recipient.getId(),
                                    NotificationType.CHAT,
                                    "CHAT_ROOM",
                                    room.getId(),
                                    dedupeCutoff
                            );
                    if (!hasRecentUnread) {
                        notificationService.notifyUser(
                                recipient,
                                notifTitle,
                                truncate(previewText, 240),
                                NotificationType.CHAT,
                                "CHAT_ROOM",
                                room.getId()
                        );
                    }
                }
            } catch (RuntimeException ex) {
                log.debug("Could not persist chat notification for user {}: {}", recipient.getId(), ex.getMessage());
            }
        }
    }

    private void notifyPinAnnouncement(ChatRoom room, User pinner, ChatMessage message) {
        List<ChatMember> members = chatMemberRepository.findActiveWithUsersByRoomId(room.getId());
        if (members.size() > 200) {
            return;
        }
        String preview = message.getContent() != null && !message.getContent().isBlank()
                ? truncate(message.getContent(), 160)
                : "[Tệp đính kèm]";
        for (ChatMember member : members) {
            if (Objects.equals(member.getUser().getId(), pinner.getId()) || member.isMuted()) {
                continue;
            }
            try {
                notificationService.notifyUser(
                        member.getUser(),
                        "Tin nhắn đã được ghim trong " + room.getName(),
                        pinner.getFullName() + " đã ghim: " + preview,
                        NotificationType.CHAT,
                        "CHAT_ROOM",
                        room.getId()
                );
            } catch (RuntimeException ignored) {
            }
        }
    }

    private record PendingAttachment(FileStorageService.StoredProtectedFile stored, ChatAttachmentKind kind) {}

    public record AttachmentDownloadResult(ChatMessageAttachment attachment, Resource resource) {}
}
