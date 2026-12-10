package com.buildingcare.service;

import com.buildingcare.dto.chat.ChatDtos;
import com.buildingcare.entity.ChatMember;
import com.buildingcare.entity.ChatRoom;
import com.buildingcare.entity.ChatUserBlock;
import com.buildingcare.entity.User;
import com.buildingcare.entity.UserRole;
import com.buildingcare.entity.enums.ChatMemberRole;
import com.buildingcare.entity.enums.ChatRoomType;
import com.buildingcare.entity.enums.NotificationType;
import com.buildingcare.entity.enums.RoleCode;
import com.buildingcare.entity.enums.UserStatus;
import com.buildingcare.exception.BusinessException;
import com.buildingcare.exception.ForbiddenException;
import com.buildingcare.exception.ResourceNotFoundException;
import com.buildingcare.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class ChatRoomService {

    private final ChatRoomRepository chatRoomRepository;
    private final ChatMemberRepository chatMemberRepository;
    private final ChatMessageRepository chatMessageRepository;
    private final ChatPinnedMessageRepository chatPinnedMessageRepository;
    private final ChatUserBlockRepository chatUserBlockRepository;
    private final UserRepository userRepository;
    private final ChatMembershipSyncService chatMembershipSyncService;
    private final ChatPresenceService chatPresenceService;
    private final FileStorageService fileStorageService;
    private final NotificationService notificationService;
    private final SimpMessagingTemplate messagingTemplate;

    @Transactional
    public List<ChatDtos.ChatRoomDto> listMyRooms(Long currentUserId, String keyword) {
        chatMembershipSyncService.syncUserDefaultMemberships(currentUserId);

        List<ChatRoom> rooms = chatRoomRepository.findActiveRoomsForUser(currentUserId);
        if (rooms.isEmpty()) {
            return List.of();
        }

        List<ChatMember> myMemberships = chatMemberRepository.findActiveWithRoomsByUserId(currentUserId);
        Map<Long, ChatMember> myMemberByRoomId = new HashMap<>();
        for (ChatMember m : myMemberships) {
            myMemberByRoomId.put(m.getRoom().getId(), m);
        }

        List<Long> roomIds = rooms.stream().map(ChatRoom::getId).toList();
        Map<Long, Long> memberCountMap = new HashMap<>();
        for (Object[] row : chatMemberRepository.countActiveMembersByRoomIds(roomIds)) {
            memberCountMap.put(((Number) row[0]).longValue(), ((Number) row[1]).longValue());
        }

        String normalizedKeyword = keyword == null ? "" : keyword.trim().toLowerCase(Locale.ROOT);
        List<ChatDtos.ChatRoomDto> result = new ArrayList<>();

        for (ChatRoom room : rooms) {
            ChatMember myMember = myMemberByRoomId.get(room.getId());
            if (myMember == null) {
                continue;
            }
            ChatDtos.ChatRoomDto dto = toRoomDto(
                    room,
                    myMember,
                    currentUserId,
                    memberCountMap.getOrDefault(room.getId(), 0L)
            );
            if (!normalizedKeyword.isEmpty() && !matchesRoomKeyword(dto, normalizedKeyword)) {
                continue;
            }
            result.add(dto);
        }

        result.sort((a, b) -> {
            if (a.getLastMessageAt() != null && b.getLastMessageAt() != null) {
                return b.getLastMessageAt().compareTo(a.getLastMessageAt());
            }
            if (a.getLastMessageAt() != null) return -1;
            if (b.getLastMessageAt() != null) return 1;
            int rankDiff = Integer.compare(roomSortRank(a.getRoomType()), roomSortRank(b.getRoomType()));
            if (rankDiff != 0) return rankDiff;
            if (a.getFloorNumber() != null && b.getFloorNumber() != null) {
                return Integer.compare(a.getFloorNumber(), b.getFloorNumber());
            }
            return Long.compare(a.getId(), b.getId());
        });

        return result;
    }

    @Transactional(readOnly = true)
    public ChatDtos.ChatRoomDto getRoomDetails(Long currentUserId, Long roomId) {
        ChatMember myMember = requireActiveMembership(roomId, currentUserId);
        ChatRoom room = myMember.getRoom();
        long count = chatMemberRepository.countByRoomIdAndActiveTrue(roomId);
        return toRoomDto(room, myMember, currentUserId, count);
    }

    @Transactional(readOnly = true)
    public List<ChatDtos.ChatMemberDto> listRoomMembers(Long currentUserId, Long roomId) {
        requireActiveMembership(roomId, currentUserId);
        return chatMemberRepository.findActiveWithUsersByRoomId(roomId).stream()
                .map(this::toMemberDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ChatDtos.ChatMemberDto> listBannedMembers(Long currentUserId, Long roomId) {
        ChatMember requester = requireActiveMembership(roomId, currentUserId);
        requireGroupModerator(requester, requester.getRoom());
        return chatMemberRepository.findBannedWithUsersByRoomId(roomId).stream()
                .map(this::toMemberDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ChatDtos.ChatUserSummaryDto> searchAvailableUsers(Long currentUserId, String keyword) {
        return userRepository.searchUsers(keyword, UserStatus.ACTIVE, null, PageRequest.of(0, 30))
                .getContent()
                .stream()
                .filter(u -> u.getDeletedAt() == null && !Objects.equals(u.getId(), currentUserId))
                .map(u -> userRepository.findByIdWithRoles(u.getId()).orElse(u))
                .map(this::toUserSummary)
                .toList();
    }

    @Transactional
    public ChatDtos.ChatRoomDto createOrGetDirectRoom(Long currentUserId, Long targetUserId) {
        if (targetUserId == null || Objects.equals(currentUserId, targetUserId)) {
            throw new BusinessException("Không thể tạo hội thoại 1-1 với chính bạn");
        }
        User currentUser = loadActiveUser(currentUserId);
        User targetUser = loadActiveUser(targetUserId);

        long minId = Math.min(currentUser.getId(), targetUser.getId());
        long maxId = Math.max(currentUser.getId(), targetUser.getId());
        String roomCode = "DM_" + minId + "_" + maxId;

        ChatRoom room = chatRoomRepository.findByRoomCode(roomCode).orElseGet(() ->
                chatRoomRepository.save(ChatRoom.builder()
                        .roomCode(roomCode)
                        .name(currentUser.getFullName() + " & " + targetUser.getFullName())
                        .description("Trò chuyện riêng tư 1-1")
                        .roomType(ChatRoomType.DIRECT)
                        .systemDefault(false)
                        .privateRoom(true)
                        .createdByUserId(currentUserId)
                        .build())
        );

        ChatMember myMember = ensureManualMember(room, currentUser, ChatMemberRole.MEMBER, false);
        ensureManualMember(room, targetUser, ChatMemberRole.MEMBER, false);

        notifyRoomUpdatedToUser(targetUser.getUsername(), room.getId());

        long count = chatMemberRepository.countByRoomIdAndActiveTrue(room.getId());
        return toRoomDto(room, myMember, currentUserId, count);
    }

    @Transactional
    public ChatDtos.ChatRoomDto createCustomGroup(Long currentUserId, ChatDtos.CreateCustomGroupRequest req) {
        User creator = loadActiveUser(currentUserId);
        String name = sanitizeRoomText(req.getName());
        if (name.isEmpty()) {
            throw new BusinessException("Tên nhóm không được để trống");
        }
        String description = req.getDescription() != null ? sanitizeRoomText(req.getDescription()) : null;
        if (description != null && description.isEmpty()) {
            description = null;
        }

        String roomCode = "GROUP_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        ChatRoom room = chatRoomRepository.save(ChatRoom.builder()
                .roomCode(roomCode)
                .name(name)
                .description(description)
                .roomType(ChatRoomType.CUSTOM_GROUP)
                .systemDefault(false)
                .privateRoom(true)
                .createdByUserId(currentUserId)
                .build());

        ChatMember ownerMember = ensureManualMember(room, creator, ChatMemberRole.OWNER, false);

        if (req.getMemberUserIds() != null) {
            Set<Long> uniqueIds = new LinkedHashSet<>(req.getMemberUserIds());
            uniqueIds.remove(currentUserId);
            for (Long memberId : uniqueIds) {
                if (memberId == null) continue;
                User target = loadActiveUser(memberId);
                ensureManualMember(room, target, ChatMemberRole.MEMBER, false);
                notifyRoomUpdatedToUser(target.getUsername(), room.getId());
                notifyAddedToGroup(target, creator, room);
            }
        }

        long count = chatMemberRepository.countByRoomIdAndActiveTrue(room.getId());
        return toRoomDto(room, ownerMember, currentUserId, count);
    }

    @Transactional
    public ChatDtos.ChatRoomDto updateCustomGroup(Long currentUserId, Long roomId, ChatDtos.UpdateRoomRequest req) {
        ChatMember requester = requireActiveMembership(roomId, currentUserId);
        ChatRoom room = requester.getRoom();
        if (!canEditRoomInfo(room, requester)) {
            throw new ForbiddenException("Bạn không có quyền chỉnh sửa thông tin nhóm chat này");
        }
        String name = sanitizeRoomText(req.getName());
        if (name.isEmpty()) {
            throw new BusinessException("Tên nhóm không được để trống");
        }
        String description = req.getDescription() != null ? sanitizeRoomText(req.getDescription()) : null;
        room.setName(name);
        room.setDescription(description != null && !description.isEmpty() ? description : null);
        chatRoomRepository.save(room);

        broadcastRoomUpdated(roomId);
        long count = chatMemberRepository.countByRoomIdAndActiveTrue(roomId);
        return toRoomDto(room, requester, currentUserId, count);
    }

    @Transactional
    public ChatDtos.ChatRoomDto updateGroupAvatar(Long currentUserId, Long roomId, MultipartFile file) {
        ChatMember requester = requireActiveMembership(roomId, currentUserId);
        ChatRoom room = requester.getRoom();
        if (!canEditRoomInfo(room, requester)) {
            throw new ForbiddenException("Bạn không có quyền đổi ảnh đại diện nhóm chat này");
        }
        FileStorageService.StoredFile stored = fileStorageService.storeImage(file);
        room.setAvatarUrl(stored.url());
        chatRoomRepository.save(room);

        broadcastRoomUpdated(roomId);
        long count = chatMemberRepository.countByRoomIdAndActiveTrue(roomId);
        return toRoomDto(room, requester, currentUserId, count);
    }

    @Transactional
    public List<ChatDtos.ChatMemberDto> addMembersToCustomGroup(Long currentUserId,
                                                                Long roomId,
                                                                List<Long> userIds) {
        ChatMember requester = requireActiveMembership(roomId, currentUserId);
        ChatRoom room = requester.getRoom();
        if (room.getRoomType() != ChatRoomType.CUSTOM_GROUP || room.isSystemDefault()) {
            throw new ForbiddenException("Không thể thêm thành viên thủ công vào nhóm mặc định hoặc chat 1-1");
        }
        if (requester.getMemberRole() != ChatMemberRole.OWNER && requester.getMemberRole() != ChatMemberRole.ADMIN) {
            throw new ForbiddenException("Chỉ trưởng nhóm hoặc quản trị viên nhóm mới có quyền thêm thành viên");
        }

        Set<Long> uniqueIds = new LinkedHashSet<>(userIds == null ? List.of() : userIds);
        for (Long targetId : uniqueIds) {
            if (targetId == null || Objects.equals(targetId, currentUserId)) {
                continue;
            }
            User targetUser = loadActiveUser(targetId);
            Optional<ChatMember> existingOpt = chatMemberRepository.findByRoomIdAndUserId(roomId, targetId);
            boolean wasActive = existingOpt.isPresent() && existingOpt.get().isActive();
            if (existingOpt.isPresent() && existingOpt.get().isBanned()) {
                throw new ForbiddenException("Thành viên " + targetUser.getFullName() + " đang bị chặn khỏi nhóm. Vui lòng gỡ chặn trước.");
            }
            ensureManualMember(room, targetUser, ChatMemberRole.MEMBER, false);
            notifyRoomUpdatedToUser(targetUser.getUsername(), room.getId());
            if (!wasActive) {
                notifyAddedToGroup(targetUser, requester.getUser(), room);
            }
        }

        broadcastRoomUpdated(roomId);
        return listRoomMembers(currentUserId, roomId);
    }

    @Transactional
    public List<ChatDtos.ChatMemberDto> updateMemberRole(Long currentUserId,
                                                         Long roomId,
                                                         Long targetUserId,
                                                         ChatMemberRole newRole) {
        ChatMember requester = requireActiveMembership(roomId, currentUserId);
        ChatRoom room = requester.getRoom();
        if (room.getRoomType() != ChatRoomType.CUSTOM_GROUP || room.isSystemDefault()) {
            throw new ForbiddenException("Chỉ hỗ trợ phân quyền trong nhóm riêng");
        }
        if (requester.getMemberRole() != ChatMemberRole.OWNER) {
            throw new ForbiddenException("Chỉ trưởng nhóm mới có quyền phân quyền thành viên");
        }
        if (Objects.equals(currentUserId, targetUserId)) {
            throw new BusinessException("Không thể tự thay đổi vai trò của chính mình");
        }
        ChatMember targetMember = chatMemberRepository.findByRoomIdAndUserIdAndActiveTrue(roomId, targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Thành viên không tồn tại trong nhóm"));

        if (newRole == ChatMemberRole.OWNER) {
            requester.setMemberRole(ChatMemberRole.ADMIN);
            targetMember.setMemberRole(ChatMemberRole.OWNER);
            chatMemberRepository.save(requester);
            chatMemberRepository.save(targetMember);
        } else {
            targetMember.setMemberRole(newRole);
            chatMemberRepository.save(targetMember);
        }

        broadcastRoomUpdated(roomId);
        notifyRoomUpdatedToUser(targetMember.getUser().getUsername(), roomId);
        return listRoomMembers(currentUserId, roomId);
    }

    @Transactional
    public void removeMemberFromCustomGroup(Long currentUserId, Long roomId, Long targetUserId) {
        ChatMember requester = requireActiveMembership(roomId, currentUserId);
        ChatRoom room = requester.getRoom();
        if (room.getRoomType() != ChatRoomType.CUSTOM_GROUP || room.isSystemDefault()) {
            throw new ForbiddenException("Không thể xóa thành viên khỏi nhóm mặc định hoặc chat 1-1");
        }
        if (Objects.equals(currentUserId, targetUserId)) {
            leaveCustomGroup(currentUserId, roomId);
            return;
        }
        requireGroupModerator(requester, room);

        ChatMember targetMember = chatMemberRepository.findByRoomIdAndUserIdAndActiveTrue(roomId, targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Thành viên không tồn tại trong nhóm"));
        if (targetMember.getMemberRole() == ChatMemberRole.OWNER) {
            throw new ForbiddenException("Không thể xóa trưởng nhóm");
        }
        if (requester.getMemberRole() == ChatMemberRole.ADMIN && targetMember.getMemberRole() == ChatMemberRole.ADMIN) {
            throw new ForbiddenException("Quản trị viên nhóm không thể xóa quản trị viên khác");
        }
        targetMember.setActive(false);
        chatMemberRepository.save(targetMember);
        notifyRoomUpdatedToUser(targetMember.getUser().getUsername(), roomId);
        broadcastRoomUpdated(roomId);
    }

    @Transactional
    public void banMemberFromGroup(Long currentUserId, Long roomId, Long targetUserId, String reason) {
        ChatMember requester = requireActiveMembership(roomId, currentUserId);
        ChatRoom room = requester.getRoom();
        if (room.getRoomType() != ChatRoomType.CUSTOM_GROUP || room.isSystemDefault()) {
            throw new ForbiddenException("Chỉ hỗ trợ chặn rời nhóm trong nhóm riêng. Đối với nhóm cộng đồng/tầng, hãy dùng chức năng hạn chế gửi tin.");
        }
        if (Objects.equals(currentUserId, targetUserId)) {
            throw new BusinessException("Không thể tự chặn chính mình");
        }
        requireGroupModerator(requester, room);

        ChatMember targetMember = chatMemberRepository.findByRoomIdAndUserId(roomId, targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Thành viên không tồn tại trong nhóm"));
        if (targetMember.getMemberRole() == ChatMemberRole.OWNER) {
            throw new ForbiddenException("Không thể chặn trưởng nhóm");
        }
        if (requester.getMemberRole() == ChatMemberRole.ADMIN && targetMember.getMemberRole() == ChatMemberRole.ADMIN) {
            throw new ForbiddenException("Quản trị viên nhóm không thể chặn quản trị viên khác");
        }
        targetMember.setActive(false);
        targetMember.setBanned(true);
        targetMember.setRestricted(true);
        targetMember.setRestrictedReason(reason != null && !reason.isBlank() ? reason.trim() : "Vi phạm quy định nhóm");
        targetMember.setRestrictedByUserId(currentUserId);
        targetMember.setRestrictedAt(LocalDateTime.now());
        chatMemberRepository.save(targetMember);

        notifyRoomUpdatedToUser(targetMember.getUser().getUsername(), roomId);
        broadcastRoomUpdated(roomId);
    }

    @Transactional
    public void unbanMemberFromGroup(Long currentUserId, Long roomId, Long targetUserId) {
        ChatMember requester = requireActiveMembership(roomId, currentUserId);
        ChatRoom room = requester.getRoom();
        requireGroupModerator(requester, room);

        ChatMember targetMember = chatMemberRepository.findByRoomIdAndUserId(roomId, targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy hồ sơ thành viên"));
        targetMember.setBanned(false);
        targetMember.setRestricted(false);
        targetMember.setRestrictedReason(null);
        targetMember.setRestrictedByUserId(null);
        targetMember.setRestrictedAt(null);
        chatMemberRepository.save(targetMember);
    }

    @Transactional
    public ChatDtos.ChatMemberDto restrictMemberInRoom(Long currentUserId,
                                                       Long roomId,
                                                       Long targetUserId,
                                                       boolean restrict,
                                                       String reason) {
        ChatMember requester = requireActiveMembership(roomId, currentUserId);
        ChatRoom room = requester.getRoom();
        if (room.getRoomType() == ChatRoomType.DIRECT) {
            throw new BusinessException("Đối với chat 1-1, vui lòng dùng chức năng Chặn người dùng");
        }
        if (!canModerateRoom(room, requester)) {
            throw new ForbiddenException("Bạn không có quyền xử lý vi phạm trong phòng chat này");
        }
        if (Objects.equals(currentUserId, targetUserId)) {
            throw new BusinessException("Không thể tự hạn chế chính mình");
        }
        ChatMember targetMember = chatMemberRepository.findByRoomIdAndUserIdAndActiveTrue(roomId, targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Thành viên không tồn tại trong phòng chat"));

        if (targetMember.getMemberRole() == ChatMemberRole.OWNER) {
            throw new ForbiddenException("Không thể hạn chế trưởng nhóm");
        }
        if (room.isSystemDefault() && hasManagementSystemRole(targetMember.getUser())) {
            throw new ForbiddenException("Không thể hạn chế tài khoản Ban quản lý");
        }

        targetMember.setRestricted(restrict);
        if (restrict) {
            targetMember.setRestrictedReason(reason != null && !reason.isBlank() ? reason.trim() : "Tạm khóa quyền gửi tin do vi phạm quy tắc");
            targetMember.setRestrictedByUserId(currentUserId);
            targetMember.setRestrictedAt(LocalDateTime.now());
        } else {
            targetMember.setRestrictedReason(null);
            targetMember.setRestrictedByUserId(null);
            targetMember.setRestrictedAt(null);
        }
        chatMemberRepository.save(targetMember);

        notifyRoomUpdatedToUser(targetMember.getUser().getUsername(), roomId);
        broadcastRoomUpdated(roomId);
        return toMemberDto(targetMember);
    }

    @Transactional
    public void blockUser(Long currentUserId, Long targetUserId, String reason) {
        if (targetUserId == null || Objects.equals(currentUserId, targetUserId)) {
            throw new BusinessException("Không thể chặn chính bạn");
        }
        User blocker = loadActiveUser(currentUserId);
        User target = loadActiveUser(targetUserId);

        if (!chatUserBlockRepository.existsByBlockerUserIdAndBlockedUserId(currentUserId, targetUserId)) {
            chatUserBlockRepository.save(ChatUserBlock.builder()
                    .blockerUser(blocker)
                    .blockedUser(target)
                    .reason(reason != null && !reason.isBlank() ? reason.trim() : null)
                    .build());
        }
        notifyDirectRoomIfExists(currentUserId, targetUserId, blocker.getUsername(), target.getUsername());
    }

    @Transactional
    public void unblockUser(Long currentUserId, Long targetUserId) {
        if (targetUserId == null) {
            return;
        }
        User currentUser = loadActiveUser(currentUserId);
        User targetUser = loadActiveUser(targetUserId);
        chatUserBlockRepository.findByBlockerUserIdAndBlockedUserId(currentUserId, targetUserId)
                .ifPresent(chatUserBlockRepository::delete);
        notifyDirectRoomIfExists(currentUserId, targetUserId, currentUser.getUsername(), targetUser.getUsername());
    }

    @Transactional(readOnly = true)
    public List<ChatDtos.ChatUserBlockDto> listBlockedUsers(Long currentUserId) {
        return chatUserBlockRepository.findByBlockerUserIdWithBlockedUser(currentUserId).stream()
                .map(b -> ChatDtos.ChatUserBlockDto.builder()
                        .userId(b.getBlockedUser().getId())
                        .username(b.getBlockedUser().getUsername())
                        .fullName(b.getBlockedUser().getFullName())
                        .avatarUrl(b.getBlockedUser().getAvatarUrl())
                        .reason(b.getReason())
                        .createdAt(b.getCreatedAt())
                        .build())
                .toList();
    }

    @Transactional
    public ChatDtos.ChatRoomDto setRoomMuted(Long currentUserId, Long roomId, boolean muted) {
        ChatMember myMember = requireActiveMembership(roomId, currentUserId);
        myMember.setMuted(muted);
        chatMemberRepository.save(myMember);
        long count = chatMemberRepository.countByRoomIdAndActiveTrue(roomId);
        return toRoomDto(myMember.getRoom(), myMember, currentUserId, count);
    }

    @Transactional
    public void leaveCustomGroup(Long currentUserId, Long roomId) {
        ChatMember requester = requireActiveMembership(roomId, currentUserId);
        ChatRoom room = requester.getRoom();
        if (room.getRoomType() != ChatRoomType.CUSTOM_GROUP || room.isSystemDefault()) {
            throw new ForbiddenException("Không thể rời khỏi nhóm hệ thống hoặc hội thoại 1-1");
        }
        requester.setActive(false);
        chatMemberRepository.save(requester);

        if (requester.getMemberRole() == ChatMemberRole.OWNER) {
            List<ChatMember> remaining = chatMemberRepository.findActiveWithUsersByRoomId(roomId);
            if (!remaining.isEmpty()) {
                ChatMember nextOwner = remaining.stream()
                        .filter(m -> m.getMemberRole() == ChatMemberRole.ADMIN)
                        .findFirst()
                        .orElse(remaining.get(0));
                nextOwner.setMemberRole(ChatMemberRole.OWNER);
                chatMemberRepository.save(nextOwner);
            }
        }
        broadcastRoomUpdated(roomId);
    }

    @Transactional(readOnly = true)
    public ChatMember requireActiveMembership(Long roomId, Long userId) {
        if (roomId == null || userId == null) {
            throw new ForbiddenException("Bạn không có quyền truy cập phòng chat này");
        }
        ChatMember member = chatMemberRepository.findByRoomIdAndUserIdAndActiveTrue(roomId, userId)
                .orElseThrow(() -> new ForbiddenException("Bạn không phải thành viên của phòng chat này"));
        if (member.isBanned()) {
            throw new ForbiddenException("Bạn đã bị chặn khỏi phòng chat này");
        }
        return member;
    }

    @Transactional(readOnly = true)
    public boolean isActiveMember(Long roomId, Long userId) {
        return roomId != null && userId != null && chatMemberRepository.existsByRoomIdAndUserIdAndActiveTrue(roomId, userId);
    }

    private ChatMember ensureManualMember(ChatRoom room, User user, ChatMemberRole desiredRole, boolean forceReactivate) {
        Optional<ChatMember> existingOpt = chatMemberRepository.findByRoomIdAndUserId(room.getId(), user.getId());
        if (existingOpt.isPresent()) {
            ChatMember existing = existingOpt.get();
            if (existing.isBanned() && !forceReactivate) {
                throw new ForbiddenException("Người dùng đã bị chặn khỏi nhóm này");
            }
            if (!existing.isActive()) {
                existing.setActive(true);
                existing.setBanned(false);
                existing.setMemberRole(desiredRole);
                existing.setAutoManaged(false);
                return chatMemberRepository.save(existing);
            }
            return existing;
        }
        return chatMemberRepository.save(ChatMember.builder()
                .room(room)
                .user(user)
                .memberRole(desiredRole)
                .active(true)
                .autoManaged(false)
                .muted(false)
                .build());
    }

    private void requireGroupModerator(ChatMember requester, ChatRoom room) {
        if (room.getRoomType() != ChatRoomType.CUSTOM_GROUP || room.isSystemDefault()) {
            throw new ForbiddenException("Thao tác này chỉ áp dụng cho nhóm riêng");
        }
        if (requester.getMemberRole() != ChatMemberRole.OWNER && requester.getMemberRole() != ChatMemberRole.ADMIN) {
            throw new ForbiddenException("Chỉ trưởng nhóm hoặc quản trị viên nhóm mới có quyền thực hiện");
        }
    }

    private boolean canEditRoomInfo(ChatRoom room, ChatMember requester) {
        if (room.getRoomType() == ChatRoomType.DIRECT) {
            return false;
        }
        if (room.getRoomType() == ChatRoomType.CUSTOM_GROUP) {
            return requester.getMemberRole() == ChatMemberRole.OWNER || requester.getMemberRole() == ChatMemberRole.ADMIN;
        }
        return hasManagementSystemRole(requester.getUser());
    }

    private boolean canModerateRoom(ChatRoom room, ChatMember requester) {
        if (room.getRoomType() == ChatRoomType.DIRECT) {
            return false;
        }
        if (room.getRoomType() == ChatRoomType.CUSTOM_GROUP) {
            return requester.getMemberRole() == ChatMemberRole.OWNER || requester.getMemberRole() == ChatMemberRole.ADMIN;
        }
        return hasManagementSystemRole(requester.getUser());
    }

    private boolean hasManagementSystemRole(User user) {
        List<RoleCode> roles = extractRoles(user);
        return roles.contains(RoleCode.ADMIN) || roles.contains(RoleCode.MANAGER);
    }

    private String sanitizeRoomText(String input) {
        if (input == null) return "";
        return input.replaceAll("[\\p{Cntrl}&&[^\n\r\t]]", "").trim();
    }

    private User loadActiveUser(Long userId) {
        User user = userRepository.findByIdWithRoles(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng ID " + userId));
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new BusinessException("Tài khoản người dùng hiện không hoạt động");
        }
        return user;
    }

    private ChatDtos.ChatRoomDto toRoomDto(ChatRoom room,
                                           ChatMember myMember,
                                           Long currentUserId,
                                           long memberCount) {
        long afterId = myMember.getLastReadMessageId() != null ? myMember.getLastReadMessageId() : 0L;
        long unreadCount = chatMessageRepository.countUnreadMessages(room.getId(), afterId, currentUserId);
        int pinnedCount = chatPinnedMessageRepository.findActivePinnedMessageIdsByRoomId(room.getId()).size();

        ChatDtos.ChatUserSummaryDto otherUser = null;
        String displayName = room.getName();
        String avatarUrl = room.getAvatarUrl();
        boolean blockedByMe = false;
        boolean blockedByOther = false;

        if (room.getRoomType() == ChatRoomType.DIRECT) {
            List<ChatMember> members = chatMemberRepository.findActiveWithUsersByRoomId(room.getId());
            for (ChatMember m : members) {
                if (!Objects.equals(m.getUser().getId(), currentUserId)) {
                    otherUser = toUserSummary(m.getUser());
                    displayName = m.getUser().getFullName();
                    if (avatarUrl == null || avatarUrl.isBlank()) {
                        avatarUrl = m.getUser().getAvatarUrl();
                    }
                    blockedByMe = chatUserBlockRepository.existsByBlockerUserIdAndBlockedUserId(currentUserId, m.getUser().getId());
                    blockedByOther = chatUserBlockRepository.existsByBlockerUserIdAndBlockedUserId(m.getUser().getId(), currentUserId);
                    break;
                }
            }
        }

        boolean isCustomGroup = room.getRoomType() == ChatRoomType.CUSTOM_GROUP && !room.isSystemDefault();
        boolean canManageMembers = isCustomGroup
                && (myMember.getMemberRole() == ChatMemberRole.OWNER || myMember.getMemberRole() == ChatMemberRole.ADMIN);

        return ChatDtos.ChatRoomDto.builder()
                .id(room.getId())
                .roomCode(room.getRoomCode())
                .name(displayName)
                .description(room.getDescription())
                .avatarUrl(avatarUrl)
                .roomType(room.getRoomType())
                .floorNumber(room.getFloorNumber())
                .systemDefault(room.isSystemDefault())
                .privateRoom(room.isPrivateRoom())
                .memberCount(memberCount)
                .unreadCount(unreadCount)
                .myRole(myMember.getMemberRole())
                .muted(myMember.isMuted())
                .restricted(myMember.isRestricted())
                .restrictedReason(myMember.getRestrictedReason())
                .blockedByMe(blockedByMe)
                .blockedByOther(blockedByOther)
                .otherUser(otherUser)
                .lastMessageId(room.getLastMessageId())
                .lastMessageSenderName(room.getLastMessageSenderName())
                .lastMessagePreview(room.getLastMessagePreview())
                .lastMessageAt(room.getLastMessageAt())
                .pinnedCount(pinnedCount)
                .canManageMembers(canManageMembers)
                .canEditRoom(canEditRoomInfo(room, myMember))
                .canModerate(canModerateRoom(room, myMember))
                .canLeave(isCustomGroup)
                .build();
    }

    public ChatDtos.ChatMemberDto toMemberDto(ChatMember member) {
        User u = member.getUser();
        List<RoleCode> roles = extractRoles(u);
        return ChatDtos.ChatMemberDto.builder()
                .userId(u.getId())
                .username(u.getUsername())
                .fullName(u.getFullName())
                .avatarUrl(u.getAvatarUrl())
                .primaryRole(pickPrimaryRole(roles))
                .roles(roles)
                .memberRole(member.getMemberRole())
                .autoManaged(member.isAutoManaged())
                .online(chatPresenceService.isUserOnline(u.getId()))
                .banned(member.isBanned())
                .restricted(member.isRestricted())
                .restrictedReason(member.getRestrictedReason())
                .joinedAt(member.getJoinedAt())
                .lastReadMessageId(member.getLastReadMessageId())
                .build();
    }

    public ChatDtos.ChatUserSummaryDto toUserSummary(User u) {
        List<RoleCode> roles = extractRoles(u);
        return ChatDtos.ChatUserSummaryDto.builder()
                .userId(u.getId())
                .username(u.getUsername())
                .fullName(u.getFullName())
                .avatarUrl(u.getAvatarUrl())
                .primaryRole(pickPrimaryRole(roles))
                .roles(roles)
                .online(chatPresenceService.isUserOnline(u.getId()))
                .build();
    }

    private List<RoleCode> extractRoles(User user) {
        if (user.getUserRoles() == null) {
            return List.of();
        }
        return user.getUserRoles().stream()
                .map(UserRole::getRole)
                .filter(Objects::nonNull)
                .map(r -> r.getCode())
                .filter(Objects::nonNull)
                .distinct()
                .sorted()
                .toList();
    }

    private RoleCode pickPrimaryRole(List<RoleCode> roles) {
        for (RoleCode priority : List.of(RoleCode.ADMIN, RoleCode.MANAGER, RoleCode.ACCOUNTANT, RoleCode.TECHNICIAN, RoleCode.RESIDENT)) {
            if (roles.contains(priority)) {
                return priority;
            }
        }
        return roles.isEmpty() ? null : roles.get(0);
    }

    private boolean matchesRoomKeyword(ChatDtos.ChatRoomDto dto, String keyword) {
        if (dto.getName() != null && dto.getName().toLowerCase(Locale.ROOT).contains(keyword)) {
            return true;
        }
        if (dto.getDescription() != null && dto.getDescription().toLowerCase(Locale.ROOT).contains(keyword)) {
            return true;
        }
        if (dto.getOtherUser() != null) {
            String fullName = dto.getOtherUser().getFullName();
            String username = dto.getOtherUser().getUsername();
            if ((fullName != null && fullName.toLowerCase(Locale.ROOT).contains(keyword))
                    || (username != null && username.toLowerCase(Locale.ROOT).contains(keyword))) {
                return true;
            }
        }
        return false;
    }

    private int roomSortRank(ChatRoomType type) {
        if (type == null) return 99;
        return switch (type) {
            case COMMUNITY -> 1;
            case INTERNAL_MANAGEMENT -> 2;
            case INTERNAL_TECHNICIAN -> 3;
            case DIRECT -> 4;
            case CUSTOM_GROUP -> 5;
            case FLOOR -> 6;
        };
    }

    private void notifyAddedToGroup(User target, User actor, ChatRoom room) {
        try {
            notificationService.notifyUser(
                    target,
                    "Bạn được thêm vào nhóm " + room.getName(),
                    actor.getFullName() + " đã thêm bạn vào nhóm trò chuyện \"" + room.getName() + "\".",
                    NotificationType.CHAT,
                    "CHAT_ROOM",
                    room.getId()
            );
        } catch (RuntimeException ignored) {
        }
    }

    private void notifyDirectRoomIfExists(Long u1, Long u2, String username1, String username2) {
        long minId = Math.min(u1, u2);
        long maxId = Math.max(u1, u2);
        chatRoomRepository.findByRoomCode("DM_" + minId + "_" + maxId).ifPresent(room -> {
            notifyRoomUpdatedToUser(username1, room.getId());
            notifyRoomUpdatedToUser(username2, room.getId());
        });
    }

    private void broadcastRoomUpdated(Long roomId) {
        try {
            messagingTemplate.convertAndSend(
                    "/topic/chat.room." + roomId,
                    ChatDtos.ChatSocketEventDto.builder()
                            .eventType("ROOM_UPDATED")
                            .roomId(roomId)
                            .timestamp(LocalDateTime.now())
                            .build()
            );
        } catch (RuntimeException ignored) {
        }
    }

    private void notifyRoomUpdatedToUser(String username, Long roomId) {
        if (username == null || username.isBlank()) {
            return;
        }
        try {
            messagingTemplate.convertAndSendToUser(
                    username,
                    "/queue/chat",
                    ChatDtos.ChatSocketEventDto.builder()
                            .eventType("ROOM_UPDATED")
                            .roomId(roomId)
                            .timestamp(LocalDateTime.now())
                            .build()
            );
        } catch (RuntimeException ignored) {
        }
    }
}
