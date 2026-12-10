package com.buildingcare.service;

import com.buildingcare.entity.*;
import com.buildingcare.entity.enums.ChatMemberRole;
import com.buildingcare.entity.enums.ChatRoomType;
import com.buildingcare.entity.enums.RoleCode;
import com.buildingcare.entity.enums.UserStatus;
import com.buildingcare.event.ChatMembershipSyncEvent;
import com.buildingcare.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class ChatMembershipSyncService {

    public static final String ROOM_CODE_COMMUNITY = "COMMUNITY_BUILDINGCARE";
    public static final String ROOM_CODE_MANAGEMENT = "INTERNAL_MANAGEMENT";
    public static final String ROOM_CODE_TECHNICIAN = "INTERNAL_TECHNICIAN";
    public static final int MIN_DEFAULT_FLOOR = 1;
    public static final int MAX_DEFAULT_FLOOR = 12;

    private final ChatRoomRepository chatRoomRepository;
    private final ChatMemberRepository chatMemberRepository;
    private final UserRepository userRepository;
    private final ResidentRepository residentRepository;
    private final ApartmentResidentRepository apartmentResidentRepository;
    private final ApartmentOwnerRepository apartmentOwnerRepository;

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void onApplicationReady() {
        try {
            ensureDefaultRoomsExist();
            syncAllActiveUsers();
        } catch (RuntimeException ex) {
            log.warn("Initial chat room bootstrap deferred: {}", ex.getMessage());
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onMembershipSyncEvent(ChatMembershipSyncEvent event) {
        if (event == null) {
            return;
        }
        if (event.userId() != null) {
            syncUserDefaultMemberships(event.userId());
        } else {
            syncAllActiveUsers();
        }
    }

    @Transactional
    public Map<String, ChatRoom> ensureDefaultRoomsExist() {
        Map<String, ChatRoom> rooms = new LinkedHashMap<>();

        rooms.put(ROOM_CODE_COMMUNITY, getOrCreateDefaultRoom(
                ROOM_CODE_COMMUNITY,
                "Cộng đồng BuildingCare",
                "Kênh trao đổi chung dành cho toàn thể cư dân và Ban quản lý BuildingCare.",
                ChatRoomType.COMMUNITY,
                null,
                false
        ));

        for (int floor = MIN_DEFAULT_FLOOR; floor <= MAX_DEFAULT_FLOOR; floor++) {
            String code = floorRoomCode(floor);
            String label = String.format("Cư dân tầng %02d", floor);
            rooms.put(code, getOrCreateDefaultRoom(
                    code,
                    label,
                    "Nhóm trao đổi riêng cho cư dân đang sinh sống tại tầng " + String.format("%02d", floor) + ".",
                    ChatRoomType.FLOOR,
                    floor,
                    false
            ));
        }

        rooms.put(ROOM_CODE_MANAGEMENT, getOrCreateDefaultRoom(
                ROOM_CODE_MANAGEMENT,
                "Ban quản lý",
                "Nhóm điều hành nội bộ dành cho Admin, Manager và Kế toán tòa nhà.",
                ChatRoomType.INTERNAL_MANAGEMENT,
                null,
                true
        ));

        rooms.put(ROOM_CODE_TECHNICIAN, getOrCreateDefaultRoom(
                ROOM_CODE_TECHNICIAN,
                "Nhân viên kỹ thuật",
                "Nhóm điều phối vận hành, bảo trì kỹ thuật nội bộ.",
                ChatRoomType.INTERNAL_TECHNICIAN,
                null,
                true
        ));

        return rooms;
    }

    @Transactional
    public void syncAllActiveUsers() {
        Map<String, ChatRoom> defaultRooms = ensureDefaultRoomsExist();
        List<User> allUsers = userRepository.findAll();
        for (User user : allUsers) {
            syncUserWithDefaultRooms(user.getId(), defaultRooms);
        }
    }

    @Transactional
    public void syncUserDefaultMemberships(Long userId) {
        if (userId == null) {
            return;
        }
        Map<String, ChatRoom> defaultRooms = ensureDefaultRoomsExist();
        syncUserWithDefaultRooms(userId, defaultRooms);
    }

    private void syncUserWithDefaultRooms(Long userId, Map<String, ChatRoom> defaultRooms) {
        Optional<User> userOpt = userRepository.findByIdWithRoles(userId);
        List<ChatMember> existingMembers = chatMemberRepository.findAllWithRoomsByUserId(userId);

        if (userOpt.isEmpty() || userOpt.get().getStatus() != UserStatus.ACTIVE) {
            for (ChatMember cm : existingMembers) {
                if (cm.isAutoManaged() && cm.isActive()) {
                    cm.setActive(false);
                    chatMemberRepository.save(cm);
                }
            }
            return;
        }

        User user = userOpt.get();
        Set<RoleCode> roles = new HashSet<>();
        for (UserRole ur : user.getUserRoles()) {
            if (ur.getRole() != null && ur.getRole().getCode() != null) {
                roles.add(ur.getRole().getCode());
            }
        }

        boolean isAdminOrManager = roles.contains(RoleCode.ADMIN) || roles.contains(RoleCode.MANAGER);
        boolean isAccountant = roles.contains(RoleCode.ACCOUNTANT);
        boolean isTechnician = roles.contains(RoleCode.TECHNICIAN);
        boolean isResident = roles.contains(RoleCode.RESIDENT);

        Set<Integer> residentFloors = resolveEligibleFloors(userId);

        Map<String, ChatMemberRole> targetDefaultMemberships = new LinkedHashMap<>();
        if (isResident || isAdminOrManager || isAccountant || isTechnician) {
            targetDefaultMemberships.put(
                    ROOM_CODE_COMMUNITY,
                    isAdminOrManager ? ChatMemberRole.ADMIN : ChatMemberRole.MEMBER
            );
        }

        if (isAdminOrManager || isAccountant) {
            targetDefaultMemberships.put(
                    ROOM_CODE_MANAGEMENT,
                    isAdminOrManager ? ChatMemberRole.ADMIN : ChatMemberRole.MEMBER
            );
        }

        if (isTechnician || isAdminOrManager) {
            targetDefaultMemberships.put(
                    ROOM_CODE_TECHNICIAN,
                    isAdminOrManager ? ChatMemberRole.ADMIN : ChatMemberRole.MEMBER
            );
        }

        for (int floor = MIN_DEFAULT_FLOOR; floor <= MAX_DEFAULT_FLOOR; floor++) {
            if (isAdminOrManager) {
                targetDefaultMemberships.put(floorRoomCode(floor), ChatMemberRole.ADMIN);
            } else if (residentFloors.contains(floor)) {
                targetDefaultMemberships.put(floorRoomCode(floor), ChatMemberRole.MEMBER);
            }
        }

        Map<String, ChatMember> existingByCode = new HashMap<>();
        for (ChatMember member : existingMembers) {
            existingByCode.put(member.getRoom().getRoomCode(), member);
        }

        // Deactivate any auto-managed default membership no longer allowed
        for (ChatMember existing : existingMembers) {
            String code = existing.getRoom().getRoomCode();
            boolean isDefaultRoom = existing.getRoom().isSystemDefault();
            if ((existing.isAutoManaged() || isDefaultRoom) && !targetDefaultMemberships.containsKey(code)) {
                if (existing.isActive()) {
                    existing.setActive(false);
                    existing.setAutoManaged(true);
                    chatMemberRepository.save(existing);
                }
            }
        }

        // Ensure target default memberships are active with proper role
        for (Map.Entry<String, ChatMemberRole> entry : targetDefaultMemberships.entrySet()) {
            String roomCode = entry.getKey();
            ChatMemberRole desiredRole = entry.getValue();
            ChatRoom room = defaultRooms.get(roomCode);
            if (room == null) {
                continue;
            }
            ChatMember existing = existingByCode.get(roomCode);
            if (existing != null) {
                if (existing.isBanned()) {
                    continue;
                }
                if (!existing.isActive() || !existing.isAutoManaged() || existing.getMemberRole() != desiredRole) {
                    existing.setActive(true);
                    existing.setAutoManaged(true);
                    existing.setMemberRole(desiredRole);
                    chatMemberRepository.save(existing);
                }
            } else {
                ChatMember created = ChatMember.builder()
                        .room(room)
                        .user(user)
                        .memberRole(desiredRole)
                        .active(true)
                        .autoManaged(true)
                        .muted(false)
                        .build();
                chatMemberRepository.save(created);
            }
        }
    }

    private Set<Integer> resolveEligibleFloors(Long userId) {
        Optional<Resident> residentOpt = residentRepository.findByUserIdAndDeletedAtIsNull(userId);
        if (residentOpt.isEmpty()) {
            return Collections.emptySet();
        }
        Resident resident = residentOpt.get();
        Set<Integer> floors = new HashSet<>();

        List<ApartmentResident> residencies = apartmentResidentRepository.findHistoryByResidentId(resident.getId());
        for (ApartmentResident ar : residencies) {
            if (ar.isActive() && ar.getApartment() != null && ar.getApartment().getDeletedAt() == null) {
                Integer floorNum = ar.getApartment().getFloorNumber();
                if (floorNum != null && floorNum >= MIN_DEFAULT_FLOOR && floorNum <= MAX_DEFAULT_FLOOR) {
                    floors.add(floorNum);
                }
            }
        }

        List<ApartmentOwner> ownerships = apartmentOwnerRepository.findHistoryByResidentId(resident.getId());
        for (ApartmentOwner ao : ownerships) {
            if (ao.isActive() && ao.getApartment() != null && ao.getApartment().getDeletedAt() == null) {
                Integer floorNum = ao.getApartment().getFloorNumber();
                if (floorNum != null && floorNum >= MIN_DEFAULT_FLOOR && floorNum <= MAX_DEFAULT_FLOOR) {
                    floors.add(floorNum);
                }
            }
        }

        return floors;
    }

    private ChatRoom getOrCreateDefaultRoom(String roomCode,
                                            String name,
                                            String description,
                                            ChatRoomType roomType,
                                            Integer floorNumber,
                                            boolean isPrivate) {
        return chatRoomRepository.findByRoomCode(roomCode)
                .orElseGet(() -> {
                    try {
                        return chatRoomRepository.save(ChatRoom.builder()
                                .roomCode(roomCode)
                                .name(name)
                                .description(description)
                                .roomType(roomType)
                                .floorNumber(floorNumber)
                                .systemDefault(true)
                                .privateRoom(isPrivate)
                                .build());
                    } catch (DataIntegrityViolationException ex) {
                        return chatRoomRepository.findByRoomCode(roomCode)
                                .orElseThrow(() -> ex);
                    }
                });
    }

    public static String floorRoomCode(int floorNumber) {
        return String.format("FLOOR_%02d", floorNumber);
    }
}
