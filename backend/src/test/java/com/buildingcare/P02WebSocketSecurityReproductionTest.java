package com.buildingcare;

import com.buildingcare.entity.ChatMember;
import com.buildingcare.entity.User;
import com.buildingcare.entity.enums.UserStatus;
import com.buildingcare.repository.ChatMemberRepository;
import com.buildingcare.security.CustomUserDetails;
import com.buildingcare.security.CustomUserDetailsService;
import com.buildingcare.security.JwtService;
import com.buildingcare.security.WebSocketAuthChannelInterceptor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.lenient;

@ExtendWith(MockitoExtension.class)
class P02WebSocketSecurityReproductionTest {

    @Mock
    private JwtService jwtService;
    @Mock
    private CustomUserDetailsService userDetailsService;
    @Mock
    private ChatMemberRepository chatMemberRepository;
    @Mock
    private MessageChannel messageChannel;

    private WebSocketAuthChannelInterceptor interceptor;
    private UsernamePasswordAuthenticationToken memberAuth;

    @BeforeEach
    void setUp() {
        interceptor = new WebSocketAuthChannelInterceptor(jwtService, userDetailsService, chatMemberRepository);
        User user = User.builder()
                .id(101L)
                .username("resident_a")
                .passwordHash("hash")
                .fullName("Resident A")
                .status(UserStatus.ACTIVE)
                .userRoles(Set.of())
                .build();
        CustomUserDetails principal = new CustomUserDetails(user);
        memberAuth = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());

        ChatMember activeMember = ChatMember.builder()
                .id(1L)
                .active(true)
                .banned(false)
                .build();
        lenient().when(chatMemberRepository.findByRoomIdAndUserIdAndActiveTrue(10L, 101L))
                .thenReturn(Optional.of(activeMember));
        lenient().when(chatMemberRepository.findByRoomIdAndUserIdAndActiveTrue(99L, 101L))
                .thenReturn(Optional.empty());
    }

    private Message<byte[]> stompMessage(StompCommand command, String destination) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(command);
        accessor.setUser(memberAuth);
        if (destination != null) {
            accessor.setDestination(destination);
        }
        return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
    }

    @Test
    void subscribeWildcardTopicMustBeRejected() {
        assertThatThrownBy(() -> interceptor.preSend(stompMessage(StompCommand.SUBSCRIBE, "/topic/**"), messageChannel))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> interceptor.preSend(stompMessage(StompCommand.SUBSCRIBE, "/topic/chat.room.*"), messageChannel))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> interceptor.preSend(stompMessage(StompCommand.SUBSCRIBE, "/topic/chat.room.1?"), messageChannel))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void subscribeWildcardOrUnlistedQueueMustBeRejected() {
        assertThatThrownBy(() -> interceptor.preSend(stompMessage(StompCommand.SUBSCRIBE, "/queue/**"), messageChannel))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> interceptor.preSend(stompMessage(StompCommand.SUBSCRIBE, "/user/queue/**"), messageChannel))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> interceptor.preSend(stompMessage(StompCommand.SUBSCRIBE, "/topic/other.secret"), messageChannel))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void subscribeNonMemberRoomOrTrailingPathMustBeRejected() {
        assertThatThrownBy(() -> interceptor.preSend(stompMessage(StompCommand.SUBSCRIBE, "/topic/chat.room.99"), messageChannel))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> interceptor.preSend(stompMessage(StompCommand.SUBSCRIBE, "/topic/chat.room.10/extra"), messageChannel))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void sendDirectlyToBrokerTopicOrQueueMustBeRejected() {
        assertThatThrownBy(() -> interceptor.preSend(stompMessage(StompCommand.SEND, "/topic/chat.room.10"), messageChannel))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> interceptor.preSend(stompMessage(StompCommand.SEND, "/topic/chat.presence"), messageChannel))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> interceptor.preSend(stompMessage(StompCommand.SEND, "/user/queue/chat"), messageChannel))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void sendToNonMemberAppDestinationMustBeRejected() {
        assertThatThrownBy(() -> interceptor.preSend(stompMessage(StompCommand.SEND, "/app/chat/rooms/99/send"), messageChannel))
                .isInstanceOf(AccessDeniedException.class);
        assertThatThrownBy(() -> interceptor.preSend(stompMessage(StompCommand.SEND, "/app/chat/rooms/*/send"), messageChannel))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void validFrontendSubscribeAndSendDestinationsMustBeAllowed() {
        assertThat(interceptor.preSend(stompMessage(StompCommand.SUBSCRIBE, "/user/queue/chat"), messageChannel)).isNotNull();
        assertThat(interceptor.preSend(stompMessage(StompCommand.SUBSCRIBE, "/user/queue/chat.errors"), messageChannel)).isNotNull();
        assertThat(interceptor.preSend(stompMessage(StompCommand.SUBSCRIBE, "/topic/chat.presence"), messageChannel)).isNotNull();
        assertThat(interceptor.preSend(stompMessage(StompCommand.SUBSCRIBE, "/topic/chat.room.10"), messageChannel)).isNotNull();
        assertThat(interceptor.preSend(stompMessage(StompCommand.SEND, "/app/chat/rooms/10/send"), messageChannel)).isNotNull();
        assertThat(interceptor.preSend(stompMessage(StompCommand.SEND, "/app/chat/rooms/10/read"), messageChannel)).isNotNull();
    }
}
