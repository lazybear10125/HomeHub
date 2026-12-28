package com.buildingcare;

import com.buildingcare.config.SecurityConfig;
import com.buildingcare.security.JwtAuthenticationFilter;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.net.URI;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("prod")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:buildingcare_p03_test;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_UPPER=false",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.jwt.secret=ProdP03CorsTestSecretKeyMustBeAtLeast32BytesLong!",
        "app.seed.enabled=false",
        "app.demo-accounts.enabled=false",
        "app.ai.enabled=false",
        "app.google-sheets.enabled=false"
})
class P03ProductionCorsHardeningTest {

    @LocalServerPort
    private int port;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @DisplayName("Production CORS allows official Vercel & Capacitor origins and rejects wildcards, localhost, and unknown origins")
    void productionCorsAllowsOnlyOfficialOrigins() throws Exception {
        for (String allowed : List.of(
                "https://frontend-tiktok-ui.vercel.app",
                "https://home-hub-tiktok-ui.vercel.app",
                "https://localhost",
                "capacitor://localhost",
                "ionic://localhost")) {
            mockMvc.perform(options("/api/auth/login")
                            .header("Origin", allowed)
                            .header("Access-Control-Request-Method", "POST")
                            .header("Access-Control-Request-Headers", "content-type"))
                    .andExpect(status().isOk())
                    .andExpect(header().string("Access-Control-Allow-Origin", allowed))
                    .andExpect(header().string("Access-Control-Allow-Credentials", "true"));
        }

        for (String rejected : List.of(
                "https://frontend-tiktok-ui-git-feature.vercel.app",
                "https://home-hub-tiktok-ui-preview.vercel.app",
                "https://evil-attacker.vercel.app",
                "http://localhost:5173",
                "http://127.0.0.1:5173",
                "https://localhost:8443")) {
            mockMvc.perform(options("/api/auth/login")
                            .header("Origin", rejected)
                            .header("Access-Control-Request-Method", "POST")
                            .header("Access-Control-Request-Headers", "content-type"))
                    .andExpect(status().isForbidden())
                    .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
        }
    }

    @Test
    @DisplayName("Production WebSocket /ws-chat handshake allows official origins and rejects localhost/wildcard/unknown origins")
    void productionWebSocketHandshakeRestrictsOrigins() throws Exception {
        StandardWebSocketClient client = new StandardWebSocketClient();
        URI wsUri = URI.create("ws://localhost:" + port + "/ws-chat");

        for (String allowed : List.of(
                "https://frontend-tiktok-ui.vercel.app",
                "https://home-hub-tiktok-ui.vercel.app",
                "https://localhost",
                "capacitor://localhost")) {
            WebSocketHttpHeaders headers = new WebSocketHttpHeaders();
            headers.setOrigin(allowed);
            try (WebSocketSession session = client.execute(new TextWebSocketHandler(), headers, wsUri)
                    .get(5, TimeUnit.SECONDS)) {
                assertTrue(session.isOpen(), "Expected WebSocket handshake to succeed for origin: " + allowed);
            }
        }

        for (String rejected : List.of(
                "https://frontend-tiktok-ui-pr123.vercel.app",
                "http://localhost:5173",
                "https://localhost:8443",
                "https://evil-attacker.com")) {
            WebSocketHttpHeaders headers = new WebSocketHttpHeaders();
            headers.setOrigin(rejected);
            assertThrows(Exception.class, () ->
                    client.execute(new TextWebSocketHandler(), headers, wsUri).get(5, TimeUnit.SECONDS),
                    "Expected WebSocket handshake to be rejected for origin: " + rejected);
        }
    }

    @Test
    @DisplayName("Production profile strips wildcard and localhost origins even if injected via env var")
    void productionProfileStripsWildcardsAndLocalhostFromEnv() {
        MockEnvironment prodEnv = new MockEnvironment();
        prodEnv.setActiveProfiles("prod");
        SecurityConfig cfg = new SecurityConfig(jwtAuthenticationFilter, objectMapper, prodEnv);
        ReflectionTestUtils.setField(cfg, "allowedOrigins",
                "https://frontend-tiktok-ui.vercel.app,https://frontend-tiktok-ui-*.vercel.app,https://home-hub-tiktok-ui-*.vercel.app,http://localhost:*,http://127.0.0.1:*,https://localhost:*,*");
        ReflectionTestUtils.setField(cfg, "frontendUrl", "https://frontend-tiktok-ui.vercel.app");

        List<String> resolved = cfg.resolveAllowedOriginPatterns();
        assertTrue(resolved.contains("https://frontend-tiktok-ui.vercel.app"));
        assertTrue(resolved.contains("https://home-hub-tiktok-ui.vercel.app"));
        assertTrue(resolved.contains("https://localhost"));
        assertTrue(resolved.contains("capacitor://localhost"));
        assertTrue(resolved.contains("ionic://localhost"));
        assertFalse(resolved.stream().anyMatch(o -> o.contains("*")));
        assertFalse(resolved.stream().anyMatch(o -> o.startsWith("http://localhost")));
        assertFalse(resolved.stream().anyMatch(o -> o.startsWith("http://127.0.0.1")));
    }

    @Test
    @DisplayName("Development profile keeps localhost and 127.0.0.1 origins working")
    void developmentProfileAllowsLocalhostOrigins() {
        MockEnvironment devEnv = new MockEnvironment();
        devEnv.setActiveProfiles("dev");
        SecurityConfig cfg = new SecurityConfig(jwtAuthenticationFilter, objectMapper, devEnv);
        ReflectionTestUtils.setField(cfg, "allowedOrigins", "http://localhost:*,http://127.0.0.1:*");
        ReflectionTestUtils.setField(cfg, "frontendUrl", "http://localhost:5173");

        List<String> resolved = cfg.resolveAllowedOriginPatterns();
        assertTrue(resolved.contains("http://localhost:*"));
        assertTrue(resolved.contains("http://127.0.0.1:*"));
        assertTrue(resolved.contains("http://localhost:5173"));
    }

    @Test
    @DisplayName("Public REST health endpoint responds normally with official production origin")
    void restHealthWorksWithOfficialOrigin() throws Exception {
        mockMvc.perform(get("/api/health")
                        .header("Origin", "https://frontend-tiktok-ui.vercel.app"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "https://frontend-tiktok-ui.vercel.app"))
                .andExpect(header().string("Access-Control-Allow-Credentials", "true"))
                .andExpect(header().string("Vary", containsString("Origin")));
    }
}
