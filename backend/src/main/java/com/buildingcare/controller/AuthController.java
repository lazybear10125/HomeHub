package com.buildingcare.controller;

import com.buildingcare.common.ApiResponse;
import com.buildingcare.dto.auth.AuthResponse;
import com.buildingcare.dto.auth.ChangePasswordRequest;
import com.buildingcare.dto.auth.ForgotPasswordRequest;
import com.buildingcare.dto.auth.LoginRequest;
import com.buildingcare.dto.auth.RegisterRequest;
import com.buildingcare.dto.auth.ResetPasswordRequest;
import com.buildingcare.exception.UnauthorizedException;
import com.buildingcare.service.AuthService;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private static final String REFRESH_COOKIE_NAME = "bc_refresh_token";
    private static final Object REGISTER_LOCK = new Object();

    private final AuthService authService;

    @Value("${app.jwt.cookie-secure:false}")
    private boolean cookieSecure;

    @Value("${app.jwt.cookie-same-site:Lax}")
    private String cookieSameSite;

    @Value("${app.jwt.refresh-expiration-ms:604800000}")
    private long refreshExpirationMs;

    @PostMapping("/login")
    public ApiResponse<AuthResponse> login(@Valid @RequestBody LoginRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse response) {
        AuthResponse auth = authService.login(request);
        setRefreshCookie(httpRequest, response, auth.getRefreshToken(), refreshExpirationMs / 1000L);
        attachMobileRefreshTokenIfEligible(httpRequest, auth);
        return ApiResponse.ok("Đăng nhập thành công", auth);
    }

    @PostMapping("/register")
    public ApiResponse<AuthResponse> register(@Valid @RequestBody RegisterRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse response) {
        AuthResponse auth;
        synchronized (REGISTER_LOCK) {
            auth = authService.register(request);
        }
        setRefreshCookie(httpRequest, response, auth.getRefreshToken(), refreshExpirationMs / 1000L);
        attachMobileRefreshTokenIfEligible(httpRequest, auth);
        return ApiResponse.ok("Đăng ký tài khoản thành công", auth);
    }

    @PostMapping("/forgot-password")
    public ApiResponse<Void> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request,
            HttpServletRequest httpRequest) {
        authService.forgotPassword(request, extractClientIp(httpRequest));
        return ApiResponse.ok(
                "Nếu email tồn tại trong hệ thống, hướng dẫn đặt lại mật khẩu đã được gửi tới hộp thư của bạn",
                null);
    }

    @PostMapping("/reset-password")
    public ApiResponse<Void> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        authService.resetPassword(request);
        return ApiResponse.ok("Đặt lại mật khẩu thành công. Vui lòng đăng nhập lại", null);
    }

    @PostMapping("/refresh")
    public ApiResponse<AuthResponse> refresh(HttpServletRequest request,
            HttpServletResponse response,
            @RequestBody(required = false) Map<String, String> body) {
        String rawToken = extractRefreshToken(request, body);
        try {
            AuthResponse auth = authService.refresh(rawToken);
            setRefreshCookie(request, response, auth.getRefreshToken(), refreshExpirationMs / 1000L);
            attachMobileRefreshTokenIfEligible(request, auth);
            return ApiResponse.ok("Làm mới phiên đăng nhập thành công", auth);
        } catch (UnauthorizedException ex) {
            setRefreshCookie(request, response, "", 0);
            throw ex;
        }
    }

    @PostMapping("/logout")
    public ApiResponse<Void> logout(HttpServletRequest request,
            HttpServletResponse response,
            @RequestBody(required = false) Map<String, String> body) {
        String rawToken = extractRefreshToken(request, body);
        authService.logout(rawToken);
        setRefreshCookie(request, response, "", 0);
        return ApiResponse.ok("Đăng xuất thành công", null);
    }

    @PostMapping("/change-password")
    public ApiResponse<Void> changePassword(@Valid @RequestBody ChangePasswordRequest request,
            HttpServletRequest httpRequest,
            HttpServletResponse response) {
        authService.changePassword(request);
        setRefreshCookie(httpRequest, response, "", 0);
        return ApiResponse.ok("Đổi mật khẩu thành công. Vui lòng đăng nhập lại", null);
    }

    @GetMapping("/me")
    public ApiResponse<AuthResponse.UserProfileDto> me() {
        return ApiResponse.ok(authService.getCurrentProfile());
    }

    private String extractClientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return forwarded.split(",")[0].trim();
        }
        return request.getRemoteAddr();
    }

    private String extractRefreshToken(HttpServletRequest request, Map<String, String> body) {
        String bodyToken = body != null ? body.get("refreshToken") : null;
        if (isNativeMobileClient(request) && bodyToken != null && !bodyToken.isBlank()) {
            return bodyToken;
        }
        if (request != null && request.getCookies() != null) {
            for (Cookie c : request.getCookies()) {
                if (REFRESH_COOKIE_NAME.equals(c.getName()) && c.getValue() != null && !c.getValue().isBlank()) {
                    return c.getValue();
                }
            }
        }
        return bodyToken;
    }

    private void setRefreshCookie(HttpServletRequest request,
            HttpServletResponse response,
            String value,
            long maxAgeSeconds) {
        boolean isHttps = cookieSecure
                || (request != null && (request.isSecure()
                        || "https".equalsIgnoreCase(request.getHeader("X-Forwarded-Proto"))));
        String sameSite = (cookieSameSite == null || cookieSameSite.isBlank()) ? "Lax" : cookieSameSite.trim();
        if (isHttps && "Lax".equalsIgnoreCase(sameSite) && isCrossSiteRequest(request)) {
            sameSite = "None";
        }
        if ("None".equalsIgnoreCase(sameSite) && !isHttps) {
            isHttps = true;
        }
        ResponseCookie cookie = ResponseCookie.from(REFRESH_COOKIE_NAME, value)
                .httpOnly(true)
                .secure(isHttps)
                .path("/api/auth")
                .maxAge(maxAgeSeconds)
                .sameSite(sameSite)
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }

    private void attachMobileRefreshTokenIfEligible(HttpServletRequest request, AuthResponse auth) {
        if (auth != null && isNativeMobileClient(request)) {
            auth.setMobileRefreshToken(auth.getRefreshToken());
        }
    }

    private boolean isNativeMobileClient(HttpServletRequest request) {
        if (request == null) {
            return false;
        }
        String platform = request.getHeader("X-Client-Platform");
        if (!"android".equalsIgnoreCase(platform) && !"ios".equalsIgnoreCase(platform)) {
            return false;
        }
        String origin = request.getHeader("Origin");
        if (origin == null || origin.isBlank()) {
            return true;
        }
        try {
            URI uri = URI.create(origin.trim());
            String scheme = uri.getScheme();
            String host = uri.getHost();
            if ("capacitor".equalsIgnoreCase(scheme) || "ionic".equalsIgnoreCase(scheme)) {
                return "localhost".equalsIgnoreCase(host);
            }
            if ("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme)) {
                return "localhost".equalsIgnoreCase(host) || "127.0.0.1".equals(host);
            }
            return false;
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    private boolean isCrossSiteRequest(HttpServletRequest request) {
        if (request == null) {
            return false;
        }
        String origin = request.getHeader("Origin");
        if (origin == null || origin.isBlank()) {
            return false;
        }
        try {
            String originHost = URI.create(origin.trim()).getHost();
            String requestHost = request.getServerName();
            return originHost != null && requestHost != null && !originHost.equalsIgnoreCase(requestHost);
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }
}
