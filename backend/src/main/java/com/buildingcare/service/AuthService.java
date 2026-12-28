package com.buildingcare.service;

import com.buildingcare.dto.auth.AuthResponse;
import com.buildingcare.dto.auth.ChangePasswordRequest;
import com.buildingcare.dto.auth.ForgotPasswordRequest;
import com.buildingcare.dto.auth.LoginRequest;
import com.buildingcare.dto.auth.RegisterRequest;
import com.buildingcare.dto.auth.ResetPasswordRequest;
import com.buildingcare.entity.PasswordResetToken;
import com.buildingcare.entity.RefreshToken;
import com.buildingcare.entity.Resident;
import com.buildingcare.entity.ResidentInvitation;
import com.buildingcare.entity.Role;
import com.buildingcare.entity.User;
import com.buildingcare.entity.UserRole;
import com.buildingcare.entity.enums.InvitationStatus;
import com.buildingcare.entity.enums.RoleCode;
import com.buildingcare.entity.enums.UserStatus;
import com.buildingcare.exception.BusinessException;
import com.buildingcare.exception.ConflictException;
import com.buildingcare.exception.ResourceNotFoundException;
import com.buildingcare.exception.UnauthorizedException;
import com.buildingcare.repository.PasswordResetTokenRepository;
import com.buildingcare.repository.RefreshTokenRepository;
import com.buildingcare.repository.ResidentInvitationRepository;
import com.buildingcare.repository.ResidentRepository;
import com.buildingcare.repository.RoleRepository;
import com.buildingcare.repository.UserRepository;
import com.buildingcare.security.CustomUserDetails;
import com.buildingcare.security.JwtService;
import com.buildingcare.security.LoginAttemptService;
import com.buildingcare.security.PasswordResetRateLimiter;
import com.buildingcare.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class AuthService {

    private static final Pattern VN_PHONE_PATTERN = Pattern.compile("^(0|\\+84)[0-9]{8,10}$");

    private final AuthenticationManager authenticationManager;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final ResidentRepository residentRepository;
    private final ResidentInvitationRepository residentInvitationRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final JwtService jwtService;
    private final PasswordEncoder passwordEncoder;
    private final ActivityLogService activityLogService;
    private final EmailService emailService;
    private final PasswordResetRateLimiter passwordResetRateLimiter;
    private final LoginAttemptService loginAttemptService;

    @Value("${app.frontend-url:http://localhost:5173}")
    private String frontendUrl;

    @Value("${app.password-reset.expiration-minutes:15}")
    private long passwordResetExpirationMinutes;

    @Transactional
    public AuthResponse login(LoginRequest request) {
        return login(request, null);
    }

    @Transactional
    public AuthResponse login(LoginRequest request, String clientIp) {
        String normalizedUsername = request.getUsername().trim();
        loginAttemptService.checkAllowed(normalizedUsername, clientIp);

        Authentication auth;
        try {
            auth = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(normalizedUsername, request.getPassword()));
        } catch (AuthenticationException ex) {
            loginAttemptService.recordFailure(normalizedUsername, clientIp);
            throw ex;
        }

        CustomUserDetails principal = (CustomUserDetails) auth.getPrincipal();
        User user = userRepository.findByIdWithRoles(principal.getId())
                .orElseThrow(() -> new UnauthorizedException("Không tìm thấy tài khoản"));

        if (user.getStatus() == UserStatus.LOCKED) {
            throw new UnauthorizedException("Tài khoản đã bị khóa");
        }

        loginAttemptService.recordSuccess(normalizedUsername, clientIp);
        user.setLastLoginAt(LocalDateTime.now());
        userRepository.save(user);

        String accessToken = jwtService.generateAccessToken(principal);
        String rawRefreshToken = createRefreshToken(user);

        activityLogService.log(user.getId(), user.getUsername(), "LOGIN", "USER", user.getId(), "Đăng nhập hệ thống");

        return buildAuthResponse(user, accessToken, rawRefreshToken);
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (!request.getPassword().equals(request.getConfirmPassword())) {
            throw new BusinessException("Mật khẩu xác nhận không khớp");
        }

        String email = request.getEmail().trim().toLowerCase();
        if (userRepository.existsByEmailAndDeletedAtIsNull(email)) {
            throw new ConflictException("Email đã được sử dụng");
        }
        if (residentRepository.findFirstByEmailIgnoreCaseAndDeletedAtIsNull(email).isPresent()) {
            throw new ConflictException("Email đã gắn với hồ sơ cư dân khác. Vui lòng liên hệ Ban quản lý để kích hoạt tài khoản.");
        }

        String phone = request.getPhone().trim().replaceAll("[\\s.-]", "");
        if (!VN_PHONE_PATTERN.matcher(phone).matches()) {
            throw new BusinessException("Số điện thoại không hợp lệ (VD: 0901234567)");
        }
        if (userRepository.existsByPhoneAndDeletedAtIsNull(phone)) {
            throw new ConflictException("Số điện thoại đã được sử dụng");
        }
        if (residentRepository.existsByPhoneAndDeletedAtIsNull(phone)) {
            throw new ConflictException("Số điện thoại đã gắn với hồ sơ cư dân khác. Vui lòng liên hệ Ban quản lý để kích hoạt tài khoản.");
        }

        String rawUsername = request.getUsername();
        String username;
        if (rawUsername != null && !rawUsername.isBlank()) {
            username = rawUsername.trim();
            if (userRepository.existsByUsernameAndDeletedAtIsNull(username)) {
                throw new ConflictException("Tên đăng nhập đã tồn tại");
            }
        } else {
            username = resolveUsernameFromEmail(email);
        }

        Role residentRole = roleRepository.findByCode(RoleCode.RESIDENT)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy vai trò " + RoleCode.RESIDENT));

        User user = User.builder()
                .username(username)
                .passwordHash(passwordEncoder.encode(request.getPassword()))
                .fullName(request.getFullName().trim())
                .email(email)
                .phone(phone)
                .status(UserStatus.ACTIVE)
                .lastLoginAt(LocalDateTime.now())
                .build();
        user.getUserRoles().add(UserRole.builder().user(user).role(residentRole).build());
        user = userRepository.save(user);

        Resident resident = residentRepository.save(Resident.builder()
                .user(user)
                .fullName(user.getFullName())
                .phone(phone)
                .email(email)
                .status("ACTIVE")
                .build());

        List<ResidentInvitation> pendingInvitations = residentInvitationRepository.findPendingMatchingInvitee(
                InvitationStatus.PENDING, email, phone);
        for (ResidentInvitation inv : pendingInvitations) {
            inv.setInviteeResident(resident);
        }
        if (!pendingInvitations.isEmpty()) {
            residentInvitationRepository.saveAll(pendingInvitations);
        }

        CustomUserDetails principal = new CustomUserDetails(user);
        String accessToken = jwtService.generateAccessToken(principal);
        String rawRefreshToken = createRefreshToken(user);

        activityLogService.log(user.getId(), user.getUsername(), "REGISTER", "USER", user.getId(),
                "Đăng ký tài khoản cư dân");

        return buildAuthResponse(user, accessToken, rawRefreshToken);
    }

    @Transactional
    public void forgotPassword(ForgotPasswordRequest request, String clientIp) {
        String email = request.getEmail().trim().toLowerCase();
        if (clientIp != null && !clientIp.isBlank()) {
            passwordResetRateLimiter.checkAndRecord("ip:" + clientIp);
        }
        passwordResetRateLimiter.checkAndRecord("email:" + email);

        emailService.ensureSmtpConfigured();

        userRepository.findByEmailWithRoles(email)
                .filter(user -> user.getStatus() == UserStatus.ACTIVE)
                .ifPresent(user -> {
                    createAndEmailResetLink(user, true);
                    activityLogService.log(user.getId(), user.getUsername(), "FORGOT_PASSWORD_REQUEST", "USER",
                            user.getId(), "Yêu cầu đặt lại mật khẩu qua email");
                });
    }

    public record ResetLinkDispatch(String resetLink, boolean emailDelivered) {}

    /**
     * Generates a single-use password setup/reset link for a user (used both by forgot-password
     * and offline resident onboarding) and emails it when SMTP is configured.
     */
    @Transactional
    public ResetLinkDispatch createAndEmailResetLink(User user, boolean requireSmtpSuccess) {
        LocalDateTime now = LocalDateTime.now();
        passwordResetTokenRepository.invalidateActiveTokensByUserId(user.getId(), now);

        String rawToken = jwtService.generateOpaqueRefreshToken();
        PasswordResetToken resetToken = PasswordResetToken.builder()
                .user(user)
                .tokenHash(jwtService.hashToken(rawToken))
                .expiresAt(now.plusMinutes(passwordResetExpirationMinutes))
                .used(false)
                .build();
        passwordResetTokenRepository.save(resetToken);

        String baseFrontend = frontendUrl.replaceAll("/+$", "");
        String resetLink = baseFrontend + "/reset-password?token=" + rawToken;
        boolean emailDelivered = false;
        if (user.getEmail() != null && !user.getEmail().isBlank() && emailService.isSmtpConfigured()) {
            try {
                emailService.sendPasswordResetEmail(
                        user.getEmail(),
                        user.getFullName(),
                        resetLink,
                        passwordResetExpirationMinutes);
                emailDelivered = true;
            } catch (RuntimeException ex) {
                if (requireSmtpSuccess) {
                    throw ex;
                }
            }
        }
        return new ResetLinkDispatch(resetLink, emailDelivered);
    }

    @Transactional
    public void resetPassword(ResetPasswordRequest request) {
        if (!request.getNewPassword().equals(request.getConfirmPassword())) {
            throw new BusinessException("Mật khẩu xác nhận không khớp");
        }

        String tokenHash = jwtService.hashToken(request.getToken().trim());
        PasswordResetToken resetToken = passwordResetTokenRepository.findByTokenHash(tokenHash)
                .orElseThrow(() -> new BusinessException("Token đặt lại mật khẩu không hợp lệ"));

        if (resetToken.isUsed()) {
            throw new BusinessException("Token đặt lại mật khẩu đã được sử dụng");
        }

        LocalDateTime now = LocalDateTime.now();
        if (resetToken.getExpiresAt().isBefore(now)) {
            throw new BusinessException("Token đặt lại mật khẩu đã hết hạn");
        }

        User user = userRepository.findByIdWithRoles(resetToken.getUser().getId())
                .orElseThrow(() -> new UnauthorizedException("Không tìm thấy tài khoản"));
        if (user.getStatus() == UserStatus.LOCKED) {
            throw new BusinessException("Tài khoản đã bị khóa. Vui lòng liên hệ quản trị viên");
        }

        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);

        resetToken.setUsed(true);
        resetToken.setUsedAt(now);
        passwordResetTokenRepository.save(resetToken);
        passwordResetTokenRepository.invalidateActiveTokensByUserId(user.getId(), now);
        refreshTokenRepository.revokeAllByUserId(user.getId(), now);

        activityLogService.log(user.getId(), user.getUsername(), "RESET_PASSWORD", "USER", user.getId(),
                "Đặt lại mật khẩu thành công qua email");
    }

    private String resolveUsernameFromEmail(String email) {
        if (email.length() <= 60 && !userRepository.existsByUsernameAndDeletedAtIsNull(email)) {
            return email;
        }
        String localPart = email.split("@", 2)[0].replaceAll("[^a-zA-Z0-9._-]", "");
        if (localPart.isBlank()) {
            localPart = "resident";
        }
        String prefix = localPart.substring(0, Math.min(localPart.length(), 45));
        String candidate = prefix;
        int suffix = 1;
        while (candidate.length() < 3 || userRepository.existsByUsernameAndDeletedAtIsNull(candidate)) {
            candidate = prefix + "_" + suffix++;
        }
        return candidate;
    }

    private static final long ROTATION_GRACE_SECONDS = 10L;

    private record CachedRotation(AuthResponse response, LocalDateTime expiresAt) {}
    private final ConcurrentHashMap<String, CachedRotation> recentRotations = new ConcurrentHashMap<>();

    @Transactional
    public AuthResponse refresh(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw new UnauthorizedException("Refresh token không hợp lệ");
        }
        String hash = jwtService.hashToken(rawRefreshToken.trim());
        synchronized (hash.intern()) {
            CachedRotation cached = recentRotations.get(hash);
            if (cached != null) {
                if (LocalDateTime.now().isBefore(cached.expiresAt())) {
                    return cached.response();
                }
                recentRotations.remove(hash);
            }

            RefreshToken tokenEntity = refreshTokenRepository.findByTokenHash(hash)
                    .orElseThrow(() -> new UnauthorizedException("Refresh token không tồn tại"));

            if (tokenEntity.isRevoked() || tokenEntity.getExpiresAt().isBefore(LocalDateTime.now())) {
                throw new UnauthorizedException("Refresh token đã hết hạn hoặc bị thu hồi");
            }

            User user = userRepository.findByIdWithRoles(tokenEntity.getUser().getId())
                    .orElseThrow(() -> new UnauthorizedException("Không tìm thấy tài khoản"));
            if (user.getStatus() == UserStatus.LOCKED) {
                throw new UnauthorizedException("Tài khoản đã bị khóa");
            }

            tokenEntity.setRevoked(true);
            tokenEntity.setRevokedAt(LocalDateTime.now());
            refreshTokenRepository.save(tokenEntity);

            CustomUserDetails principal = new CustomUserDetails(user);
            String newAccessToken = jwtService.generateAccessToken(principal);
            String newRefreshToken = createRefreshToken(user);

            AuthResponse response = buildAuthResponse(user, newAccessToken, newRefreshToken);
            recentRotations.put(hash, new CachedRotation(response, LocalDateTime.now().plusSeconds(ROTATION_GRACE_SECONDS)));
            return response;
        }
    }

    @Transactional
    public void logout(String rawRefreshToken) {
        if (rawRefreshToken != null && !rawRefreshToken.isBlank()) {
            String hash = jwtService.hashToken(rawRefreshToken.trim());
            recentRotations.remove(hash);
            refreshTokenRepository.findByTokenHash(hash).ifPresent(rt -> {
                rt.setRevoked(true);
                rt.setRevokedAt(LocalDateTime.now());
                refreshTokenRepository.save(rt);
            });
        }
    }

    @Transactional
    public void changePassword(ChangePasswordRequest request) {
        Long userId = SecurityUtils.getCurrentUserId();
        User user = userRepository.findByIdWithRoles(userId)
                .orElseThrow(() -> new UnauthorizedException("Không tìm thấy tài khoản"));

        if (!passwordEncoder.matches(request.getCurrentPassword(), user.getPasswordHash())) {
            throw new BusinessException("Mật khẩu hiện tại không đúng");
        }
        if (passwordEncoder.matches(request.getNewPassword(), user.getPasswordHash())) {
            throw new BusinessException("Mật khẩu mới phải khác mật khẩu hiện tại");
        }

        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);
        refreshTokenRepository.revokeAllByUserId(userId, LocalDateTime.now());

        activityLogService.log(userId, user.getUsername(), "CHANGE_PASSWORD", "USER", userId, "Đổi mật khẩu tài khoản");
    }

    @Transactional(readOnly = true)
    public AuthResponse.UserProfileDto getCurrentProfile() {
        Long userId = SecurityUtils.getCurrentUserId();
        User user = userRepository.findByIdWithRoles(userId)
                .orElseThrow(() -> new UnauthorizedException("Không tìm thấy tài khoản"));
        return toProfileDto(user);
    }

    private String createRefreshToken(User user) {
        String rawToken = jwtService.generateOpaqueRefreshToken();
        RefreshToken rt = RefreshToken.builder()
                .user(user)
                .tokenHash(jwtService.hashToken(rawToken))
                .expiresAt(LocalDateTime.now().plusNanos(jwtService.getRefreshExpirationMs() * 1_000_000L))
                .revoked(false)
                .build();
        refreshTokenRepository.save(rt);
        return rawToken;
    }

    private AuthResponse buildAuthResponse(User user, String accessToken, String refreshToken) {
        return AuthResponse.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .tokenType("Bearer")
                .expiresInMs(jwtService.getAccessExpirationMs())
                .user(toProfileDto(user))
                .build();
    }

    private AuthResponse.UserProfileDto toProfileDto(User user) {
        List<String> roles = user.getUserRoles().stream()
                .map(ur -> ur.getRole().getCode().name())
                .sorted()
                .toList();
        Long residentId = residentRepository.findByUserIdAndDeletedAtIsNull(user.getId())
                .map(Resident::getId)
                .orElse(null);

        return AuthResponse.UserProfileDto.builder()
                .id(user.getId())
                .username(user.getUsername())
                .fullName(user.getFullName())
                .email(user.getEmail())
                .phone(user.getPhone())
                .avatarUrl(user.getAvatarUrl())
                .status(user.getStatus().name())
                .roles(roles)
                .residentId(residentId)
                .build();
    }
}
