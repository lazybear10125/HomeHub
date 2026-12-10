package com.buildingcare.repository;

import com.buildingcare.entity.ChatMessageAttachment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ChatMessageAttachmentRepository extends JpaRepository<ChatMessageAttachment, Long> {
    List<ChatMessageAttachment> findByMessageIdInOrderByIdAsc(List<Long> messageIds);

    List<ChatMessageAttachment> findByMessageIdOrderByIdAsc(Long messageId);
}
