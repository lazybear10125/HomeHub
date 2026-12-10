package com.buildingcare.repository;

import com.buildingcare.entity.ChatPinnedMessage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ChatPinnedMessageRepository extends JpaRepository<ChatPinnedMessage, Long> {
    Optional<ChatPinnedMessage> findByRoomIdAndMessageId(Long roomId, Long messageId);

    @Query("""
            SELECT p FROM ChatPinnedMessage p
            JOIN FETCH p.message m
            JOIN FETCH m.sender s
            JOIN FETCH p.pinnedBy pb
            WHERE p.room.id = :roomId
              AND p.active = true
              AND m.recalled = false
            ORDER BY p.pinnedAt DESC
            """)
    List<ChatPinnedMessage> findActivePinnedByRoomId(@Param("roomId") Long roomId);

    @Query("SELECT p.message.id FROM ChatPinnedMessage p WHERE p.room.id = :roomId AND p.active = true")
    List<Long> findActivePinnedMessageIdsByRoomId(@Param("roomId") Long roomId);
}
