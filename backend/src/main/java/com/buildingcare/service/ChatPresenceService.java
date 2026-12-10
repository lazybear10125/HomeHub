package com.buildingcare.service;

import com.buildingcare.dto.chat.ChatDtos;
import com.buildingcare.security.CustomUserDetails;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

import java.security.Principal;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Service
@RequiredArgsConstructor
public class ChatPresenceService {

    private final SimpMessagingTemplate messagingTemplate;

    private final Map<Long, Set<String>> userSessions = new ConcurrentHashMap<>();
    private final Map<String, Long> sessionToUser = new ConcurrentHashMap<>();

    @EventListener
    public void handleSessionConnected(SessionConnectedEvent event) {
        StompHeaderAccessor accessor = StompHeaderAccessor.wrap(event.getMessage());
        Long userId = extractUserId(accessor.getUser());
        String sessionId = accessor.getSessionId();
        if (userId == null || sessionId == null) {
            return;
        }
        sessionToUser.put(sessionId, userId);
        Set<String> sessions = userSessions.computeIfAbsent(userId, id -> ConcurrentHashMap.newKeySet());
        boolean becameOnline = sessions.isEmpty();
        sessions.add(sessionId);
        if (becameOnline) {
            broadcastPresence(userId, true);
        }
    }

    @EventListener
    public void handleSessionDisconnect(SessionDisconnectEvent event) {
        String sessionId = event.getSessionId();
        if (sessionId == null) {
            return;
        }
        Long userId = sessionToUser.remove(sessionId);
        if (userId == null) {
            return;
        }
        Set<String> sessions = userSessions.get(userId);
        if (sessions != null) {
            sessions.remove(sessionId);
            if (sessions.isEmpty()) {
                userSessions.remove(userId, Collections.emptySet());
                broadcastPresence(userId, false);
            }
        }
    }

    public boolean isUserOnline(Long userId) {
        if (userId == null) {
            return false;
        }
        Set<String> sessions = userSessions.get(userId);
        return sessions != null && !sessions.isEmpty();
    }

    public Set<Long> getOnlineUserIds() {
        return Collections.unmodifiableSet(userSessions.keySet());
    }

    private void broadcastPresence(Long userId, boolean online) {
        try {
            messagingTemplate.convertAndSend(
                    "/topic/chat.presence",
                    ChatDtos.ChatSocketEventDto.builder()
                            .eventType("PRESENCE_CHANGED")
                            .presenceUserId(userId)
                            .online(online)
                            .timestamp(LocalDateTime.now())
                            .build()
            );
        } catch (RuntimeException ex) {
            log.debug("Failed to broadcast presence for user {}: {}", userId, ex.getMessage());
        }
    }

    private Long extractUserId(Principal principal) {
        if (principal instanceof Authentication auth && auth.getPrincipal() instanceof CustomUserDetails user) {
            return user.getId();
        }
        return null;
    }
}
