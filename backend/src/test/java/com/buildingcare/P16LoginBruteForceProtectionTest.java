package com.buildingcare;

import com.buildingcare.entity.Role;
import com.buildingcare.entity.User;
import com.buildingcare.entity.UserRole;
import com.buildingcare.entity.enums.RoleCode;
import com.buildingcare.entity.enums.UserStatus;
import com.buildingcare.repository.RoleRepository;
import com.buildingcare.repository.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:p16_bruteforce_test;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_UPPER=false",
        "app.login.max-user-failures=3",
        "app.login.max-ip-failures=5",
        "app.login.lock-seconds=2"
})
class P16LoginBruteForceProtectionTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private RoleRepository roleRepository;
    @Autowired private UserRepository userRepository;

    @BeforeEach
    void setUp() {
        Role role = roleRepository.findByCode(RoleCode.RESIDENT)
                .orElseGet(() -> roleRepository.save(Role.builder().code(RoleCode.RESIDENT).name("Cư dân").build()));
        userRepository.findByUsernameWithRoles("p16_user").orElseGet(() -> {
            User u = User.builder()
                    .username("p16_user")
                    .passwordHash(passwordEncoder.encode("CorrectPass@123"))
                    .fullName("P16 User")
                    .email("p16_user@homehub.local")
                    .phone("0900001616")
                    .status(UserStatus.ACTIVE)
                    .build();
            u.getUserRoles().add(UserRole.builder().user(u).role(role).build());
            return userRepository.save(u);
        });
    }

    @Test
    @DisplayName("Repeated failed logins trigger 429 temporary lockout without permanently locking DB account, and recover after window")
    void repeatedFailuresLockTemporarilyAndRecover() throws Exception {
        for (int i = 0; i < 3; i++) {
            mockMvc.perform(post("/api/auth/login")
                            .with(req -> { req.setRemoteAddr("203.0.113.10"); return req; })
                            .header("X-Forwarded-For", "198.51.100." + i)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of(
                                    "username", "p16_user",
                                    "password", "WrongPass" + i))))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.message").value("Email hoặc mật khẩu không chính xác"));
        }

        // 4th attempt even with spoofed X-Forwarded-For must be blocked with 429
        mockMvc.perform(post("/api/auth/login")
                        .with(req -> { req.setRemoteAddr("203.0.113.99"); return req; })
                        .header("X-Forwarded-For", "198.51.100.99")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", "p16_user",
                                "password", "CorrectPass@123"))))
                .andExpect(status().isTooManyRequests());

        // DB user status remains ACTIVE (not permanently locked)
        User dbUser = userRepository.findByUsernameWithRoles("p16_user").orElseThrow();
        assertEquals(UserStatus.ACTIVE, dbUser.getStatus());

        // Wait for 2s lockout window to expire -> valid login succeeds
        Thread.sleep(2100);
        mockMvc.perform(post("/api/auth/login")
                        .with(req -> { req.setRemoteAddr("203.0.113.10"); return req; })
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", "p16_user",
                                "password", "CorrectPass@123"))))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Single untrusted IP attacking multiple non-existent accounts is blocked and cannot bypass via X-Forwarded-For spoofing")
    void singleIpSprayAndXffSpoofingBlocked() throws Exception {
        for (int i = 0; i < 5; i++) {
            mockMvc.perform(post("/api/auth/login")
                            .with(req -> { req.setRemoteAddr("198.51.100.77"); return req; })
                            .header("X-Forwarded-For", "10.0.0." + i)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of(
                                    "username", "nonexistent_" + i,
                                    "password", "WrongPass"))))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.message").value("Email hoặc mật khẩu không chính xác"));
        }

        mockMvc.perform(post("/api/auth/login")
                        .with(req -> { req.setRemoteAddr("198.51.100.77"); return req; })
                        .header("X-Forwarded-For", "8.8.8.8")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", "another_user",
                                "password", "WrongPass"))))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    @DisplayName("Trusted proxy extracts rightmost untrusted client IP from X-Forwarded-For and ignores spoofed leftmost hops")
    void trustedProxyRightmostUntrustedIpPreventsSpoofing() throws Exception {
        for (int i = 0; i < 5; i++) {
            mockMvc.perform(post("/api/auth/login")
                            .with(req -> { req.setRemoteAddr("127.0.0.1"); return req; })
                            .header("X-Forwarded-For", "1.2.3." + i + ", 203.0.113.55")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(Map.of(
                                    "username", "spray_user_" + i,
                                    "password", "WrongPass"))))
                    .andExpect(status().isUnauthorized());
        }

        // Same real client IP (203.0.113.55) spoofing a new leftmost IP must still be blocked
        mockMvc.perform(post("/api/auth/login")
                        .with(req -> { req.setRemoteAddr("127.0.0.1"); return req; })
                        .header("X-Forwarded-For", "9.9.9.9, 203.0.113.55")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", "spray_user_next",
                                "password", "WrongPass"))))
                .andExpect(status().isTooManyRequests());
    }
}
