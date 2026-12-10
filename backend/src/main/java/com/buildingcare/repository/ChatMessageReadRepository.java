package com.buildingcare.repository;

import com.buildingcare.entity.ChatMessageRead;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ChatMessageReadRepository extends JpaRepository<ChatMessageRead, Long> {
    boolean existsByMessageIdAndUserId(Long messageId, Long userId);

    @Query("SELECT r.message.id FROM ChatMessageRead r WHERE r.roomId = :roomId AND r.user.id = :userId AND r.message.id IN :messageIds")
    List<Long> findReadMessageIdsByUser(@Param("roomId") Long roomId,
                                        @Param("userId") Long userId,
                                        @Param("messageIds") List<Long> messageIds);

    @Query("SELECT r.message.id, COUNT(r.id) FROM ChatMessageRead r WHERE r.message.id IN :messageIds GROUP BY r.message.id")
    List<Object[]> countReadsByMessageIds(@Param("messageIds") List<Long> messageIds);

    @Modifying
    @Query("DELETE FROM ChatMessageRead r WHERE r.roomId = :roomId AND r.user.id = :userId AND r.message.id > :afterMessageId")
    void deleteReadsAfterMessage(@Param("roomId") Long roomId,
                                 @Param("userId") Long userId,
                                 @Param("afterMessageId") Long afterMessageId);
}
