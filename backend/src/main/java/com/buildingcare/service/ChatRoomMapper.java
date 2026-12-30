package com.buildingcare.service;

import com.buildingcare.dto.chat.ChatDtos;
import com.buildingcare.entity.ChatMember;
import com.buildingcare.entity.ChatRoom;
import com.buildingcare.entity.User;
import com.buildingcare.entity.UserRole;
import com.buildingcare.entity.enums.ChatMemberRole;
import com.buildingcare.entity.enums.ChatRoomType;
import com.buildingcare.entity.enums.RoleCode;
import com.buildingcare.repository.ChatMemberRepository;
import com.buildingcare.repository.ChatMessageRepository;
import com.buildingcare.repository.ChatPinnedMessageRepository;
import com.buildingcare.repository.ChatUserBlockRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

@Component
@RequiredArgsConstructor
public class ChatRoomMapper {

    private final ChatMemberRepository chatMemberRepository;
    private final ChatMessageRepository chatMessageRepository;
    private final ChatPinnedMessageRepository chatPinnedMessageRepository;
    private final ChatUserBlockRepository chatUserBlockRepository;
    private final ChatPresenceService chatPresenceService;

    public ChatDtos.ChatRoomDto toRoomDto(ChatRoom room,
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

    public boolean canEditRoomInfo(ChatRoom room, ChatMember requester) {
        if (room.getRoomType() == ChatRoomType.DIRECT) {
            return false;
        }
        if (room.getRoomType() == ChatRoomType.CUSTOM_GROUP) {
            return requester.getMemberRole() == ChatMemberRole.OWNER || requester.getMemberRole() == ChatMemberRole.ADMIN;
        }
        return hasManagementSystemRole(requester.getUser());
    }

    public boolean canModerateRoom(ChatRoom room, ChatMember requester) {
        if (room.getRoomType() == ChatRoomType.DIRECT) {
            return false;
        }
        if (room.getRoomType() == ChatRoomType.CUSTOM_GROUP) {
            return requester.getMemberRole() == ChatMemberRole.OWNER || requester.getMemberRole() == ChatMemberRole.ADMIN;
        }
        return hasManagementSystemRole(requester.getUser());
    }

    public boolean hasManagementSystemRole(User user) {
        List<RoleCode> roles = extractRoles(user);
        return roles.contains(RoleCode.ADMIN) || roles.contains(RoleCode.MANAGER);
    }

    public List<RoleCode> extractRoles(User user) {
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

    public RoleCode pickPrimaryRole(List<RoleCode> roles) {
        for (RoleCode priority : List.of(RoleCode.ADMIN, RoleCode.MANAGER, RoleCode.ACCOUNTANT, RoleCode.TECHNICIAN, RoleCode.RESIDENT)) {
            if (roles.contains(priority)) {
                return priority;
            }
        }
        return roles.isEmpty() ? null : roles.get(0);
    }

    public boolean matchesRoomKeyword(ChatDtos.ChatRoomDto dto, String keyword) {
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

    public int roomSortRank(ChatRoomType type) {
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
}
