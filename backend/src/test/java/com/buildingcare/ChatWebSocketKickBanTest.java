package com.buildingcare;

import com.buildingcare.entity.ChatMember;
import com.buildingcare.entity.User;
import com.buildingcare.entity.UserRole;
import com.buildingcare.entity.Role;
import com.buildingcare.entity.enums.RoleCode;
import com.buildingcare.entity.enums.UserStatus;
import com.buildingcare.repository.ChatMemberRepository;
import com.buildingcare.security.CustomUserDetails;
import com.buildingcare.security.CustomUserDetailsService;
import com.buildingcare.security.JwtService;
import com.buildingcare.security.WebSocketAuthChannelInterceptor;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ChatWebSocketKickBanTest {

    private CustomUserDetails buildUserDetails(Long id, String username) {
        Role role = Role.builder().code(RoleCode.RESIDENT).name("Resident").build();
        User user = User.builder()
                .id(id)
                .username(username)
                .passwordHash("hash")
                .fullName(username)
                .status(UserStatus.ACTIVE)
                .build();
        user.getUserRoles().add(UserRole.builder().user(user).role(role).build());
        return new CustomUserDetails(user);
    }

    @Test
    void kickedOrBannedMemberIsBlockedFromSubscribingAndReceivingOutboundRoomMessages() {
        JwtService jwtService = mock(JwtService.class);
        CustomUserDetailsService userDetailsService = mock(CustomUserDetailsService.class);
        ChatMemberRepository chatMemberRepository = mock(ChatMemberRepository.class);
        MessageChannel channel = mock(MessageChannel.class);

        WebSocketAuthChannelInterceptor interceptor = new WebSocketAuthChannelInterceptor(
                jwtService, userDetailsService, chatMemberRepository);

        CustomUserDetails userDetails = buildUserDetails(42L, "resident42");
        when(jwtService.extractUsername("valid-token")).thenReturn("resident42");
        when(userDetailsService.loadUserByUsername("resident42")).thenReturn(userDetails);
        when(jwtService.isTokenValid("valid-token", userDetails)).thenReturn(true);

        // 1. CONNECT binds sessionId -> userId
        StompHeaderAccessor connectAccessor = StompHeaderAccessor.create(StompCommand.CONNECT);
        connectAccessor.setLeaveMutable(true);
        connectAccessor.setSessionId("sess-1");
        connectAccessor.addNativeHeader("Authorization", "Bearer valid-token");
        interceptor.preSend(MessageBuilder.createMessage(new byte[0], connectAccessor.getMessageHeaders()), channel);

        // 2. While active and unbanned, outbound room message is delivered
        ChatMember activeMember = ChatMember.builder().active(true).banned(false).build();
        when(chatMemberRepository.findByRoomIdAndUserIdAndActiveTrue(10L, 42L))
                .thenReturn(Optional.of(activeMember));

        StompHeaderAccessor outboundAccessor = StompHeaderAccessor.create(StompCommand.MESSAGE);
        outboundAccessor.setSessionId("sess-1");
        outboundAccessor.setDestination("/topic/chat.room.10");
        Message<byte[]> outboundMsg = MessageBuilder.createMessage(new byte[0], outboundAccessor.getMessageHeaders());
        assertThat(interceptor.filterOutboundMessage(outboundMsg)).isNotNull();

        // 3. When banned (even if active=true or active=false), outbound message is dropped and SUBSCRIBE fails
        ChatMember bannedMember = ChatMember.builder().active(true).banned(true).build();
        when(chatMemberRepository.findByRoomIdAndUserIdAndActiveTrue(10L, 42L))
                .thenReturn(Optional.of(bannedMember));
        assertThat(interceptor.filterOutboundMessage(outboundMsg)).isNull();

        StompHeaderAccessor subAccessor = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        subAccessor.setLeaveMutable(true);
        subAccessor.setSessionId("sess-1");
        subAccessor.setDestination("/topic/chat.room.10");
        subAccessor.setUser(new UsernamePasswordAuthenticationToken(userDetails, null, userDetails.getAuthorities()));
        assertThatThrownBy(() -> interceptor.preSend(
                MessageBuilder.createMessage(new byte[0], subAccessor.getMessageHeaders()), channel))
                .isInstanceOf(AccessDeniedException.class);

        // 4. When kicked (active=false -> findByRoomIdAndUserIdAndActiveTrue returns empty), outbound message is dropped
        when(chatMemberRepository.findByRoomIdAndUserIdAndActiveTrue(10L, 42L))
                .thenReturn(Optional.empty());
        assertThat(interceptor.filterOutboundMessage(outboundMsg)).isNull();
    }
}
