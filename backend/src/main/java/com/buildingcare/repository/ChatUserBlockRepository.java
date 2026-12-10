package com.buildingcare.repository;

import com.buildingcare.entity.ChatUserBlock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ChatUserBlockRepository extends JpaRepository<ChatUserBlock, Long> {
    Optional<ChatUserBlock> findByBlockerUserIdAndBlockedUserId(Long blockerUserId, Long blockedUserId);

    boolean existsByBlockerUserIdAndBlockedUserId(Long blockerUserId, Long blockedUserId);

    @Query("SELECT CASE WHEN COUNT(b.id) > 0 THEN true ELSE false END FROM ChatUserBlock b WHERE (b.blockerUser.id = :u1 AND b.blockedUser.id = :u2) OR (b.blockerUser.id = :u2 AND b.blockedUser.id = :u1)")
    boolean existsBlockBetween(@Param("u1") Long user1Id, @Param("u2") Long user2Id);

    @Query("SELECT b FROM ChatUserBlock b JOIN FETCH b.blockedUser WHERE b.blockerUser.id = :blockerUserId ORDER BY b.createdAt DESC")
    List<ChatUserBlock> findByBlockerUserIdWithBlockedUser(@Param("blockerUserId") Long blockerUserId);
}
