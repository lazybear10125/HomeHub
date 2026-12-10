package com.buildingcare.repository;

import com.buildingcare.entity.ChatMessage;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {
    Optional<ChatMessage> findByRoomIdAndSenderIdAndClientMessageId(Long roomId, Long senderUserId, String clientMessageId);

    @Query("SELECT m FROM ChatMessage m JOIN FETCH m.sender s LEFT JOIN FETCH m.replyToMessage r LEFT JOIN FETCH r.sender WHERE m.id = :id")
    Optional<ChatMessage> findByIdWithSenderAndReply(@Param("id") Long id);

    @Query("""
            SELECT m FROM ChatMessage m
            JOIN FETCH m.sender s
            LEFT JOIN FETCH m.replyToMessage r
            LEFT JOIN FETCH r.sender rs
            WHERE m.room.id = :roomId
              AND m.deleted = false
              AND (:beforeId IS NULL OR m.id < :beforeId)
            ORDER BY m.id DESC
            """)
    List<ChatMessage> findRoomMessagesBefore(@Param("roomId") Long roomId,
                                             @Param("beforeId") Long beforeId,
                                             Pageable pageable);

    @Query("SELECT COUNT(m.id) FROM ChatMessage m WHERE m.room.id = :roomId AND m.deleted = false AND m.id > :afterId AND m.sender.id <> :userId")
    long countUnreadMessages(@Param("roomId") Long roomId,
                             @Param("afterId") Long afterId,
                             @Param("userId") Long userId);

    @Query("SELECT MAX(m.id) FROM ChatMessage m WHERE m.room.id = :roomId AND m.deleted = false")
    Optional<Long> findLatestMessageIdByRoomId(@Param("roomId") Long roomId);

    @Query("""
            SELECT m FROM ChatMessage m
            JOIN FETCH m.sender s
            WHERE m.room.id = :roomId
              AND m.deleted = false
            ORDER BY m.id DESC
            """)
    List<ChatMessage> findLatestNonDeletedMessages(@Param("roomId") Long roomId, Pageable pageable);

    @Query("""
            SELECT m FROM ChatMessage m
            WHERE m.room.id = :roomId
              AND m.deleted = false
              AND m.id > :afterId
              AND m.sender.id <> :senderUserId
            ORDER BY m.id ASC
            """)
    List<ChatMessage> findUnreadIncomingMessages(@Param("roomId") Long roomId,
                                                 @Param("afterId") Long afterId,
                                                 @Param("senderUserId") Long senderUserId);

    @Query("""
            SELECT MAX(m.id) FROM ChatMessage m
            WHERE m.room.id = :roomId
              AND m.deleted = false
              AND m.sender.id <> :userId
            """)
    Optional<Long> findLatestIncomingMessageId(@Param("roomId") Long roomId,
                                               @Param("userId") Long userId);
}
