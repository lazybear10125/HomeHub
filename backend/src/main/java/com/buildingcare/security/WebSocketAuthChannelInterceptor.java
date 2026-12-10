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

@Slf4j
@Component
@RequiredArgsConstructor
public class WebSocketAuthChannelInterceptor implements ChannelInterceptor {

    private static final String TOPIC_ROOM_PREFIX = "/topic/chat.room.";

    private final JwtService jwtService;
    private final CustomUserDetailsService userDetailsService;
    private final ChatMemberRepository chatMemberRepository;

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
            } catch (AccessDeniedException ex) {
                throw ex;
            } catch (RuntimeException ex) {
                throw new AccessDeniedException("Xác thực WebSocket thất bại");
            }
            return message;
        }

        if (StompCommand.SUBSCRIBE == command) {
            CustomUserDetails user = requireAuthenticatedUser(accessor.getUser());
            String destination = accessor.getDestination();
            if (destination != null && destination.startsWith(TOPIC_ROOM_PREFIX)) {
                Long roomId = parseRoomId(destination.substring(TOPIC_ROOM_PREFIX.length()));
                if (roomId == null || !chatMemberRepository.findByRoomIdAndUserIdAndActiveTrue(roomId, user.getId())
                        .filter(m -> !m.isBanned())
                        .isPresent()) {
                    throw new AccessDeniedException("Bạn không có quyền theo dõi phòng chat này");
                }
            }
            return message;
        }

        if (StompCommand.SEND == command) {
            requireAuthenticatedUser(accessor.getUser());
        }

        return message;
    }

    private CustomUserDetails requireAuthenticatedUser(Principal principal) {
        if (principal instanceof Authentication auth && auth.getPrincipal() instanceof CustomUserDetails user) {
            return user;
        }
        throw new AccessDeniedException("Phiên kết nối WebSocket chưa được xác thực");
    }

    private Long parseRoomId(String suffix) {
        if (suffix == null || suffix.isBlank()) {
            return null;
        }
        String trimmed = suffix.trim();
        int slashIdx = trimmed.indexOf('/');
        String idPart = slashIdx >= 0 ? trimmed.substring(0, slashIdx) : trimmed;
        try {
            return Long.parseLong(idPart);
        } catch (NumberFormatException ex) {
            return null;
        }
    }
}
