package com.buildingcare;

import com.buildingcare.config.DataInitializer;
import com.buildingcare.config.DemoDataSeeder;
import com.buildingcare.entity.User;
import com.buildingcare.entity.enums.RoleCode;
import com.buildingcare.entity.enums.UserStatus;
import com.buildingcare.repository.*;
import com.buildingcare.security.CustomUserDetails;
import com.buildingcare.security.JwtService;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.http.MediaType;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("prod")
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:buildingcare_prod_test;MODE=MySQL;DB_CLOSE_DELAY=-1;DATABASE_TO_UPPER=false",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.MySQLDialect",
        "app.jwt.secret=VGVzdEp3dFNlY3JldEtleUZvckJ1aWxkaW5nQ2FyZUFwaVRlc3RzMTIzNDU2Nzg5MA==",
        "app.jwt.cookie-secure=false",
        "app.demo-accounts.enabled=true",
        "app.demo-accounts.password=1",
        "app.seed.enabled=true",
        "app.seed.default-password=1",
        "app.bootstrap-admin.username=prodadmin",
        "app.bootstrap-admin.password=ProdAdminPass123",
        "app.bootstrap-admin.email=prodadmin@buildingcare.local",
        "app.ai.enabled=false"
})
class ProductionSecurityConfigTest {

    @Autowired
    private ApplicationContext applicationContext;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private RoleRepository roleRepository;
    @Autowired
    private ResidentRepository residentRepository;
    @Autowired
    private ComplaintCategoryRepository categoryRepository;
    @Autowired
    private FeeTypeRepository feeTypeRepository;
    @Autowired
    private SystemSettingRepository settingRepository;
    @Autowired
    private PaymentAccountRepository paymentAccountRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private ObjectProvider<DemoDataSeeder> demoDataSeederProvider;
    @Autowired
    private DataInitializer dataInitializer;
    @Autowired
    private JwtService jwtService;
    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @DisplayName("Production profile disables DemoDataSeeder, demo accounts, and demo bank account even if flags are set")
    void productionProfileNeverSeedsDemoAccountsOrDataset() {
        assertTrue(applicationContext.getBeansOfType(DemoDataSeeder.class).isEmpty(),
                "DemoDataSeeder bean must not be loaded in prod profile");

        for (String demoUsername : List.of("admin", "manager", "accountant", "tech1", "tech2", "resident1", "resident2")) {
            assertTrue(userRepository.findByUsernameWithRoles(demoUsername).isEmpty(),
                    "Demo account must not exist in prod profile: " + demoUsername);
        }
        assertEquals(0, paymentAccountRepository.count(),
                "Hardcoded Vietcombank demo payment account must not be seeded in prod profile");
    }

    @Test
    @DisplayName("Render profile also blocks demo account initialization and hardcoded demo payment accounts")
    void renderProfileBlocksDemoAccountInitialization() {
        long userCountBefore = userRepository.count();
        MockEnvironment renderEnv = new MockEnvironment();
        renderEnv.setActiveProfiles("render");

        DataInitializer renderInitializer = new DataInitializer(
                roleRepository,
                userRepository,
                residentRepository,
                categoryRepository,
                feeTypeRepository,
                settingRepository,
                paymentAccountRepository,
                passwordEncoder,
                demoDataSeederProvider,
                renderEnv
        );
        ReflectionTestUtils.setField(renderInitializer, "demoAccountsEnabled", true);
        ReflectionTestUtils.setField(renderInitializer, "demoAccountsPassword", "1");
        ReflectionTestUtils.setField(renderInitializer, "seedEnabled", true);
        ReflectionTestUtils.setField(renderInitializer, "seedDefaultPassword", "1");

        renderInitializer.run();

        assertEquals(userCountBefore, userRepository.count());
        assertEquals(0, paymentAccountRepository.count());
    }

    @Test
    @DisplayName("Bootstrap Admin creates initial admin safely, never overwrites existing admin, and rejects weak passwords in production")
    void bootstrapAdminSafeAndRejectsWeakPasswordInProd() {
        User admin = userRepository.findByUsernameWithRoles("prodadmin").orElseThrow();
        assertEquals(UserStatus.ACTIVE, admin.getStatus());
        assertTrue(admin.getUserRoles().stream().anyMatch(ur -> ur.getRole().getCode() == RoleCode.ADMIN));
        String originalHash = admin.getPasswordHash();

        ReflectionTestUtils.setField(dataInitializer, "bootstrapAdminPassword", "AnotherStrongPass999");
        dataInitializer.bootstrapAdminIfConfigured();
        User unchanged = userRepository.findByUsernameWithRoles("prodadmin").orElseThrow();
        assertEquals(originalHash, unchanged.getPasswordHash(),
                "Existing admin password hash must never be overwritten");

        ReflectionTestUtils.setField(dataInitializer, "bootstrapAdminUsername", "secondadmin");
        ReflectionTestUtils.setField(dataInitializer, "bootstrapAdminEmail", "secondadmin@buildingcare.local");
        dataInitializer.bootstrapAdminIfConfigured();
        assertTrue(userRepository.findByUsernameWithRoles("secondadmin").isEmpty(),
                "Must not bootstrap a duplicate admin when an active ADMIN already exists");

        ReflectionTestUtils.setField(dataInitializer, "bootstrapAdminUsername", "weakadmin");
        ReflectionTestUtils.setField(dataInitializer, "bootstrapAdminPassword", "1");
        assertThrows(IllegalStateException.class, () -> dataInitializer.bootstrapAdminIfConfigured());

        ReflectionTestUtils.setField(dataInitializer, "bootstrapAdminUsername", "prodadmin");
        ReflectionTestUtils.setField(dataInitializer, "bootstrapAdminPassword", "ProdAdminPass123");
        ReflectionTestUtils.setField(dataInitializer, "bootstrapAdminEmail", "prodadmin@buildingcare.local");
    }

    @Test
    @DisplayName("Auth login & refresh hide refreshToken from JSON body, use HttpOnly cookie, and reject demo logins")
    void authResponsesOmitRefreshTokenFromJsonAndRejectDemoLogin() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", "admin",
                                "password", "1"
                        ))))
                .andExpect(status().isUnauthorized());

        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", "prodadmin",
                                "password", "ProdAdminPass123"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.data.refreshToken").doesNotExist())
                .andExpect(cookie().exists("bc_refresh_token"))
                .andExpect(cookie().httpOnly("bc_refresh_token", true))
                .andReturn();

        Cookie refreshCookie = loginResult.getResponse().getCookie("bc_refresh_token");
        assertNotNull(refreshCookie);

        mockMvc.perform(post("/api/auth/refresh")
                        .cookie(refreshCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.data.refreshToken").doesNotExist())
                .andExpect(cookie().exists("bc_refresh_token"));
    }

    @Test
    @DisplayName("JwtService requires strong secret in prod/render and rejects locked or disabled users")
    void jwtServiceEnforcesStrongSecretInProdAndUserEnabledCheck() {
        for (String profile : List.of("prod", "render")) {
            JwtService missingSecretService = new JwtService();
            MockEnvironment env = new MockEnvironment();
            env.setActiveProfiles(profile);
            ReflectionTestUtils.setField(missingSecretService, "environment", env);
            ReflectionTestUtils.setField(missingSecretService, "configuredSecret", "");
            assertThrows(IllegalStateException.class, missingSecretService::init,
                    "Blank JWT secret must fail fast in " + profile);

            JwtService shortSecretService = new JwtService();
            ReflectionTestUtils.setField(shortSecretService, "environment", env);
            ReflectionTestUtils.setField(shortSecretService, "configuredSecret", "short");
            assertThrows(IllegalStateException.class, shortSecretService::init,
                    "Short JWT secret must fail fast in " + profile);

            JwtService validService = new JwtService();
            ReflectionTestUtils.setField(validService, "environment", env);
            ReflectionTestUtils.setField(validService, "configuredSecret",
                    "VGVzdEp3dFNlY3JldEtleUZvckJ1aWxkaW5nQ2FyZUFwaVRlc3RzMTIzNDU2Nzg5MA==");
            ReflectionTestUtils.setField(validService, "accessExpirationMs", 900000L);
            assertDoesNotThrow(validService::init);
        }

        User activeUser = userRepository.findByUsernameWithRoles("prodadmin").orElseThrow();
        CustomUserDetails activeDetails = new CustomUserDetails(activeUser);
        String token = jwtService.generateAccessToken(activeDetails);
        assertTrue(jwtService.isTokenValid(token, activeDetails));

        User lockedUser = User.builder()
                .id(activeUser.getId())
                .username(activeUser.getUsername())
                .passwordHash(activeUser.getPasswordHash())
                .fullName(activeUser.getFullName())
                .status(UserStatus.LOCKED)
                .userRoles(activeUser.getUserRoles())
                .build();
        CustomUserDetails lockedDetails = new CustomUserDetails(lockedUser);
        assertFalse(jwtService.isTokenValid(token, lockedDetails));

        CustomUserDetails disabledDetails = new CustomUserDetails(activeUser) {
            @Override
            public boolean isEnabled() {
                return false;
            }
        };
        assertFalse(jwtService.isTokenValid(token, disabledDetails));
    }

    @Test
    @DisplayName("CORS allows official Vercel Production domain & localhost, handles preflight OPTIONS without JWT, and blocks arbitrary domains")
    void corsAllowsVercelProductionAndLocalhostAndBlocksArbitraryOrigins() throws Exception {
        for (String vercelOrigin : List.of(
                "https://frontend-tiktok-ui.vercel.app",
                "https://home-hub-tiktok-ui.vercel.app")) {

            // 1. Preflight OPTIONS for /api/auth/login from Vercel Production
            mockMvc.perform(options("/api/auth/login")
                            .header("Origin", vercelOrigin)
                            .header("Access-Control-Request-Method", "POST")
                            .header("Access-Control-Request-Headers", "content-type"))
                    .andExpect(status().isOk())
                    .andExpect(header().string("Access-Control-Allow-Origin", vercelOrigin))
                    .andExpect(header().string("Access-Control-Allow-Credentials", "true"))
                    .andExpect(header().string("Access-Control-Allow-Methods", containsString("POST")))
                    .andExpect(header().string("Access-Control-Allow-Headers", containsString("content-type")));

            // 2. Preflight OPTIONS for protected endpoint with Authorization header
            mockMvc.perform(options("/api/auth/me")
                            .header("Origin", vercelOrigin)
                            .header("Access-Control-Request-Method", "GET")
                            .header("Access-Control-Request-Headers", "authorization,content-type"))
                    .andExpect(status().isOk())
                    .andExpect(header().string("Access-Control-Allow-Origin", vercelOrigin))
                    .andExpect(header().string("Access-Control-Allow-Credentials", "true"))
                    .andExpect(header().string("Access-Control-Allow-Headers", containsString("authorization")));
        }

        String vercelOrigin = "https://frontend-tiktok-ui.vercel.app";

        // 3. Localhost dev origin still allowed
        mockMvc.perform(options("/api/auth/login")
                        .header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "content-type"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"))
                .andExpect(header().string("Access-Control-Allow-Credentials", "true"));

        // 4. Arbitrary third-party origin is rejected (403 Invalid CORS request, no ACAO header)
        mockMvc.perform(options("/api/auth/login")
                        .header("Origin", "https://evil-attacker.vercel.app")
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "content-type"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));

        // 5. Actual POST /api/auth/login -> refresh -> me -> logout from Vercel Origin
        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .header("Origin", vercelOrigin)
                        .header("X-Forwarded-Proto", "https")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", "prodadmin",
                                "password", "ProdAdminPass123"
                        ))))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", vercelOrigin))
                .andExpect(header().string("Access-Control-Allow-Credentials", "true"))
                .andReturn();

        String token = objectMapper.readTree(loginResult.getResponse().getContentAsString())
                .path("data").path("accessToken").asText();
        Cookie refreshCookie = loginResult.getResponse().getCookie("bc_refresh_token");
        assertNotNull(refreshCookie);

        mockMvc.perform(get("/api/auth/me")
                        .header("Origin", vercelOrigin)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", vercelOrigin))
                .andExpect(header().string("Access-Control-Allow-Credentials", "true"));

        mockMvc.perform(post("/api/auth/refresh")
                        .header("Origin", vercelOrigin)
                        .header("X-Forwarded-Proto", "https")
                        .cookie(refreshCookie))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", vercelOrigin))
                .andExpect(header().string("Access-Control-Allow-Credentials", "true"));

        mockMvc.perform(post("/api/auth/logout")
                        .header("Origin", vercelOrigin)
                        .header("X-Forwarded-Proto", "https")
                        .cookie(refreshCookie))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", vercelOrigin))
                .andExpect(header().string("Access-Control-Allow-Credentials", "true"));
    }

    @Test
    @DisplayName("Capacitor Android/iOS origins pass CORS preflight and support Secure Storage refresh token rotation without exposing token to Web")
    void capacitorNativeOriginsAndMobileRefreshTokenFlow() throws Exception {
        for (String nativeOrigin : List.of("capacitor://localhost", "https://localhost")) {
            mockMvc.perform(options("/api/auth/login")
                            .header("Origin", nativeOrigin)
                            .header("Access-Control-Request-Method", "POST")
                            .header("Access-Control-Request-Headers", "content-type,x-client-platform"))
                    .andExpect(status().isOk())
                    .andExpect(header().string("Access-Control-Allow-Origin", nativeOrigin))
                    .andExpect(header().string("Access-Control-Allow-Credentials", "true"));
        }

        // Web origin spoofing X-Client-Platform must still NOT receive refreshToken in JSON
        mockMvc.perform(post("/api/auth/login")
                        .header("Origin", "https://frontend-tiktok-ui.vercel.app")
                        .header("X-Client-Platform", "android")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", "prodadmin",
                                "password", "ProdAdminPass123"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.refreshToken").doesNotExist());

        // Genuine Capacitor iOS login receives refreshToken for Secure Storage and rotates via JSON body
        MvcResult iosLogin = mockMvc.perform(post("/api/auth/login")
                        .header("Origin", "capacitor://localhost")
                        .header("X-Client-Platform", "ios")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", "prodadmin",
                                "password", "ProdAdminPass123"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.data.refreshToken").isNotEmpty())
                .andReturn();

        String mobileRefresh = objectMapper.readTree(iosLogin.getResponse().getContentAsString())
                .path("data").path("refreshToken").asText();

        MvcResult iosRefresh = mockMvc.perform(post("/api/auth/refresh")
                        .header("Origin", "capacitor://localhost")
                        .header("X-Client-Platform", "ios")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("refreshToken", mobileRefresh))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.data.refreshToken").isNotEmpty())
                .andReturn();

        String rotatedRefresh = objectMapper.readTree(iosRefresh.getResponse().getContentAsString())
                .path("data").path("refreshToken").asText();
        assertNotEquals(mobileRefresh, rotatedRefresh);

        mockMvc.perform(post("/api/auth/logout")
                        .header("Origin", "capacitor://localhost")
                        .header("X-Client-Platform", "ios")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("refreshToken", rotatedRefresh))))
                .andExpect(status().isOk());

        // Android Capacitor (https://localhost) prefers Secure Storage refreshToken over stale WebView cookie
        MvcResult androidLogin = mockMvc.perform(post("/api/auth/login")
                        .header("Origin", "https://localhost")
                        .header("X-Client-Platform", "android")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", "prodadmin",
                                "password", "ProdAdminPass123"
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.data.refreshToken").isNotEmpty())
                .andReturn();

        String androidRefresh = objectMapper.readTree(androidLogin.getResponse().getContentAsString())
                .path("data").path("refreshToken").asText();

        mockMvc.perform(post("/api/auth/refresh")
                        .header("Origin", "https://localhost")
                        .header("X-Client-Platform", "android")
                        .cookie(new Cookie("bc_refresh_token", "stale-revoked-cookie-token"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("refreshToken", androidRefresh))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.data.refreshToken").isNotEmpty());
    }
}
