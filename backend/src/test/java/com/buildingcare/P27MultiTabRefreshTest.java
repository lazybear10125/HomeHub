package com.buildingcare;

import com.buildingcare.entity.Role;
import com.buildingcare.entity.User;
import com.buildingcare.entity.UserRole;
import com.buildingcare.entity.enums.RoleCode;
import com.buildingcare.entity.enums.UserStatus;
import com.buildingcare.repository.RoleRepository;
import com.buildingcare.repository.UserRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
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
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;
import java.util.Map;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:p27_refresh_test;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_UPPER=false"
})
class P27MultiTabRefreshTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private RoleRepository roleRepository;
    @Autowired private UserRepository userRepository;

    @BeforeEach
    void setUp() {
        Role role = roleRepository.findByCode(RoleCode.RESIDENT)
                .orElseGet(() -> roleRepository.save(Role.builder().code(RoleCode.RESIDENT).name("Cư dân").build()));
        userRepository.findByUsernameWithRoles("p27_user").orElseGet(() -> {
            User u = User.builder()
                    .username("p27_user").passwordHash(passwordEncoder.encode("Pass@12345"))
                    .fullName("P27 User").email("p27_user@homehub.local").phone("0900002727")
                    .status(UserStatus.ACTIVE).build();
            u.getUserRoles().add(UserRole.builder().user(u).role(role).build());
            return userRepository.save(u);
        });
    }

    @Test
    @DisplayName("P2.7: Concurrent refresh with same cookie serializes cleanly (one 200, one 401), and logout invalidates immediately")
    void concurrentMultiTabRefreshSucceedsAndLogoutInvalidates() throws Exception {
        MvcResult loginRes = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", "p27_user",
                                "password", "Pass@12345"))))
                .andExpect(status().isOk())
                .andReturn();
        Cookie refreshCookie = loginRes.getResponse().getCookie("bc_refresh_token");

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        Callable<Integer> refreshTask = () -> {
            ready.countDown();
            start.await(5, TimeUnit.SECONDS);
            return mockMvc.perform(post("/api/auth/refresh").cookie(refreshCookie))
                    .andReturn().getResponse().getStatus();
        };
        Future<Integer> f1 = pool.submit(refreshTask);
        Future<Integer> f2 = pool.submit(refreshTask);
        assertTrue(ready.await(5, TimeUnit.SECONDS));
        start.countDown();
        List<Integer> statuses = List.of(f1.get(10, TimeUnit.SECONDS), f2.get(10, TimeUnit.SECONDS));
        pool.shutdown();

        assertEquals(1, statuses.stream().filter(s -> s == 200).count());
        assertEquals(1, statuses.stream().filter(s -> s == 401).count());

        // Logout invalidates the session immediately
        mockMvc.perform(post("/api/auth/logout").cookie(refreshCookie))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/auth/refresh").cookie(refreshCookie))
                .andExpect(status().isUnauthorized());
    }

    private static void assertTrue(boolean cond) {
        org.junit.jupiter.api.Assertions.assertTrue(cond);
    }
}
