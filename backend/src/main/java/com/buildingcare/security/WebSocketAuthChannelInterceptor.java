package com.buildingcare.security;

import com.buildingcare.repository.ChatMemberRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

import java.security.Principal;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
@Component
@RequiredArgsConstructor
public class WebSocketAuthChannelInterceptor implements ChannelInterceptor {

    private static final Set<String> ALLOWED_STATIC_SUBSCRIPTIONS = Set.of(
            "/user/queue/chat",
            "/user/queue/chat.errors",
            "/topic/chat.presence"
    );
    private static final Pattern TOPIC_ROOM_PATTERN = Pattern.compile("^/topic/chat\\.room\\.(\\d+)$");
    private static final Pattern APP_ROOM_SEND_PATTERN = Pattern.compile("^/app/chat/rooms/(\\d+)/(send|read)$");

    private final JwtService jwtService;
    private final CustomUserDetailsService userDetailsService;
    private final ChatMemberRepository chatMemberRepository;
    private final ConcurrentHashMap<String, Long> sessionUserIds = new ConcurrentHashMap<>();

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null || accessor.getCommand() == null) {
            return message;
        }

        StompCommand command = accessor.getCommand();
        if (StompCommand.CONNECT == command) {
            String authHeader = accessor.getFirstNativeHeader("Authorization");
            if (authHeader == null || authHeader.isBlank()) {
                authHeader = accessor.getFirstNativeHeader("authorization");
            }
            if (authHeader == null || !authHeader.startsWith("Bearer ")) {
                throw new AccessDeniedException("Thiếu token xác thực WebSocket");
            }
            String token = authHeader.substring(7).trim();
            if (token.isEmpty()) {
                throw new AccessDeniedException("Token WebSocket không hợp lệ");
            }
            try {
                String username = jwtService.extractUsername(token);
                CustomUserDetails userDetails = (CustomUserDetails) userDetailsService.loadUserByUsername(username);
                if (!jwtService.isTokenValid(token, userDetails)) {
                    throw new AccessDeniedException("Token WebSocket đã hết hạn hoặc tài khoản bị khóa");
                }
                Authentication authentication = new UsernamePasswordAuthenticationToken(
                        userDetails, null, userDetails.getAuthorities()
                );
                accessor.setUser(authentication);
                if (accessor.getSessionId() != null) {
                    sessionUserIds.put(accessor.getSessionId(), userDetails.getId());
                }
            } catch (AccessDeniedException ex) {
                throw ex;
            } catch (RuntimeException ex) {
                throw new AccessDeniedException("Xác thực WebSocket thất bại");
            }
            return message;
        }

        if (StompCommand.SUBSCRIBE == command) {
            CustomUserDetails user = requireAuthenticatedUser(accessor.getUser());
            String destination = validateDestinationNotWildcard(accessor.getDestination());
            if (ALLOWED_STATIC_SUBSCRIPTIONS.contains(destination)) {
                return message;
            }
            Matcher roomMatcher = TOPIC_ROOM_PATTERN.matcher(destination);
            if (roomMatcher.matches()) {
                Long roomId = Long.parseLong(roomMatcher.group(1));
                requireActiveRoomMember(roomId, user.getId());
                return message;
            }
            throw new AccessDeniedException("Destination WebSocket không được phép theo dõi");
        }

        if (StompCommand.SEND == command) {
            CustomUserDetails user = requireAuthenticatedUser(accessor.getUser());
            String destination = validateDestinationNotWildcard(accessor.getDestination());
            Matcher sendMatcher = APP_ROOM_SEND_PATTERN.matcher(destination);
            if (sendMatcher.matches()) {
                Long roomId = Long.parseLong(sendMatcher.group(1));
                requireActiveRoomMember(roomId, user.getId());
                return message;
            }
            throw new AccessDeniedException("Destination WebSocket không được phép gửi");
        }

        if (StompCommand.DISCONNECT == command) {
            if (accessor.getSessionId() != null) {
                sessionUserIds.remove(accessor.getSessionId());
            }
            return message;
        }

        return message;
    }

    public Message<?> filterOutboundMessage(Message<?> message) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null || accessor.getDestination() == null) {
            return message;
        }
        Matcher roomMatcher = TOPIC_ROOM_PATTERN.matcher(accessor.getDestination().trim());
        if (!roomMatcher.matches()) {
            return message;
        }
        Long roomId = Long.parseLong(roomMatcher.group(1));
        Long userId = resolveUserId(accessor);
        if (userId == null || !isActiveUnbannedMember(roomId, userId)) {
            return null;
        }
        return message;
    }

    private Long resolveUserId(StompHeaderAccessor accessor) {
        Principal principal = accessor.getUser();
        if (principal instanceof Authentication auth && auth.getPrincipal() instanceof CustomUserDetails user) {
            return user.getId();
        }
        String sessionId = accessor.getSessionId();
        return sessionId != null ? sessionUserIds.get(sessionId) : null;
    }

    private boolean isActiveUnbannedMember(Long roomId, Long userId) {
        return chatMemberRepository.findByRoomIdAndUserIdAndActiveTrue(roomId, userId)
                .filter(m -> !m.isBanned())
                .isPresent();
    }

    private CustomUserDetails requireAuthenticatedUser(Principal principal) {
        if (principal instanceof Authentication auth && auth.getPrincipal() instanceof CustomUserDetails user) {
            return user;
        }
        throw new AccessDeniedException("Phiên kết nối WebSocket chưa được xác thực");
    }

    private String validateDestinationNotWildcard(String destination) {
        if (destination == null || destination.isBlank()) {
            throw new AccessDeniedException("Thiếu destination WebSocket");
        }
        String trimmed = destination.trim();
        if (trimmed.contains("*") || trimmed.contains("?")) {
            throw new AccessDeniedException("Không cho phép ký tự đại diện trong destination WebSocket");
        }
        return trimmed;
    }

    private void requireActiveRoomMember(Long roomId, Long userId) {
        if (!isActiveUnbannedMember(roomId, userId)) {
            throw new AccessDeniedException("Bạn không có quyền truy cập phòng chat này");
        }
    }
}
