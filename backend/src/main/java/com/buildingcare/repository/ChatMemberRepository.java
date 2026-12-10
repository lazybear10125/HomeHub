package com.buildingcare.repository;

import com.buildingcare.entity.ChatMember;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ChatMemberRepository extends JpaRepository<ChatMember, Long> {
    Optional<ChatMember> findByRoomIdAndUserId(Long roomId, Long userId);

    Optional<ChatMember> findByRoomIdAndUserIdAndActiveTrue(Long roomId, Long userId);

    boolean existsByRoomIdAndUserIdAndActiveTrue(Long roomId, Long userId);

    @Query("SELECT cm FROM ChatMember cm JOIN FETCH cm.user u LEFT JOIN FETCH u.userRoles ur LEFT JOIN FETCH ur.role WHERE cm.room.id = :roomId AND cm.active = true ORDER BY cm.joinedAt ASC")
    List<ChatMember> findActiveWithUsersByRoomId(@Param("roomId") Long roomId);

    @Query("SELECT cm FROM ChatMember cm JOIN FETCH cm.user u LEFT JOIN FETCH u.userRoles ur LEFT JOIN FETCH ur.role WHERE cm.room.id = :roomId AND cm.banned = true ORDER BY cm.updatedAt DESC")
    List<ChatMember> findBannedWithUsersByRoomId(@Param("roomId") Long roomId);

    @Query("SELECT cm FROM ChatMember cm JOIN FETCH cm.room r WHERE cm.user.id = :userId")
    List<ChatMember> findAllWithRoomsByUserId(@Param("userId") Long userId);

    @Query("SELECT cm FROM ChatMember cm JOIN FETCH cm.room r WHERE cm.user.id = :userId AND cm.active = true")
    List<ChatMember> findActiveWithRoomsByUserId(@Param("userId") Long userId);

    long countByRoomIdAndActiveTrue(Long roomId);

    @Query("SELECT cm.room.id, COUNT(cm.id) FROM ChatMember cm WHERE cm.room.id IN :roomIds AND cm.active = true GROUP BY cm.room.id")
    List<Object[]> countActiveMembersByRoomIds(@Param("roomIds") List<Long> roomIds);
}
