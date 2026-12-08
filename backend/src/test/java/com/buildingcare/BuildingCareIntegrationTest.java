package com.buildingcare;

import com.buildingcare.entity.*;
import com.buildingcare.entity.enums.*;
import com.buildingcare.repository.*;
import com.buildingcare.security.JwtService;
import com.buildingcare.security.PasswordResetRateLimiter;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class BuildingCareIntegrationTest {

        @Autowired
        private MockMvc mockMvc;
        @Autowired
        private ObjectMapper objectMapper;
        @Autowired
        private PasswordEncoder passwordEncoder;
        @Autowired
        private RoleRepository roleRepository;
        @Autowired
        private UserRepository userRepository;
        @Autowired
        private RefreshTokenRepository refreshTokenRepository;
        @Autowired
        private BuildingRepository buildingRepository;
        @Autowired
        private FloorRepository floorRepository;
        @Autowired
        private ApartmentRepository apartmentRepository;
        @Autowired
        private ResidentRepository residentRepository;
        @Autowired
        private ApartmentResidentRepository apartmentResidentRepository;
        @Autowired
        private VehicleRepository vehicleRepository;
        @Autowired
        private ComplaintCategoryRepository categoryRepository;
        @Autowired
        private ComplaintRepository complaintRepository;
        @Autowired
        private ComplaintAssignmentRepository assignmentRepository;
        @Autowired
        private ComplaintCommentRepository commentRepository;
        @Autowired
        private ComplaintStatusHistoryRepository historyRepository;
        @Autowired
        private ComplaintRatingRepository ratingRepository;
        @Autowired
        private FeeTypeRepository feeTypeRepository;
        @Autowired
        private InvoiceRepository invoiceRepository;
        @Autowired
        private PaymentRepository paymentRepository;
        @Autowired
        private NotificationRepository notificationRepository;
        @Autowired
        private ActivityLogRepository activityLogRepository;
        @Autowired
        private ApartmentOwnerRepository apartmentOwnerRepository;
        @Autowired
        private ResidencyRequestRepository residencyRequestRepository;
        @Autowired
        private ResidencyDocumentRepository residencyDocumentRepository;
        @Autowired
        private ResidentInvitationRepository residentInvitationRepository;
        @Autowired
        private ResidencyRelationshipLogRepository residencyRelationshipLogRepository;
        @Autowired
        private PasswordResetTokenRepository passwordResetTokenRepository;
        @Autowired
        private PasswordResetRateLimiter passwordResetRateLimiter;
        @Autowired
        private JwtService jwtService;
        @MockitoBean
        private JavaMailSender javaMailSender;

        @Value("${app.jwt.secret}")
        private String jwtSecret;

        private User adminUser, managerUser, accountantUser, tech1User, tech2User, resident1User, resident2User,
                        lockedUser;
        private Building buildingA, buildingB;
        private Apartment apt101, apt201;
        private Resident res1, res2;
        private ComplaintCategory catTech;
        private FeeType mgmtFee;

        @BeforeEach
        void setUp() {
                passwordResetRateLimiter.clear();
                reset(javaMailSender);
                when(javaMailSender.createMimeMessage())
                                .thenAnswer(inv -> new MimeMessage(Session.getInstance(new Properties())));

                notificationRepository.deleteAll();
                activityLogRepository.deleteAll();
                paymentRepository.deleteAll();
                invoiceRepository.deleteAll();
                ratingRepository.deleteAll();
                historyRepository.deleteAll();
                commentRepository.deleteAll();
                assignmentRepository.deleteAll();
                complaintRepository.deleteAll();
                vehicleRepository.deleteAll();
                residencyRelationshipLogRepository.deleteAll();
                residencyDocumentRepository.deleteAll();
                residentInvitationRepository.deleteAll();
                residencyRequestRepository.deleteAll();
                apartmentOwnerRepository.deleteAll();
                apartmentResidentRepository.deleteAll();
                residentRepository.deleteAll();
                apartmentRepository.deleteAll();
                floorRepository.deleteAll();
                buildingRepository.deleteAll();
                passwordResetTokenRepository.deleteAll();
                refreshTokenRepository.deleteAll();
                userRepository.deleteAll();

                adminUser = createUser("admin", RoleCode.ADMIN, UserStatus.ACTIVE);
                managerUser = createUser("manager", RoleCode.MANAGER, UserStatus.ACTIVE);
                accountantUser = createUser("accountant", RoleCode.ACCOUNTANT, UserStatus.ACTIVE);
                tech1User = createUser("tech1", RoleCode.TECHNICIAN, UserStatus.ACTIVE);
                tech2User = createUser("tech2", RoleCode.TECHNICIAN, UserStatus.ACTIVE);
                resident1User = createUser("resident1", RoleCode.RESIDENT, UserStatus.ACTIVE);
                resident2User = createUser("resident2", RoleCode.RESIDENT, UserStatus.ACTIVE);
                lockedUser = createUser("locked_user", RoleCode.RESIDENT, UserStatus.LOCKED);

                buildingA = buildingRepository.save(Building.builder().code("A").name("Tòa A").status("ACTIVE").build());
                buildingB = buildingRepository.save(Building.builder().code("B").name("Tòa B").status("ACTIVE").build());

                Floor f1 = floorRepository.save(Floor.builder().building(buildingA).floorNumber(1).name("Tầng 1").build());
                apt101 = apartmentRepository.save(Apartment.builder()
                                .building(buildingA).floor(f1).floorNumber(1).apartmentNumber("01")
                                .apartmentCode("A0101").area(new BigDecimal("70.00")).roomCount(2)
                                .status(ApartmentStatus.OCCUPIED).build());
                apt201 = apartmentRepository.save(Apartment.builder()
                                .building(buildingA).floor(f1).floorNumber(1).apartmentNumber("02")
                                .apartmentCode("A0102").area(new BigDecimal("85.00")).roomCount(3)
                                .status(ApartmentStatus.OCCUPIED).build());

                res1 = residentRepository.save(Resident.builder()
                                .user(resident1User).fullName("Cư dân 1").idCardNumber("001000000001")
                                .phone("0901111111").build());
                res2 = residentRepository.save(Resident.builder()
                                .user(resident2User).fullName("Cư dân 2").idCardNumber("001000000002")
                                .phone("0902222222").build());

                apartmentResidentRepository.save(ApartmentResident.builder()
                                .apartment(apt101).resident(res1).relationshipType(RelationshipType.OWNER)
                                .startDate(LocalDate.now().minusMonths(1)).primaryResident(true).active(true).build());
                apartmentResidentRepository.save(ApartmentResident.builder()
                                .apartment(apt201).resident(res2).relationshipType(RelationshipType.OWNER)
                                .startDate(LocalDate.now().minusMonths(1)).primaryResident(true).active(true).build());

                catTech = categoryRepository.findByCode("TECHNICAL").orElseThrow();
                mgmtFee = feeTypeRepository.findByCode("MANAGEMENT_FEE").orElseThrow();
        }

        private User createUser(String username, RoleCode roleCode, UserStatus status) {
                User u = User.builder()
                                .username(username)
                                .passwordHash(passwordEncoder.encode("Secret@123"))
                                .fullName(username.toUpperCase())
                                .email(username + "@test.local")
                                .status(status)
                                .build();
                Role role = roleRepository.findByCode(roleCode).orElseThrow();
                u.setUserRoles(Set.of(UserRole.builder().user(u).role(role).build()));
                return userRepository.save(u);
        }

        private String loginAndGetToken(String username) throws Exception {
                MvcResult res = mockMvc.perform(post("/api/auth/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(
                                                Map.of("username", username, "password", "Secret@123"))))
                                .andExpect(status().isOk())
                                .andReturn();
                JsonNode root = objectMapper.readTree(res.getResponse().getContentAsString());
                return root.path("data").path("accessToken").asText();
        }

        private String registerAndGetToken(String username) throws Exception {
                MvcResult res = mockMvc.perform(post("/api/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of(
                                                "username", username,
                                                "password", "Secret@123",
                                                "confirmPassword", "Secret@123",
                                                "fullName", username.toUpperCase(),
                                                "phone", "0908887777",
                                                "email", username + "@test.local"))))
                                .andExpect(status().isOk())
                                .andReturn();
                JsonNode root = objectMapper.readTree(res.getResponse().getContentAsString());
                return root.path("data").path("accessToken").asText();
        }

        @Test
        @DisplayName("Register: success, RESIDENT role enforced, duplicate email/phone conflict, password policy & confirmPassword")
        void registerScenarios() throws Exception {
                // 1. Register success (even if client tries passing roles, only RESIDENT is assigned)
                MvcResult regRes = mockMvc.perform(post("/api/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of(
                                                "username", "newresident",
                                                "password", "Secret@123",
                                                "confirmPassword", "Secret@123",
                                                "fullName", "Cư dân mới",
                                                "email", "newresident@test.local",
                                                "phone", "0909998888",
                                                "roles", Set.of("ADMIN")))))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.success").value(true))
                                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                                .andExpect(jsonPath("$.data.user.username").value("newresident"))
                                .andExpect(jsonPath("$.data.user.roles", hasSize(1)))
                                .andExpect(jsonPath("$.data.user.roles[0]").value("RESIDENT"))
                                .andExpect(jsonPath("$.data.user.residentId").value(notNullValue()))
                                .andExpect(cookie().exists("bc_refresh_token"))
                                .andReturn();

                String newToken = objectMapper.readTree(regRes.getResponse().getContentAsString())
                                .path("data").path("accessToken").asText();

                // 2. Newly registered resident can access resident dashboard/read endpoints without 403
                mockMvc.perform(get("/api/dashboard/resident")
                                .header("Authorization", "Bearer " + newToken))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.data.apartmentCodes", empty()));

                mockMvc.perform(get("/api/apartments/my")
                                .header("Authorization", "Bearer " + newToken))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.data", empty()));

                mockMvc.perform(get("/api/residents/me")
                                .header("Authorization", "Bearer " + newToken))
                                .andExpect(status().isOk());

                // 3. Cannot access admin endpoints -> 403
                mockMvc.perform(get("/api/users")
                                .header("Authorization", "Bearer " + newToken))
                                .andExpect(status().isForbidden());

                // 4. Duplicate email -> 409
                mockMvc.perform(post("/api/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of(
                                                "fullName", "Another Name",
                                                "email", "newresident@test.local",
                                                "phone", "0901234001",
                                                "password", "Secret@123",
                                                "confirmPassword", "Secret@123"))))
                                .andExpect(status().isConflict());

                // 5. Duplicate phone -> 409
                mockMvc.perform(post("/api/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of(
                                                "fullName", "Another Name",
                                                "email", "another@test.local",
                                                "phone", "0909998888",
                                                "password", "Secret@123",
                                                "confirmPassword", "Secret@123"))))
                                .andExpect(status().isConflict());

                // 6. Invalid password policy / mismatched confirmPassword / invalid phone -> 400
                mockMvc.perform(post("/api/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of(
                                                "fullName", "Invalid User",
                                                "email", "badpass@test.local",
                                                "phone", "0901234002",
                                                "password", "weak",
                                                "confirmPassword", "weak"))))
                                .andExpect(status().isBadRequest());

                mockMvc.perform(post("/api/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of(
                                                "fullName", "Mismatch User",
                                                "email", "mismatch@test.local",
                                                "phone", "0901234003",
                                                "password", "Secret@123",
                                                "confirmPassword", "Secret@999"))))
                                .andExpect(status().isBadRequest());

                mockMvc.perform(post("/api/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of(
                                                "fullName", "Bad Phone",
                                                "email", "badphone@test.local",
                                                "phone", "12345",
                                                "password", "Secret@123",
                                                "confirmPassword", "Secret@123"))))
                                .andExpect(status().isBadRequest());

                // 7. Newly registered user can login afterwards by username or email
                loginAndGetToken("newresident");
                loginAndGetToken("newresident@test.local");

                // 8. Register with email only (matching frontend form without username) and login using email
                mockMvc.perform(post("/api/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of(
                                                "fullName", "Cư dân Email",
                                                "email", "emailonly@test.local",
                                                "phone", "0903334444",
                                                "password", "Secret@123",
                                                "confirmPassword", "Secret@123"))))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.data.user.email").value("emailonly@test.local"))
                                .andExpect(jsonPath("$.data.user.roles", hasSize(1)))
                                .andExpect(jsonPath("$.data.user.roles[0]").value("RESIDENT"));

                loginAndGetToken("emailonly@test.local");
        }

        @Test
        @DisplayName("Forgot & Reset Password: valid flow, non-existent email, rate limit, mail error, invalid/expired/used tokens")
        void forgotAndResetPasswordScenarios() throws Exception {
                // 1. Non-existent email -> 200 OK with generic message, no token created, no email sent
                mockMvc.perform(post("/api/auth/forgot-password")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of("email", "nobody@test.local"))))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.success").value(true));
                verify(javaMailSender, never()).send(any(MimeMessage.class));
                assertEquals(0, passwordResetTokenRepository.count());

                // 2. Valid email -> 200 OK, hashed token stored in DB, email sent with raw token link
                mockMvc.perform(post("/api/auth/forgot-password")
                                .header("X-Forwarded-For", "10.0.0.10")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of("email", "resident1@test.local"))))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.success").value(true));

                ArgumentCaptor<MimeMessage> msgCaptor = ArgumentCaptor.forClass(MimeMessage.class);
                verify(javaMailSender, times(1)).send(msgCaptor.capture());
                assertEquals(1, passwordResetTokenRepository.count());

                String rawHtml = extractEmailBody(msgCaptor.getValue());
                Matcher matcher = Pattern.compile("token=([A-Za-z0-9_-]+)").matcher(rawHtml);
                assertTrue(matcher.find(), "Reset token link must be present in email");
                String rawToken = matcher.group(1);

                // Ensure raw token is NOT stored plaintext in DB (only SHA-256 hash)
                PasswordResetToken storedToken = passwordResetTokenRepository.findAll().get(0);
                assertNotEquals(rawToken, storedToken.getTokenHash());
                assertEquals(jwtService.hashToken(rawToken), storedToken.getTokenHash());

                // 3. Invalid new password policy -> 400
                mockMvc.perform(post("/api/auth/reset-password")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of(
                                                "token", rawToken,
                                                "newPassword", "weak",
                                                "confirmPassword", "weak"))))
                                .andExpect(status().isBadRequest());

                // 4. Non-existent token -> 400
                mockMvc.perform(post("/api/auth/reset-password")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of(
                                                "token", "invalid-token-does-not-exist",
                                                "newPassword", "NewPass@123",
                                                "confirmPassword", "NewPass@123"))))
                                .andExpect(status().isBadRequest());

                // 5. Valid reset password -> 200 OK, password updated, token marked used
                mockMvc.perform(post("/api/auth/reset-password")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of(
                                                "token", rawToken,
                                                "newPassword", "NewPass@123",
                                                "confirmPassword", "NewPass@123"))))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.success").value(true));

                // Old password fails, new password succeeds
                mockMvc.perform(post("/api/auth/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(
                                                Map.of("username", "resident1@test.local", "password", "Secret@123"))))
                                .andExpect(status().isUnauthorized());

                mockMvc.perform(post("/api/auth/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(
                                                Map.of("username", "resident1@test.local", "password", "NewPass@123"))))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.data.accessToken").isNotEmpty());

                // 6. Reusing already-used token -> 400
                mockMvc.perform(post("/api/auth/reset-password")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of(
                                                "token", rawToken,
                                                "newPassword", "AnotherPass@123",
                                                "confirmPassword", "AnotherPass@123"))))
                                .andExpect(status().isBadRequest());

                // 7. Expired token -> 400
                String expiredRaw = jwtService.generateOpaqueRefreshToken();
                passwordResetTokenRepository.save(PasswordResetToken.builder()
                                .user(resident2User)
                                .tokenHash(jwtService.hashToken(expiredRaw))
                                .expiresAt(LocalDateTime.now().minusMinutes(5))
                                .used(false)
                                .build());
                mockMvc.perform(post("/api/auth/reset-password")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of(
                                                "token", expiredRaw,
                                                "newPassword", "NewPass@123",
                                                "confirmPassword", "NewPass@123"))))
                                .andExpect(status().isBadRequest());

                // 8. Rate limiting on repeated forgot-password requests -> 429 Too Many Requests
                passwordResetRateLimiter.clear();
                for (int i = 0; i < 3; i++) {
                        mockMvc.perform(post("/api/auth/forgot-password")
                                        .header("X-Forwarded-For", "10.0.0.20")
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(objectMapper.writeValueAsString(Map.of("email", "spam@test.local"))))
                                        .andExpect(status().isOk());
                }
                mockMvc.perform(post("/api/auth/forgot-password")
                                .header("X-Forwarded-For", "10.0.0.20")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of("email", "spam@test.local"))))
                                .andExpect(status().isTooManyRequests());

                // 9. Mail delivery failure -> 503 Service Unavailable
                passwordResetRateLimiter.clear();
                doThrow(new MailSendException("SMTP down")).when(javaMailSender).send(any(MimeMessage.class));
                mockMvc.perform(post("/api/auth/forgot-password")
                                .header("X-Forwarded-For", "10.0.0.30")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of("email", "resident2@test.local"))))
                                .andExpect(status().isServiceUnavailable());
        }

        private String extractEmailBody(MimeMessage message) throws Exception {
                Object content = message.getContent();
                if (content instanceof jakarta.mail.Multipart multipart) {
                        for (int i = 0; i < multipart.getCount(); i++) {
                                Object partContent = multipart.getBodyPart(i).getContent();
                                if (partContent instanceof String str) {
                                        return str;
                                }
                                if (partContent instanceof jakarta.mail.Multipart nested) {
                                        for (int j = 0; j < nested.getCount(); j++) {
                                                if (nested.getBodyPart(j).getContent() instanceof String s) {
                                                        return s;
                                                }
                                        }
                                }
                        }
                }
                return String.valueOf(content);
        }

        @Test
        @DisplayName("1-4. Auth: login success, non-existent email, wrong password, locked user, expired JWT")
        void authScenarios() throws Exception {
                // 1. Login success (username and email)
                mockMvc.perform(post("/api/auth/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(
                                                Map.of("username", "admin", "password", "Secret@123"))))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.success").value(true))
                                .andExpect(jsonPath("$.data.accessToken").isNotEmpty());

                mockMvc.perform(post("/api/auth/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(
                                                Map.of("username", "admin@test.local", "password", "Secret@123"))))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.data.accessToken").isNotEmpty());

                // 2. Wrong password & non-existent email
                mockMvc.perform(post("/api/auth/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(
                                                Map.of("username", "admin", "password", "WrongPass"))))
                                .andExpect(status().isUnauthorized());

                mockMvc.perform(post("/api/auth/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(
                                                Map.of("username", "nonexistent@test.local", "password", "Secret@123"))))
                                .andExpect(status().isUnauthorized());

                // 3. Locked user
                mockMvc.perform(post("/api/auth/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(
                                                Map.of("username", "locked_user", "password", "Secret@123"))))
                                .andExpect(status().isLocked());

                // 4. Expired JWT
                byte[] keyBytes = Decoders.BASE64.decode(jwtSecret);
                String expiredJwt = Jwts.builder()
                                .subject("admin")
                                .issuedAt(new Date(System.currentTimeMillis() - 100000))
                                .expiration(new Date(System.currentTimeMillis() - 10000))
                                .signWith(Keys.hmacShaKeyFor(keyBytes))
                                .compact();
                mockMvc.perform(get("/api/auth/me")
                                .header("Authorization", "Bearer " + expiredJwt))
                                .andExpect(status().isUnauthorized());

                // 5. Case-insensitive username login & stale invalid Bearer token ignored on public auth endpoints
                MvcResult loginWithStaleBearer = mockMvc.perform(post("/api/auth/login")
                                .header("Authorization", "Bearer invalid.stale.token")
                                .header("X-Forwarded-Proto", "https")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(
                                                Map.of("username", "Admin", "password", "Secret@123"))))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                                .andExpect(cookie().exists("bc_refresh_token"))
                                .andReturn();
                jakarta.servlet.http.Cookie refreshCookie = loginWithStaleBearer.getResponse().getCookie("bc_refresh_token");
                assertNotNull(refreshCookie);

                // 6. Refresh without cookie/token -> 401
                mockMvc.perform(post("/api/auth/refresh"))
                                .andExpect(status().isUnauthorized());

                // 7. Refresh with valid cookie -> 200 OK & rotated token
                MvcResult refreshRes = mockMvc.perform(post("/api/auth/refresh")
                                .cookie(refreshCookie))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                                .andExpect(cookie().exists("bc_refresh_token"))
                                .andReturn();
                jakarta.servlet.http.Cookie rotatedCookie = refreshRes.getResponse().getCookie("bc_refresh_token");
                assertNotNull(rotatedCookie);

                // Old refresh token is revoked -> 401
                mockMvc.perform(post("/api/auth/refresh")
                                .cookie(refreshCookie))
                                .andExpect(status().isUnauthorized());

                // 8. Logout revokes rotated refresh token & clears cookie -> reuse returns 401
                mockMvc.perform(post("/api/auth/logout")
                                .cookie(rotatedCookie))
                                .andExpect(status().isOk())
                                .andExpect(cookie().maxAge("bc_refresh_token", 0));

                mockMvc.perform(post("/api/auth/refresh")
                                .cookie(rotatedCookie))
                                .andExpect(status().isUnauthorized())
                                .andExpect(cookie().maxAge("bc_refresh_token", 0));

                // 9. Logout MUST preserve user account, roles, and password in DB & allow immediate re-login
                User persistedAdmin = userRepository.findByUsernameWithRoles("admin").orElseThrow();
                assertEquals(UserStatus.ACTIVE, persistedAdmin.getStatus());
                assertTrue(persistedAdmin.getUserRoles().stream().anyMatch(ur -> ur.getRole().getCode() == RoleCode.ADMIN));
                mockMvc.perform(post("/api/auth/login")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(
                                                Map.of("username", "admin", "password", "Secret@123"))))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.data.accessToken").isNotEmpty());

                // 10. Cross-origin HTTPS proxy (Vercel -> Render) upgrades cookie to SameSite=None; Secure on login & logout
                MvcResult crossSiteLogin = mockMvc.perform(post("/api/auth/login")
                                .header("X-Forwarded-Proto", "https")
                                .header("Origin", "http://127.0.0.1:5173")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(
                                                Map.of("username", "manager", "password", "Secret@123"))))
                                .andExpect(status().isOk())
                                .andReturn();
                String setCookieLogin = crossSiteLogin.getResponse().getHeader("Set-Cookie");
                assertNotNull(setCookieLogin);
                assertTrue(setCookieLogin.contains("SameSite=None"));
                assertTrue(setCookieLogin.contains("Secure"));
                assertTrue(setCookieLogin.contains("Path=/api/auth"));

                jakarta.servlet.http.Cookie managerCookie = crossSiteLogin.getResponse().getCookie("bc_refresh_token");
                assertNotNull(managerCookie);
                MvcResult crossSiteLogout = mockMvc.perform(post("/api/auth/logout")
                                .header("X-Forwarded-Proto", "https")
                                .header("Origin", "http://127.0.0.1:5173")
                                .cookie(managerCookie))
                                .andExpect(status().isOk())
                                .andExpect(cookie().maxAge("bc_refresh_token", 0))
                                .andReturn();
                String setCookieLogout = crossSiteLogout.getResponse().getHeader("Set-Cookie");
                assertNotNull(setCookieLogout);
                assertTrue(setCookieLogout.contains("SameSite=None"));
                assertTrue(setCookieLogout.contains("Secure"));
                assertTrue(setCookieLogout.contains("Max-Age=0"));
        }

        @Test
        @DisplayName("5-7, 19-21. RBAC and IDOR ownership isolation")
        void securityAndOwnershipIsolation() throws Exception {
                String resident1Token = loginAndGetToken("resident1");
                String resident2Token = loginAndGetToken("resident2");
                String tech1Token = loginAndGetToken("tech1");

                // 5. Wrong role access
                mockMvc.perform(get("/api/users")
                                .header("Authorization", "Bearer " + resident1Token))
                                .andExpect(status().isForbidden());

                // 21. Non-admin cannot self-escalate roles
                mockMvc.perform(put("/api/users/" + resident1User.getId() + "/roles")
                                .header("Authorization", "Bearer " + resident1Token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of("roles", Set.of("ADMIN")))))
                                .andExpect(status().isForbidden());

                // 6. Resident1 cannot view Apartment 201
                mockMvc.perform(get("/api/apartments/" + apt201.getId())
                                .header("Authorization", "Bearer " + resident1Token))
                                .andExpect(status().isForbidden());

                // 7. Resident1 creates complaint; Resident2 cannot view it
                MvcResult createCompRes = mockMvc.perform(post("/api/complaints")
                                .header("Authorization", "Bearer " + resident1Token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of(
                                                "apartmentId", apt101.getId(),
                                                "categoryId", catTech.getId(),
                                                "title", "Cửa ban công bị kẹt",
                                                "description", "Không đóng chặt được"))))
                                .andExpect(status().isCreated())
                                .andReturn();
                long complaintId = objectMapper.readTree(createCompRes.getResponse().getContentAsString())
                                .path("data").path("id").asLong();

                mockMvc.perform(get("/api/complaints/" + complaintId)
                                .header("Authorization", "Bearer " + resident2Token))
                                .andExpect(status().isForbidden());

                // 19. Invoice created for apt201; Resident1 cannot view it
                String accountantToken = loginAndGetToken("accountant");
                MvcResult invRes = mockMvc.perform(post("/api/invoices")
                                .header("Authorization", "Bearer " + accountantToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of(
                                                "apartmentId", apt201.getId(),
                                                "billingMonth", 12,
                                                "billingYear", 2026))))
                                .andExpect(status().isCreated())
                                .andReturn();
                long invoiceId = objectMapper.readTree(invRes.getResponse().getContentAsString())
                                .path("data").path("id").asLong();

                mockMvc.perform(get("/api/invoices/" + invoiceId)
                                .header("Authorization", "Bearer " + resident1Token))
                                .andExpect(status().isForbidden());

                // 20. Notification belonging to resident2 cannot be marked read by tech1
                Notification notif = notificationRepository.save(Notification.builder()
                                .user(resident2User).title("Thông báo riêng").content("Nội dung")
                                .type(NotificationType.SYSTEM).build());
                mockMvc.perform(patch("/api/notifications/" + notif.getId() + "/read")
                                .header("Authorization", "Bearer " + tech1Token))
                                .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("8-15. Complaint end-to-end workflow, invalid transitions, technician isolation, rating")
        void complaintFullLifecycle() throws Exception {
                String resident1Token = loginAndGetToken("resident1");
                String managerToken = loginAndGetToken("manager");
                String tech1Token = loginAndGetToken("tech1");
                String tech2Token = loginAndGetToken("tech2");

                // 9. Missing required fields -> 400
                mockMvc.perform(post("/api/complaints")
                                .header("Authorization", "Bearer " + resident1Token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of(
                                                "apartmentId", apt101.getId(),
                                                "categoryId", catTech.getId(),
                                                "title", ""))))
                                .andExpect(status().isBadRequest());

                // 8. Valid complaint -> PENDING
                MvcResult createRes = mockMvc.perform(post("/api/complaints")
                                .header("Authorization", "Bearer " + resident1Token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of(
                                                "apartmentId", apt101.getId(),
                                                "categoryId", catTech.getId(),
                                                "title", "Hỏng đèn hành lang",
                                                "description", "Đèn nhấp nháy liên tục",
                                                "priority", "HIGH"))))
                                .andExpect(status().isCreated())
                                .andExpect(jsonPath("$.data.status").value("PENDING"))
                                .andReturn();
                long complaintId = objectMapper.readTree(createRes.getResponse().getContentAsString())
                                .path("data").path("id").asLong();

                // Resident cannot close complaint
                mockMvc.perform(post("/api/complaints/" + complaintId + "/close")
                                .header("Authorization", "Bearer " + resident1Token))
                                .andExpect(status().isForbidden());

                // 10. Manager confirms
                mockMvc.perform(post("/api/complaints/" + complaintId + "/confirm")
                                .header("Authorization", "Bearer " + managerToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of("note", "Đã tiếp nhận"))))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.data.status").value("CONFIRMED"));

                // 11. Manager assigns tech1
                MvcResult assignRes = mockMvc.perform(post("/api/complaint-assignments")
                                .header("Authorization", "Bearer " + managerToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of(
                                                "complaintId", complaintId,
                                                "technicianId", tech1User.getId(),
                                                "note", "Xử lý trong ngày"))))
                                .andExpect(status().isCreated())
                                .andReturn();
                long assignmentId = objectMapper.readTree(assignRes.getResponse().getContentAsString())
                                .path("data").path("id").asLong();

                // 13. Tech2 cannot touch tech1's job -> 403
                mockMvc.perform(patch("/api/complaints/" + complaintId + "/status")
                                .header("Authorization", "Bearer " + tech2Token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of("status", "IN_PROGRESS"))))
                                .andExpect(status().isForbidden());

                // 15. Tech1 cannot skip IN_PROGRESS directly to RESOLVED -> 400
                mockMvc.perform(patch("/api/complaints/" + complaintId + "/status")
                                .header("Authorization", "Bearer " + tech1Token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of("status", "RESOLVED"))))
                                .andExpect(status().isBadRequest());

                // 12. Tech1 accepts and moves ASSIGNED -> IN_PROGRESS -> RESOLVED
                mockMvc.perform(post("/api/complaint-assignments/" + assignmentId + "/accept")
                                .header("Authorization", "Bearer " + tech1Token))
                                .andExpect(status().isOk());

                mockMvc.perform(patch("/api/complaints/" + complaintId + "/status")
                                .header("Authorization", "Bearer " + tech1Token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(
                                                Map.of("status", "IN_PROGRESS", "note", "Đang thay bóng"))))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.data.status").value("IN_PROGRESS"));

                mockMvc.perform(patch("/api/complaints/" + complaintId + "/status")
                                .header("Authorization", "Bearer " + tech1Token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of(
                                                "status", "RESOLVED",
                                                "resolutionSummary", "Đã thay bóng LED mới"))))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.data.status").value("RESOLVED"));

                // 14. Manager closes complaint
                mockMvc.perform(post("/api/complaints/" + complaintId + "/close")
                                .header("Authorization", "Bearer " + managerToken))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.data.status").value("CLOSED"));

                // Resident rates closed complaint
                mockMvc.perform(post("/api/complaint-ratings")
                                .header("Authorization", "Bearer " + resident1Token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of(
                                                "complaintId", complaintId,
                                                "rating", 5,
                                                "feedback", "Xử lý nhanh gọn"))))
                                .andExpect(status().isCreated())
                                .andExpect(jsonPath("$.data.rating").value(5));
        }

        @Test
        @DisplayName("16-18, 22-23. Invoices, payments, upload validation, not found")
        void financeUploadAndNotFound() throws Exception {
                String accountantToken = loginAndGetToken("accountant");
                String resident1Token = loginAndGetToken("resident1");

                // 16. Create invoice and block duplicate for same apartment + month/year
                MvcResult invRes = mockMvc.perform(post("/api/invoices")
                                .header("Authorization", "Bearer " + accountantToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of(
                                                "apartmentId", apt101.getId(),
                                                "billingMonth", 11,
                                                "billingYear", 2026))))
                                .andExpect(status().isCreated())
                                .andExpect(jsonPath("$.data.totalAmount").value(890000.0))
                                .andReturn();
                long invoiceId = objectMapper.readTree(invRes.getResponse().getContentAsString())
                                .path("data").path("id").asLong();

                mockMvc.perform(post("/api/invoices")
                                .header("Authorization", "Bearer " + accountantToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of(
                                                "apartmentId", apt101.getId(),
                                                "billingMonth", 11,
                                                "billingYear", 2026))))
                                .andExpect(status().isConflict());

                // 17. Payment exceeding remaining debt -> 400
                mockMvc.perform(post("/api/payments")
                                .header("Authorization", "Bearer " + resident1Token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of(
                                                "invoiceId", invoiceId,
                                                "amount", 9999999,
                                                "paymentMethod", "BANK_TRANSFER"))))
                                .andExpect(status().isBadRequest());

                // Resident submits valid BANK_TRANSFER -> stays PENDING, invoice still UNPAID
                MvcResult payRes = mockMvc.perform(post("/api/payments")
                                .header("Authorization", "Bearer " + resident1Token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of(
                                                "invoiceId", invoiceId,
                                                "amount", 890000,
                                                "paymentMethod", "BANK_TRANSFER",
                                                "transactionReference", "VCB-TX-998877"))))
                                .andExpect(status().isCreated())
                                .andExpect(jsonPath("$.data.status").value("PENDING"))
                                .andReturn();
                long paymentId = objectMapper.readTree(payRes.getResponse().getContentAsString())
                                .path("data").path("id").asLong();

                // 18. Accountant confirms payment -> invoice becomes PAID; confirming again ->
                // 409
                mockMvc.perform(post("/api/payments/" + paymentId + "/confirm")
                                .header("Authorization", "Bearer " + accountantToken))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.data.status").value("CONFIRMED"));

                mockMvc.perform(post("/api/payments/" + paymentId + "/confirm")
                                .header("Authorization", "Bearer " + accountantToken))
                                .andExpect(status().isConflict());

                mockMvc.perform(get("/api/invoices/" + invoiceId)
                                .header("Authorization", "Bearer " + resident1Token))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.data.status").value("PAID"));

                // 22. Invalid file upload (.exe) -> 400
                MockMultipartFile badFile = new MockMultipartFile(
                                "file", "malware.exe", "application/octet-stream", "evil".getBytes());
                mockMvc.perform(multipart("/api/files/upload")
                                .file(badFile)
                                .header("Authorization", "Bearer " + resident1Token))
                                .andExpect(status().isBadRequest());

                // 23. Non-existent entity -> 404
                mockMvc.perform(get("/api/apartments/999999")
                                .header("Authorization", "Bearer " + accountantToken))
                                .andExpect(status().isNotFound());
        }

        @Test
        @DisplayName("Residency & Ownership: multi-apartment ownership without residency, tenancy lifecycle, invitations, protected docs, dedupe, IDOR")
        void residencyVerificationAndMultiApartmentLifecycle() throws Exception {
                Floor f2 = floorRepository.save(Floor.builder().building(buildingB).floorNumber(2).name("Tầng 2").build());
                Apartment aptB101 = apartmentRepository.save(Apartment.builder()
                                .building(buildingB).floor(f2).floorNumber(2).apartmentNumber("01")
                                .apartmentCode("B0201").area(new BigDecimal("68.00")).roomCount(2)
                                .status(ApartmentStatus.EMPTY).build());
                Apartment aptB202 = apartmentRepository.save(Apartment.builder()
                                .building(buildingB).floor(f2).floorNumber(2).apartmentNumber("02")
                                .apartmentCode("B0202").area(new BigDecimal("90.00")).roomCount(3)
                                .status(ApartmentStatus.EMPTY).build());

                // 1. Register Anh A (no apartment yet)
                MvcResult ownerReg = mockMvc.perform(post("/api/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of(
                                                "fullName", "Anh A Owner",
                                                "email", "anha@test.local",
                                                "phone", "0905111222",
                                                "password", "Secret@123",
                                                "confirmPassword", "Secret@123"))))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.data.user.residentId").value(notNullValue()))
                                .andReturn();
                String anhAToken = objectMapper.readTree(ownerReg.getResponse().getContentAsString())
                                .path("data").path("accessToken").asText();
                long anhAResidentId = objectMapper.readTree(ownerReg.getResponse().getContentAsString())
                                .path("data").path("user").path("residentId").asLong();

                mockMvc.perform(get("/api/residents/me/apartments")
                                .header("Authorization", "Bearer " + anhAToken))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.data", hasSize(0)));

                // 2-4. Anh A requests ownership for B101 (alsoResiding = false) and B202 (alsoResiding = false)
                MvcResult reqB101Res = mockMvc.perform(post("/api/residency-requests")
                                .header("Authorization", "Bearer " + anhAToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of(
                                                "apartmentId", aptB101.getId(),
                                                "requestType", "OWNERSHIP",
                                                "alsoResiding", false,
                                                "ownershipType", "SOLE",
                                                "ownershipCertificateNo", "GCN-B101",
                                                "startDate", LocalDate.now().minusMonths(2).toString(),
                                                "idCardNumber", "001099000101"))))
                                .andExpect(status().isCreated())
                                .andExpect(jsonPath("$.data.status").value("PENDING"))
                                .andReturn();
                long reqB101Id = objectMapper.readTree(reqB101Res.getResponse().getContentAsString())
                                .path("data").path("id").asLong();

                // 15. Duplicate pending request for same apartment & type -> 409 Conflict
                mockMvc.perform(post("/api/residency-requests")
                                .header("Authorization", "Bearer " + anhAToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of(
                                                "apartmentId", aptB101.getId(),
                                                "requestType", "OWNERSHIP",
                                                "alsoResiding", false,
                                                "startDate", LocalDate.now().toString()))))
                                .andExpect(status().isConflict());

                // Upload protected verification document (PDF)
                MockMultipartFile pdfDoc = new MockMultipartFile(
                                "file", "hdmb-b101.pdf", "application/pdf", "%PDF-1.4 test".getBytes());
                MvcResult docRes = mockMvc.perform(multipart("/api/residency-requests/" + reqB101Id + "/documents")
                                .file(pdfDoc)
                                .param("documentType", "PURCHASE_CONTRACT")
                                .header("Authorization", "Bearer " + anhAToken))
                                .andExpect(status().isCreated())
                                .andExpect(jsonPath("$.data.fileName").value("hdmb-b101.pdf"))
                                .andReturn();
                long docId = objectMapper.readTree(docRes.getResponse().getContentAsString())
                                .path("data").path("id").asLong();

                // 14. Another resident cannot view request or download protected document -> 403
                String resident2Token = loginAndGetToken("resident2");
                mockMvc.perform(get("/api/residency-requests/" + reqB101Id)
                                .header("Authorization", "Bearer " + resident2Token))
                                .andExpect(status().isForbidden());
                mockMvc.perform(get("/api/residency-documents/" + docId + "/download")
                                .header("Authorization", "Bearer " + resident2Token))
                                .andExpect(status().isForbidden());

                // Second ownership request for B202
                MvcResult reqB202Res = mockMvc.perform(post("/api/residency-requests")
                                .header("Authorization", "Bearer " + anhAToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of(
                                                "apartmentId", aptB202.getId(),
                                                "requestType", "OWNERSHIP",
                                                "alsoResiding", false,
                                                "ownershipType", "SOLE",
                                                "ownershipCertificateNo", "GCN-B202",
                                                "startDate", LocalDate.now().minusMonths(1).toString()))))
                                .andExpect(status().isCreated())
                                .andReturn();
                long reqB202Id = objectMapper.readTree(reqB202Res.getResponse().getContentAsString())
                                .path("data").path("id").asLong();

                // 9. Manager views & approves both B101 and B202 ownership requests
                String managerToken = loginAndGetToken("manager");
                mockMvc.perform(get("/api/residency-documents/" + docId + "/download")
                                .header("Authorization", "Bearer " + managerToken))
                                .andExpect(status().isOk())
                                .andExpect(header().string("X-Content-Type-Options", "nosniff"));

                mockMvc.perform(post("/api/manager/residency-requests/" + reqB101Id + "/approve")
                                .header("Authorization", "Bearer " + managerToken))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.data.status").value("APPROVED"));

                mockMvc.perform(post("/api/manager/residency-requests/" + reqB202Id + "/approve")
                                .header("Authorization", "Bearer " + managerToken))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.data.status").value("APPROVED"));

                // Verify Anh A owns 2 apartments, resides in 0, and B101/B202 have 0 active residents
                assertEquals(2, apartmentOwnerRepository.findByResidentIdAndActiveTrue(anhAResidentId).size());
                assertEquals(0, apartmentResidentRepository.findByResidentIdAndActiveTrue(anhAResidentId).size());

                mockMvc.perform(get("/api/residents/me/apartments")
                                .header("Authorization", "Bearer " + anhAToken))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.data", hasSize(2)))
                                .andExpect(jsonPath("$.data[0].isOwner").value(true))
                                .andExpect(jsonPath("$.data[0].isResident").value(false));

                // 7. Anh A invites family member (Ông Nội) for B101; Ong Noi registers, accepts invite, Manager approves -> MEMBER only, not OWNER
                mockMvc.perform(post("/api/residents/me/invitations")
                                .header("Authorization", "Bearer " + anhAToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of(
                                                "apartmentId", aptB101.getId(),
                                                "inviteeName", "Ông Nội",
                                                "inviteeEmail", "ongnoi@test.local",
                                                "inviteePhone", "0905333444",
                                                "relationshipType", "MEMBER",
                                                "startDate", LocalDate.now().toString()))))
                                .andExpect(status().isCreated())
                                .andExpect(jsonPath("$.data.status").value("PENDING"));

                MvcResult ongNoiReg = mockMvc.perform(post("/api/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of(
                                                "fullName", "Ông Nội",
                                                "email", "ongnoi@test.local",
                                                "phone", "0905333444",
                                                "password", "Secret@123",
                                                "confirmPassword", "Secret@123"))))
                                .andExpect(status().isOk())
                                .andReturn();
                String ongNoiToken = objectMapper.readTree(ongNoiReg.getResponse().getContentAsString())
                                .path("data").path("accessToken").asText();
                long ongNoiResidentId = objectMapper.readTree(ongNoiReg.getResponse().getContentAsString())
                                .path("data").path("user").path("residentId").asLong();

                MvcResult invListRes = mockMvc.perform(get("/api/residents/me/invitations")
                                .header("Authorization", "Bearer " + ongNoiToken))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.data", hasSize(1)))
                                .andReturn();
                long invId = objectMapper.readTree(invListRes.getResponse().getContentAsString())
                                .path("data").get(0).path("id").asLong();

                MvcResult acceptRes = mockMvc.perform(post("/api/residents/me/invitations/" + invId + "/accept")
                                .header("Authorization", "Bearer " + ongNoiToken))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.data.status").value("PENDING"))
                                .andExpect(jsonPath("$.data.requestType").value("FAMILY_MEMBER"))
                                .andReturn();
                long memberReqId = objectMapper.readTree(acceptRes.getResponse().getContentAsString())
                                .path("data").path("id").asLong();

                mockMvc.perform(post("/api/manager/residency-requests/" + memberReqId + "/approve")
                                .header("Authorization", "Bearer " + managerToken))
                                .andExpect(status().isOk());

                // Ong Noi is MEMBER in B101, NOT OWNER
                assertEquals(0, apartmentOwnerRepository.findByResidentIdAndActiveTrue(ongNoiResidentId).size());
                assertEquals(1, apartmentResidentRepository.findByResidentIdAndActiveTrue(ongNoiResidentId).size());

                // 5, 6, 8, 10, 11. Tenant submits for B202 -> Manager rejects -> Tenant uploads doc & resubmits -> Manager approves
                MvcResult tenantReg = mockMvc.perform(post("/api/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of(
                                                "fullName", "Người Thuê B202",
                                                "email", "tenantb202@test.local",
                                                "phone", "0905666777",
                                                "password", "Secret@123",
                                                "confirmPassword", "Secret@123"))))
                                .andExpect(status().isOk())
                                .andReturn();
                String tenantToken = objectMapper.readTree(tenantReg.getResponse().getContentAsString())
                                .path("data").path("accessToken").asText();
                long tenantResidentId = objectMapper.readTree(tenantReg.getResponse().getContentAsString())
                                .path("data").path("user").path("residentId").asLong();

                MvcResult tenantReqRes = mockMvc.perform(post("/api/residency-requests")
                                .header("Authorization", "Bearer " + tenantToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of(
                                                "apartmentId", aptB202.getId(),
                                                "requestType", "TENANCY",
                                                "landlordName", "Anh A Owner",
                                                "landlordPhone", "0905111222",
                                                "startDate", LocalDate.now().minusMonths(6).toString(),
                                                "endDate", LocalDate.now().minusDays(1).toString()))))
                                .andExpect(status().isCreated())
                                .andReturn();
                long tenantReqId = objectMapper.readTree(tenantReqRes.getResponse().getContentAsString())
                                .path("data").path("id").asLong();

                // 10. Manager rejects (must include reason)
                mockMvc.perform(post("/api/manager/residency-requests/" + tenantReqId + "/reject")
                                .header("Authorization", "Bearer " + managerToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of("rejectionReason", "Thiếu bản scan hợp đồng thuê"))))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.data.status").value("REJECTED"));

                // 11. Tenant uploads rental contract & resubmits
                MockMultipartFile leasePdf = new MockMultipartFile(
                                "file", "hop-dong-thue.pdf", "application/pdf", "%PDF-1.4 lease".getBytes());
                mockMvc.perform(multipart("/api/residency-requests/" + tenantReqId + "/documents")
                                .file(leasePdf)
                                .param("documentType", "RENTAL_CONTRACT")
                                .header("Authorization", "Bearer " + tenantToken))
                                .andExpect(status().isCreated());

                mockMvc.perform(put("/api/residency-requests/" + tenantReqId + "/resubmit")
                                .header("Authorization", "Bearer " + tenantToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of(
                                                "landlordName", "Anh A Owner",
                                                "landlordPhone", "0905111222",
                                                "startDate", LocalDate.now().minusMonths(6).toString(),
                                                "endDate", LocalDate.now().minusDays(1).toString(),
                                                "note", "Đã bổ sung hợp đồng thuê"))))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.data.status").value("PENDING"))
                                .andExpect(jsonPath("$.data.resubmittedCount").value(1));

                mockMvc.perform(post("/api/manager/residency-requests/" + tenantReqId + "/approve")
                                .header("Authorization", "Bearer " + managerToken))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.data.status").value("APPROVED"));

                // 6. Multiple residents in same apartment (add another co-tenant/member in B202)
                MvcResult coMemberReg = mockMvc.perform(post("/api/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of(
                                                "fullName", "Người Ở Cùng B202",
                                                "email", "comember@test.local",
                                                "phone", "0905888999",
                                                "password", "Secret@123",
                                                "confirmPassword", "Secret@123"))))
                                .andExpect(status().isOk())
                                .andReturn();
                String coMemberToken = objectMapper.readTree(coMemberReg.getResponse().getContentAsString())
                                .path("data").path("accessToken").asText();

                MvcResult coReqRes = mockMvc.perform(post("/api/residency-requests")
                                .header("Authorization", "Bearer " + coMemberToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of(
                                                "apartmentId", aptB202.getId(),
                                                "requestType", "FAMILY_MEMBER",
                                                "startDate", LocalDate.now().toString()))))
                                .andExpect(status().isCreated())
                                .andReturn();
                long coReqId = objectMapper.readTree(coReqRes.getResponse().getContentAsString())
                                .path("data").path("id").asLong();
                mockMvc.perform(post("/api/manager/residency-requests/" + coReqId + "/approve")
                                .header("Authorization", "Bearer " + managerToken))
                                .andExpect(status().isOk());

                assertEquals(2, apartmentResidentRepository.findByApartmentIdAndActiveTrue(aptB202.getId()).size());

                // 12. Tenancy expiration marks TENANT expired (history kept) WITHOUT ending Anh A's ownership of B202
                mockMvc.perform(post("/api/manager/tenancies/expire-overdue")
                                .header("Authorization", "Bearer " + managerToken))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.data.expiredCount").value(1));

                assertTrue(apartmentOwnerRepository.existsByApartmentIdAndResidentIdAndActiveTrue(
                                aptB202.getId(), anhAResidentId));
                assertEquals(0, apartmentResidentRepository.findByResidentIdAndActiveTrue(tenantResidentId).size());
                assertEquals(1, apartmentResidentRepository.findHistoryByResidentId(tenantResidentId).size());

                // 13. Resident leaves apartment (endResidency preserves history)
                long coResidencyId = apartmentResidentRepository.findByApartmentIdAndActiveTrue(aptB202.getId())
                                .get(0).getId();
                mockMvc.perform(post("/api/residents/residencies/" + coResidencyId + "/end")
                                .header("Authorization", "Bearer " + managerToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of(
                                                "endDate", LocalDate.now().toString(),
                                                "note", "Chuyển đi"))))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.data.active").value(false))
                                .andExpect(jsonPath("$.data.status").value("ENDED"));

                // 14. Tenant whose residency expired & co-member who left cannot view B202 anymore -> 403
                mockMvc.perform(get("/api/apartments/" + aptB202.getId())
                                .header("Authorization", "Bearer " + coMemberToken))
                                .andExpect(status().isForbidden());
        }

        @Test
        @DisplayName("Apartment auto-code, floor validation, forgot-code lookup, co-ownership %, NEED_MORE_INFO, member permissions & OFFLINE intake")
        void apartmentAutoCodeAndCompleteResidencyWorkflow() throws Exception {
                String managerToken = loginAndGetToken("manager");

                // 1. Add apartment in Building A, floor 12, unit 5 -> auto-generated code A1205 (201 Created)
                MvcResult createRes = mockMvc.perform(post("/api/apartments")
                                .header("Authorization", "Bearer " + managerToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of(
                                                "buildingId", buildingA.getId(),
                                                "floorNumber", 12,
                                                "apartmentNumber", "5",
                                                "area", new BigDecimal("82.50"),
                                                "roomCount", 2,
                                                "status", "EMPTY"))))
                                .andExpect(status().isCreated())
                                .andExpect(jsonPath("$.data.apartmentCode").value("A1205"))
                                .andExpect(jsonPath("$.data.apartmentNumber").value("05"))
                                .andExpect(jsonPath("$.data.buildingName").value("Tòa A"))
                                .andReturn();
                long aptA1205Id = objectMapper.readTree(createRes.getResponse().getContentAsString())
                                .path("data").path("id").asLong();

                // 2. Duplicate (buildingId, floorNumber, apartmentNumber) -> 409 Conflict
                mockMvc.perform(post("/api/apartments")
                                .header("Authorization", "Bearer " + managerToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of(
                                                "buildingId", buildingA.getId(),
                                                "floorNumber", 12,
                                                "apartmentNumber", "05",
                                                "area", new BigDecimal("68.00"),
                                                "roomCount", 2,
                                                "status", "EMPTY"))))
                                .andExpect(status().isConflict());

                // Create Building B, floor 8, unit 3 -> auto B0803, plus empty A1209 for safe delete test
                MvcResult createB0803Res = mockMvc.perform(post("/api/apartments")
                                .header("Authorization", "Bearer " + managerToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of(
                                                "buildingId", buildingB.getId(),
                                                "floorNumber", 8,
                                                "apartmentNumber", "3",
                                                "area", new BigDecimal("68.00"),
                                                "roomCount", 2,
                                                "status", "EMPTY"))))
                                .andExpect(status().isCreated())
                                .andExpect(jsonPath("$.data.apartmentCode").value("B0803"))
                                .andReturn();
                long aptB0803Id = objectMapper.readTree(createB0803Res.getResponse().getContentAsString())
                                .path("data").path("id").asLong();

                MvcResult emptyRes = mockMvc.perform(post("/api/apartments")
                                .header("Authorization", "Bearer " + managerToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of(
                                                "buildingId", buildingA.getId(),
                                                "floorNumber", 12,
                                                "apartmentNumber", "09",
                                                "area", new BigDecimal("65.00"),
                                                "roomCount", 2,
                                                "status", "EMPTY"))))
                                .andExpect(status().isCreated())
                                .andReturn();
                long aptEmptyId = objectMapper.readTree(emptyRes.getResponse().getContentAsString())
                                .path("data").path("id").asLong();

                // Deleting unused apartment succeeds
                mockMvc.perform(delete("/api/apartments/" + aptEmptyId)
                                .header("Authorization", "Bearer " + managerToken))
                                .andExpect(status().isOk());

                // 3. Edit unused apartment unit number (5 -> 6 -> A1206), then back to 5 -> A1205
                mockMvc.perform(put("/api/apartments/" + aptA1205Id)
                                .header("Authorization", "Bearer " + managerToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of(
                                                "buildingId", buildingA.getId(),
                                                "floorNumber", 12,
                                                "apartmentNumber", "6",
                                                "area", new BigDecimal("82.50"),
                                                "roomCount", 2,
                                                "status", "EMPTY"))))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.data.apartmentCode").value("A1206"));

                mockMvc.perform(put("/api/apartments/" + aptA1205Id)
                                .header("Authorization", "Bearer " + managerToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of(
                                                "buildingId", buildingA.getId(),
                                                "floorNumber", 12,
                                                "apartmentNumber", "5",
                                                "area", new BigDecimal("82.50"),
                                                "roomCount", 2,
                                                "status", "EMPTY"))))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.data.apartmentCode").value("A1205"));

                // 4. Search apartments by apartmentCode and apartmentNumber
                mockMvc.perform(get("/api/apartments?keyword=A1205")
                                .header("Authorization", "Bearer " + managerToken))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.data.content", hasSize(1)))
                                .andExpect(jsonPath("$.data.content[0].apartmentCode").value("A1205"));

                // Register three new residents (Stage 1)
                String user1Token = registerResidentToken("Co-Owner 1", "co1@test.local", "0906111222");
                String user2Token = registerResidentToken("Thành viên A1205", "mem1@test.local", "0906333444");
                String user3Token = registerResidentToken("Co-Owner 2", "co2@test.local", "0906555666");

                // Unlinked Stage-1 user has zero apartments and 403 on module operations
                mockMvc.perform(get("/api/residents/me/apartments")
                                .header("Authorization", "Bearer " + user1Token))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.data", hasSize(0)));

                mockMvc.perform(get("/api/apartments/" + aptA1205Id)
                                .header("Authorization", "Bearer " + user1Token))
                                .andExpect(status().isForbidden());

                // 5. Lookup apartmentCode + floorNumber match vs mismatch
                mockMvc.perform(get("/api/apartments/lookup?code=a1205&floorNumber=12")
                                .header("Authorization", "Bearer " + user1Token))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.data.apartmentCode").value("A1205"))
                                .andExpect(jsonPath("$.data.buildingName").value("Tòa A"));

                mockMvc.perform(get("/api/apartments/lookup?code=A1205&floorNumber=8")
                                .header("Authorization", "Bearer " + user1Token))
                                .andExpect(status().isBadRequest());

                // Forgot-code lookup by building + floor + unit number
                mockMvc.perform(get("/api/apartments/lookup-by-location?buildingId=" + buildingB.getId() + "&floorNumber=8&apartmentNumber=3")
                                .header("Authorization", "Bearer " + user1Token))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.data.apartmentCode").value("B0803"));

                // Non-existent apartmentCode -> 404 Not Found
                mockMvc.perform(get("/api/apartments/lookup?code=Z9999&floorNumber=99")
                                .header("Authorization", "Bearer " + user1Token))
                                .andExpect(status().isNotFound());

                // Mismatched floorNumber on submitRequest -> 400 Bad Request
                mockMvc.perform(post("/api/residency-requests")
                                .header("Authorization", "Bearer " + user1Token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of(
                                                "apartmentCode", "A1205",
                                                "floorNumber", 8,
                                                "requestType", "OWNERSHIP",
                                                "alsoResiding", true,
                                                "startDate", LocalDate.now().toString()))))
                                .andExpect(status().isBadRequest());

                // 6. Co-Owner 1 submits 60% ownership on A1205 -> PENDING (still 403)
                MvcResult req1Res = mockMvc.perform(post("/api/residency-requests")
                                .header("Authorization", "Bearer " + user1Token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of(
                                                "apartmentCode", "a1205",
                                                "floorNumber", 12,
                                                "requestType", "OWNERSHIP",
                                                "ownershipType", "CO_OWNER",
                                                "ownershipPercentage", 60,
                                                "alsoResiding", true,
                                                "startDate", LocalDate.now().toString()))))
                                .andExpect(status().isCreated())
                                .andExpect(jsonPath("$.data.apartmentCode").value("A1205"))
                                .andExpect(jsonPath("$.data.channel").value("ONLINE"))
                                .andExpect(jsonPath("$.data.status").value("PENDING"))
                                .andReturn();
                long req1Id = objectMapper.readTree(req1Res.getResponse().getContentAsString())
                                .path("data").path("id").asLong();

                mockMvc.perform(get("/api/apartments/" + aptA1205Id)
                                .header("Authorization", "Bearer " + user1Token))
                                .andExpect(status().isForbidden());

                // 7. Manager requests MORE INFO -> status NEED_MORE_INFO -> user1 resubmits -> Manager approves
                mockMvc.perform(post("/api/manager/residency-requests/" + req1Id + "/request-more-info")
                                .header("Authorization", "Bearer " + managerToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of("reason", "Vui lòng bổ sung bản chụp trang GCN có số A1205"))))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.data.status").value("NEED_MORE_INFO"));

                mockMvc.perform(put("/api/residency-requests/" + req1Id + "/resubmit")
                                .header("Authorization", "Bearer " + user1Token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of(
                                                "alsoResiding", true,
                                                "ownershipType", "CO_OWNER",
                                                "ownershipPercentage", 60,
                                                "startDate", LocalDate.now().toString(),
                                                "note", "Đã bổ sung bản chụp GCN"))))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.data.status").value("PENDING"));

                mockMvc.perform(post("/api/manager/residency-requests/" + req1Id + "/approve")
                                .header("Authorization", "Bearer " + managerToken))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.data.status").value("APPROVED"));

                // Once A1205 has relationships, manager CANNOT mutate apartmentCode/floorNumber/unit AND cannot delete
                mockMvc.perform(put("/api/apartments/" + aptA1205Id)
                                .header("Authorization", "Bearer " + managerToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of(
                                                "buildingId", buildingA.getId(),
                                                "floorNumber", 12,
                                                "apartmentNumber", "99",
                                                "area", new BigDecimal("82.50"),
                                                "roomCount", 2,
                                                "status", "OCCUPIED"))))
                                .andExpect(status().isBadRequest());

                mockMvc.perform(delete("/api/apartments/" + aptA1205Id)
                                .header("Authorization", "Bearer " + managerToken))
                                .andExpect(status().isBadRequest());

                // 8. Co-Owner 2 cannot claim 50% (60 + 50 > 100 -> 409), succeeds with 40%
                mockMvc.perform(post("/api/residency-requests")
                                .header("Authorization", "Bearer " + user3Token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of(
                                                "apartmentCode", "A1205",
                                                "floorNumber", 12,
                                                "requestType", "OWNERSHIP",
                                                "ownershipType", "CO_OWNER",
                                                "ownershipPercentage", 50,
                                                "alsoResiding", false,
                                                "startDate", LocalDate.now().toString()))))
                                .andExpect(status().isConflict());

                MvcResult req3Res = mockMvc.perform(post("/api/residency-requests")
                                .header("Authorization", "Bearer " + user3Token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of(
                                                "apartmentCode", "A1205",
                                                "floorNumber", 12,
                                                "requestType", "OWNERSHIP",
                                                "ownershipType", "CO_OWNER",
                                                "ownershipPercentage", 40,
                                                "alsoResiding", false,
                                                "startDate", LocalDate.now().toString()))))
                                .andExpect(status().isCreated())
                                .andReturn();
                long req3Id = objectMapper.readTree(req3Res.getResponse().getContentAsString())
                                .path("data").path("id").asLong();
                mockMvc.perform(post("/api/manager/residency-requests/" + req3Id + "/approve")
                                .header("Authorization", "Bearer " + managerToken))
                                .andExpect(status().isOk());
                assertEquals(new BigDecimal("100.00"), apartmentOwnerRepository.sumActiveOwnershipPercentage(aptA1205Id));

                // 9. User1 links B0803 via TENANCY (2 apartments total for user1)
                MvcResult req2Res = mockMvc.perform(post("/api/residency-requests")
                                .header("Authorization", "Bearer " + user1Token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of(
                                                "apartmentCode", "B0803",
                                                "floorNumber", 8,
                                                "requestType", "TENANCY",
                                                "startDate", LocalDate.now().toString(),
                                                "endDate", LocalDate.now().plusMonths(6).toString()))))
                                .andExpect(status().isCreated())
                                .andReturn();
                long req2Id = objectMapper.readTree(req2Res.getResponse().getContentAsString())
                                .path("data").path("id").asLong();
                mockMvc.perform(post("/api/manager/residency-requests/" + req2Id + "/approve")
                                .header("Authorization", "Bearer " + managerToken))
                                .andExpect(status().isOk());

                mockMvc.perform(get("/api/residents/me/apartments")
                                .header("Authorization", "Bearer " + user1Token))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.data", hasSize(2)));

                // 10. User2 submits FAMILY_MEMBER with sponsorName on A1205 -> rejected -> resubmitted -> approved -> cannot invite others (403)
                MvcResult u2ReqRes = mockMvc.perform(post("/api/residency-requests")
                                .header("Authorization", "Bearer " + user2Token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of(
                                                "apartmentCode", "A1205",
                                                "floorNumber", 12,
                                                "requestType", "FAMILY_MEMBER",
                                                "sponsorName", "Co-Owner 1",
                                                "startDate", LocalDate.now().toString()))))
                                .andExpect(status().isCreated())
                                .andExpect(jsonPath("$.data.sponsorName").value("Co-Owner 1"))
                                .andReturn();
                long u2ReqId = objectMapper.readTree(u2ReqRes.getResponse().getContentAsString())
                                .path("data").path("id").asLong();

                mockMvc.perform(post("/api/manager/residency-requests/" + u2ReqId + "/reject")
                                .header("Authorization", "Bearer " + managerToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of("rejectionReason", "Cần bổ sung xác nhận"))))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.data.status").value("REJECTED"));

                mockMvc.perform(put("/api/residency-requests/" + u2ReqId + "/resubmit")
                                .header("Authorization", "Bearer " + user2Token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of(
                                                "sponsorName", "Co-Owner 1",
                                                "startDate", LocalDate.now().toString(),
                                                "note", "Đã bổ sung"))))
                                .andExpect(status().isOk());

                mockMvc.perform(post("/api/manager/residency-requests/" + u2ReqId + "/approve")
                                .header("Authorization", "Bearer " + managerToken))
                                .andExpect(status().isOk());

                // MEMBER cannot invite new family members -> 403 Forbidden
                mockMvc.perform(post("/api/residents/me/invitations")
                                .header("Authorization", "Bearer " + user2Token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of(
                                                "apartmentId", aptA1205Id,
                                                "inviteeName", "Khách lạ",
                                                "inviteePhone", "0909888777",
                                                "relationshipType", "MEMBER"))))
                                .andExpect(status().isForbidden());

                // 11. Manager direct OFFLINE intake at Management Office for new walk-in resident on B0803
                MvcResult offlineRes = mockMvc.perform(post("/api/manager/residency-requests/offline")
                                .header("Authorization", "Bearer " + managerToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.ofEntries(
                                                Map.entry("buildingId", buildingB.getId()),
                                                Map.entry("floorNumber", 8),
                                                Map.entry("apartmentNumber", "3"),
                                                Map.entry("fullName", "Cư dân Tại Quầy"),
                                                Map.entry("phone", "0907778889"),
                                                Map.entry("email", "walkin@test.local"),
                                                Map.entry("idCardNumber", "079090009988"),
                                                Map.entry("requestType", "FAMILY_MEMBER"),
                                                Map.entry("sponsorName", "Co-Owner 1"),
                                                Map.entry("startDate", LocalDate.now().toString()),
                                                Map.entry("note", "Tiếp nhận bản giấy tại văn phòng BQL")))))
                                .andExpect(status().isCreated())
                                .andExpect(jsonPath("$.data.channel").value("OFFLINE"))
                                .andExpect(jsonPath("$.data.status").value("PENDING"))
                                .andExpect(jsonPath("$.data.apartmentCode").value("B0803"))
                                .andReturn();
                long offlineReqId = objectMapper.readTree(offlineRes.getResponse().getContentAsString())
                                .path("data").path("id").asLong();

                // Even after offline intake, residency is NOT active until approved!
                assertEquals(1, apartmentResidentRepository.findByApartmentIdAndActiveTrue(aptB0803Id).size());

                mockMvc.perform(post("/api/manager/residency-requests/" + offlineReqId + "/approve")
                                .header("Authorization", "Bearer " + managerToken))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.data.status").value("APPROVED"));

                assertEquals(2, apartmentResidentRepository.findByApartmentIdAndActiveTrue(aptB0803Id).size());
        }

        private String registerResidentToken(String fullName, String email, String phone) throws Exception {
                MvcResult res = mockMvc.perform(post("/api/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(objectMapper.writeValueAsString(Map.of(
                                                "fullName", fullName,
                                                "email", email,
                                                "phone", phone,
                                                "password", "Secret@123",
                                                "confirmPassword", "Secret@123"))))
                                .andExpect(status().isOk())
                                .andReturn();
                return objectMapper.readTree(res.getResponse().getContentAsString())
                                .path("data").path("accessToken").asText();
        }
}
