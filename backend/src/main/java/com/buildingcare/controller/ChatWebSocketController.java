package com.buildingcare.controller;

import com.buildingcare.dto.chat.ChatDtos;
import com.buildingcare.security.CustomUserDetails;
import com.buildingcare.service.ChatMessageService;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageExceptionHandler;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.annotation.SendToUser;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;

import java.security.Principal;
import java.time.LocalDateTime;
import java.util.Map;

@Controller
@RequiredArgsConstructor
public class ChatWebSocketController {

    private final ChatMessageService chatMessageService;

    @MessageMapping("/chat/rooms/{roomId}/send")
    public void sendMessage(@DestinationVariable Long roomId,
                            @Payload ChatDtos.SendChatMessageRequest payload,
                            Principal principal) {
        CustomUserDetails user = extractUser(principal);
        chatMessageService.sendMessage(user.getId(), roomId, payload, null);
    }

    @MessageMapping("/chat/rooms/{roomId}/read")
    public void markRead(@DestinationVariable Long roomId,
                         @Payload(required = false) ChatDtos.MarkRoomReadRequest payload,
                         Principal principal) {
        CustomUserDetails user = extractUser(principal);
        Long lastReadId = payload != null ? payload.getLastReadMessageId() : null;
        chatMessageService.markRoomRead(user.getId(), roomId, lastReadId);
    }

    @MessageExceptionHandler
    @SendToUser("/queue/chat.errors")
    public Map<String, Object> handleWsException(Throwable ex) {
        return Map.of(
                "error", ex.getMessage() != null ? ex.getMessage() : "Lỗi xử lý tin nhắn WebSocket",
                "timestamp", LocalDateTime.now().toString()
        );
    }

    private CustomUserDetails extractUser(Principal principal) {
        if (principal instanceof Authentication auth && auth.getPrincipal() instanceof CustomUserDetails user) {
            return user;
        }
        throw new AccessDeniedException("Phiên kết nối WebSocket chưa được xác thực");
    }
}
