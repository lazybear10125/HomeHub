package com.buildingcare.repository;

import com.buildingcare.entity.ChatRoom;
import com.buildingcare.entity.enums.ChatRoomType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ChatRoomRepository extends JpaRepository<ChatRoom, Long> {
    Optional<ChatRoom> findByRoomCode(String roomCode);

    List<ChatRoom> findByRoomTypeOrderByFloorNumberAscIdAsc(ChatRoomType roomType);

    List<ChatRoom> findBySystemDefaultTrueOrderByIdAsc();

    @Query("""
            SELECT r FROM ChatRoom r
            JOIN ChatMember m ON m.room.id = r.id
            WHERE m.user.id = :userId
              AND m.active = true
            ORDER BY CASE WHEN r.lastMessageAt IS NULL THEN 1 ELSE 0 END,
                     r.lastMessageAt DESC,
                     r.id ASC
            """)
    List<ChatRoom> findActiveRoomsForUser(@Param("userId") Long userId);
}
