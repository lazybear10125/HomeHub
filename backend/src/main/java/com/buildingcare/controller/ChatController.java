package com.buildingcare.controller;

import com.buildingcare.common.ApiResponse;
import com.buildingcare.dto.chat.ChatDtos;
import com.buildingcare.entity.ChatMessageAttachment;
import com.buildingcare.security.SecurityUtils;
import com.buildingcare.service.ChatMessageService;
import com.buildingcare.service.ChatRoomService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/chat")
@PreAuthorize("isAuthenticated()")
@RequiredArgsConstructor
public class ChatController {

    private final ChatRoomService chatRoomService;
    private final ChatMessageService chatMessageService;

    @GetMapping("/rooms")
    public ApiResponse<List<ChatDtos.ChatRoomDto>> listMyRooms(
            @RequestParam(required = false) String keyword) {
        return ApiResponse.ok(chatRoomService.listMyRooms(SecurityUtils.getCurrentUserId(), keyword));
    }

    @GetMapping("/rooms/{roomId}")
    public ApiResponse<ChatDtos.ChatRoomDto> getRoom(@PathVariable Long roomId) {
        return ApiResponse.ok(chatRoomService.getRoomDetails(SecurityUtils.getCurrentUserId(), roomId));
    }

    @PatchMapping("/rooms/{roomId}")
    public ApiResponse<ChatDtos.ChatRoomDto> updateRoom(
            @PathVariable Long roomId,
            @Valid @RequestBody ChatDtos.UpdateRoomRequest request) {
        return ApiResponse.ok(
                "Đã cập nhật thông tin nhóm",
                chatRoomService.updateCustomGroup(SecurityUtils.getCurrentUserId(), roomId, request)
        );
    }

    @PostMapping(value = "/rooms/{roomId}/avatar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<ChatDtos.ChatRoomDto> updateRoomAvatar(
            @PathVariable Long roomId,
            @RequestPart("file") MultipartFile file) {
        return ApiResponse.ok(
                "Đã cập nhật ảnh đại diện nhóm",
                chatRoomService.updateGroupAvatar(SecurityUtils.getCurrentUserId(), roomId, file)
        );
    }

    @PatchMapping("/rooms/{roomId}/mute")
    public ApiResponse<ChatDtos.ChatRoomDto> muteRoom(
            @PathVariable Long roomId,
            @RequestBody ChatDtos.MuteRoomRequest request) {
        boolean muted = request != null && request.isMuted();
        return ApiResponse.ok(
                muted ? "Đã tắt thông báo nhóm" : "Đã bật thông báo nhóm",
                chatRoomService.setRoomMuted(SecurityUtils.getCurrentUserId(), roomId, muted)
        );
    }

    @GetMapping("/rooms/{roomId}/members")
    public ApiResponse<List<ChatDtos.ChatMemberDto>> listRoomMembers(@PathVariable Long roomId) {
        return ApiResponse.ok(chatRoomService.listRoomMembers(SecurityUtils.getCurrentUserId(), roomId));
    }

    @GetMapping("/rooms/{roomId}/banned")
    public ApiResponse<List<ChatDtos.ChatMemberDto>> listBannedMembers(@PathVariable Long roomId) {
        return ApiResponse.ok(chatRoomService.listBannedMembers(SecurityUtils.getCurrentUserId(), roomId));
    }

    @GetMapping("/users")
    public ApiResponse<List<ChatDtos.ChatUserSummaryDto>> searchUsers(
            @RequestParam(required = false) String keyword) {
        return ApiResponse.ok(chatRoomService.searchAvailableUsers(SecurityUtils.getCurrentUserId(), keyword));
    }

    @GetMapping("/blocks")
    public ApiResponse<List<ChatDtos.ChatUserBlockDto>> listBlockedUsers() {
        return ApiResponse.ok(chatRoomService.listBlockedUsers(SecurityUtils.getCurrentUserId()));
    }

    @PostMapping("/users/{targetUserId}/block")
    public ApiResponse<Void> blockUser(
            @PathVariable Long targetUserId,
            @RequestBody(required = false) ChatDtos.BlockUserRequest request) {
        chatRoomService.blockUser(
                SecurityUtils.getCurrentUserId(),
                targetUserId,
                request != null ? request.getReason() : null
        );
        return ApiResponse.ok("Đã chặn người dùng", null);
    }

    @DeleteMapping("/users/{targetUserId}/block")
    public ApiResponse<Void> unblockUser(@PathVariable Long targetUserId) {
        chatRoomService.unblockUser(SecurityUtils.getCurrentUserId(), targetUserId);
        return ApiResponse.ok("Đã bỏ chặn người dùng", null);
    }

    @PostMapping("/rooms/direct")
    public ApiResponse<ChatDtos.ChatRoomDto> createOrGetDirectRoom(
            @Valid @RequestBody ChatDtos.CreateDirectRoomRequest request) {
        return ApiResponse.ok(
                "Đã mở hội thoại riêng",
                chatRoomService.createOrGetDirectRoom(SecurityUtils.getCurrentUserId(), request.getTargetUserId())
        );
    }

    @PostMapping("/rooms/groups")
    public ApiResponse<ChatDtos.ChatRoomDto> createCustomGroup(
            @Valid @RequestBody ChatDtos.CreateCustomGroupRequest request) {
        return ApiResponse.ok(
                "Đã tạo nhóm chat mới",
                chatRoomService.createCustomGroup(SecurityUtils.getCurrentUserId(), request)
        );
    }

    @PostMapping("/rooms/{roomId}/members")
    public ApiResponse<List<ChatDtos.ChatMemberDto>> addGroupMembers(
            @PathVariable Long roomId,
            @Valid @RequestBody ChatDtos.AddRoomMembersRequest request) {
        return ApiResponse.ok(
                "Đã cập nhật thành viên nhóm",
                chatRoomService.addMembersToCustomGroup(SecurityUtils.getCurrentUserId(), roomId, request.getUserIds())
        );
    }

    @PatchMapping("/rooms/{roomId}/members/{userId}/role")
    public ApiResponse<List<ChatDtos.ChatMemberDto>> updateMemberRole(
            @PathVariable Long roomId,
            @PathVariable Long userId,
            @Valid @RequestBody ChatDtos.UpdateMemberRoleRequest request) {
        return ApiResponse.ok(
                "Đã cập nhật phân quyền thành viên",
                chatRoomService.updateMemberRole(SecurityUtils.getCurrentUserId(), roomId, userId, request.getMemberRole())
        );
    }

    @DeleteMapping("/rooms/{roomId}/members/{userId}")
    public ApiResponse<Void> removeGroupMember(
            @PathVariable Long roomId,
            @PathVariable Long userId) {
        chatRoomService.removeMemberFromCustomGroup(SecurityUtils.getCurrentUserId(), roomId, userId);
        return ApiResponse.ok("Đã xóa thành viên khỏi nhóm", null);
    }

    @PostMapping("/rooms/{roomId}/members/{userId}/ban")
    public ApiResponse<Void> banGroupMember(
            @PathVariable Long roomId,
            @PathVariable Long userId,
            @RequestBody(required = false) ChatDtos.RestrictMemberRequest request) {
        chatRoomService.banMemberFromGroup(
                SecurityUtils.getCurrentUserId(),
                roomId,
                userId,
                request != null ? request.getReason() : null
        );
        return ApiResponse.ok("Đã chặn thành viên khỏi nhóm", null);
    }

    @PostMapping("/rooms/{roomId}/members/{userId}/unban")
    public ApiResponse<Void> unbanGroupMember(
            @PathVariable Long roomId,
            @PathVariable Long userId) {
        chatRoomService.unbanMemberFromGroup(SecurityUtils.getCurrentUserId(), roomId, userId);
        return ApiResponse.ok("Đã gỡ chặn thành viên", null);
    }

    @PostMapping("/rooms/{roomId}/members/{userId}/restrict")
    public ApiResponse<ChatDtos.ChatMemberDto> restrictMember(
            @PathVariable Long roomId,
            @PathVariable Long userId,
            @RequestBody(required = false) ChatDtos.RestrictMemberRequest request) {
        return ApiResponse.ok(
                "Đã hạn chế quyền gửi tin nhắn của thành viên",
                chatRoomService.restrictMemberInRoom(
                        SecurityUtils.getCurrentUserId(),
                        roomId,
                        userId,
                        true,
                        request != null ? request.getReason() : null
                )
        );
    }

    @PostMapping("/rooms/{roomId}/members/{userId}/unrestrict")
    public ApiResponse<ChatDtos.ChatMemberDto> unrestrictMember(
            @PathVariable Long roomId,
            @PathVariable Long userId) {
        return ApiResponse.ok(
                "Đã khôi phục quyền gửi tin nhắn cho thành viên",
                chatRoomService.restrictMemberInRoom(SecurityUtils.getCurrentUserId(), roomId, userId, false, null)
        );
    }

    @PostMapping("/rooms/{roomId}/leave")
    public ApiResponse<Void> leaveGroup(@PathVariable Long roomId) {
        chatRoomService.leaveCustomGroup(SecurityUtils.getCurrentUserId(), roomId);
        return ApiResponse.ok("Đã rời khỏi nhóm chat", null);
    }

    @GetMapping("/rooms/{roomId}/messages")
    public ApiResponse<ChatDtos.ChatMessagePageDto> getMessages(
            @PathVariable Long roomId,
            @RequestParam(required = false) Long beforeId,
            @RequestParam(required = false, defaultValue = "30") Integer size) {
        return ApiResponse.ok(chatMessageService.getMessages(SecurityUtils.getCurrentUserId(), roomId, beforeId, size));
    }

    @PostMapping("/rooms/{roomId}/messages")
    public ApiResponse<ChatDtos.ChatMessageDto> sendTextMessage(
            @PathVariable Long roomId,
            @Valid @RequestBody ChatDtos.SendChatMessageRequest request) {
        return ApiResponse.ok(
                chatMessageService.sendMessage(SecurityUtils.getCurrentUserId(), roomId, request, null)
        );
    }

    @PostMapping(value = "/rooms/{roomId}/messages/multipart", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<ChatDtos.ChatMessageDto> sendMessageWithFiles(
            @PathVariable Long roomId,
            @RequestParam(required = false) String content,
            @RequestParam(required = false) Long replyToMessageId,
            @RequestParam(required = false) String clientMessageId,
            @RequestPart(value = "files", required = false) List<MultipartFile> files) {
        ChatDtos.SendChatMessageRequest req = new ChatDtos.SendChatMessageRequest(content, replyToMessageId, clientMessageId);
        return ApiResponse.ok(
                chatMessageService.sendMessage(SecurityUtils.getCurrentUserId(), roomId, req, files)
        );
    }

    @PutMapping("/rooms/{roomId}/messages/{messageId}")
    public ApiResponse<ChatDtos.ChatMessageDto> editMessage(
            @PathVariable Long roomId,
            @PathVariable Long messageId,
            @Valid @RequestBody ChatDtos.EditChatMessageRequest request) {
        return ApiResponse.ok(
                "Đã chỉnh sửa tin nhắn",
                chatMessageService.editMessage(SecurityUtils.getCurrentUserId(), roomId, messageId, request)
        );
    }

    @DeleteMapping("/rooms/{roomId}/messages/{messageId}")
    public ApiResponse<Void> deleteMessage(
            @PathVariable Long roomId,
            @PathVariable Long messageId) {
        chatMessageService.deleteMessage(SecurityUtils.getCurrentUserId(), roomId, messageId);
        return ApiResponse.ok("Đã xóa tin nhắn", null);
    }

    @PostMapping("/rooms/{roomId}/read")
    public ApiResponse<Void> markRoomRead(
            @PathVariable Long roomId,
            @RequestBody(required = false) ChatDtos.MarkRoomReadRequest request) {
        Long lastReadId = request != null ? request.getLastReadMessageId() : null;
        chatMessageService.markRoomRead(SecurityUtils.getCurrentUserId(), roomId, lastReadId);
        return ApiResponse.ok("Đã đánh dấu đã đọc", null);
    }

    @PostMapping("/rooms/{roomId}/unread")
    public ApiResponse<Map<String, Object>> markRoomUnread(
            @PathVariable Long roomId,
            @RequestBody(required = false) ChatDtos.MarkRoomReadRequest request) {
        Long fromMessageId = request != null ? request.getLastReadMessageId() : null;
        long unreadCount = chatMessageService.markRoomUnread(SecurityUtils.getCurrentUserId(), roomId, fromMessageId);
        return ApiResponse.ok("Đã đánh dấu chưa đọc", Map.of("unreadCount", unreadCount));
    }

    @PostMapping("/rooms/{roomId}/messages/{messageId}/recall")
    public ApiResponse<ChatDtos.ChatMessageDto> recallMessage(
            @PathVariable Long roomId,
            @PathVariable Long messageId) {
        return ApiResponse.ok(
                "Đã thu hồi tin nhắn",
                chatMessageService.recallMessage(SecurityUtils.getCurrentUserId(), roomId, messageId)
        );
    }

    @GetMapping("/rooms/{roomId}/pins")
    public ApiResponse<List<ChatDtos.ChatPinnedMessageDto>> listPinnedMessages(@PathVariable Long roomId) {
        return ApiResponse.ok(chatMessageService.listPinnedMessages(SecurityUtils.getCurrentUserId(), roomId));
    }

    @PostMapping("/rooms/{roomId}/messages/{messageId}/pin")
    public ApiResponse<ChatDtos.ChatPinnedMessageDto> pinMessage(
            @PathVariable Long roomId,
            @PathVariable Long messageId) {
        return ApiResponse.ok(
                "Đã ghim tin nhắn",
                chatMessageService.pinMessage(SecurityUtils.getCurrentUserId(), roomId, messageId)
        );
    }

    @DeleteMapping("/rooms/{roomId}/messages/{messageId}/pin")
    public ApiResponse<Void> unpinMessage(
            @PathVariable Long roomId,
            @PathVariable Long messageId) {
        chatMessageService.unpinMessage(SecurityUtils.getCurrentUserId(), roomId, messageId);
        return ApiResponse.ok("Đã bỏ ghim tin nhắn", null);
    }

    @GetMapping("/attachments/{attachmentId}/download")
    public ResponseEntity<Resource> downloadAttachment(@PathVariable Long attachmentId) {
        ChatMessageService.AttachmentDownloadResult result =
                chatMessageService.loadAttachmentForDownload(SecurityUtils.getCurrentUserId(), attachmentId);
        ChatMessageAttachment att = result.attachment();

        MediaType mediaType;
        try {
            mediaType = MediaType.parseMediaType(att.getContentType());
        } catch (RuntimeException ex) {
            mediaType = MediaType.APPLICATION_OCTET_STREAM;
        }

        boolean isInlinePreviewable = mediaType.getType().equalsIgnoreCase("image")
                || MediaType.APPLICATION_PDF.equalsTypeAndSubtype(mediaType);
        ContentDisposition disposition = (isInlinePreviewable ? ContentDisposition.inline() : ContentDisposition.attachment())
                .filename(att.getFileName(), StandardCharsets.UTF_8)
                .build();

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .header("X-Content-Type-Options", "nosniff")
                .contentType(mediaType)
                .body(result.resource());
    }
}
