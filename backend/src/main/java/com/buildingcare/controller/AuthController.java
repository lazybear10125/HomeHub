package com.buildingcare.controller;

import com.buildingcare.common.ApiResponse;
import com.buildingcare.dto.auth.AuthResponse;
import com.buildingcare.dto.auth.ChangePasswordRequest;
import com.buildingcare.dto.auth.LoginRequest;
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

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private static final String REFRESH_COOKIE_NAME = "bc_refresh_token";

    private final AuthService authService;

    @Value("${app.jwt.cookie-secure:false}")
    private boolean cookieSecure;

    @Value("${app.jwt.refresh-expiration-ms:604800000}")
    private long refreshExpirationMs;

    @PostMapping("/login")
    public ApiResponse<AuthResponse> login(@Valid @RequestBody LoginRequest request, HttpServletResponse response) {
        AuthResponse auth = authService.login(request);
        setRefreshCookie(response, auth.getRefreshToken(), refreshExpirationMs / 1000L);
        return ApiResponse.ok("Đăng nhập thành công", auth);
    }

    @PostMapping("/refresh")
    public ApiResponse<AuthResponse> refresh(HttpServletRequest request,
                                             HttpServletResponse response,
                                             @RequestBody(required = false) Map<String, String> body) {
        String rawToken = extractRefreshToken(request, body);
        AuthResponse auth = authService.refresh(rawToken);
        setRefreshCookie(response, auth.getRefreshToken(), refreshExpirationMs / 1000L);
        return ApiResponse.ok("Làm mới phiên đăng nhập thành công", auth);
    }

    @PostMapping("/logout")
    public ApiResponse<Void> logout(HttpServletRequest request,
                                    HttpServletResponse response,
                                    @RequestBody(required = false) Map<String, String> body) {
        String rawToken = extractRefreshToken(request, body);
        authService.logout(rawToken);
        setRefreshCookie(response, "", 0);
        return ApiResponse.ok("Đăng xuất thành công", null);
    }

    @PostMapping("/change-password")
    public ApiResponse<Void> changePassword(@Valid @RequestBody ChangePasswordRequest request,
                                            HttpServletResponse response) {
        authService.changePassword(request);
        setRefreshCookie(response, "", 0);
        return ApiResponse.ok("Đổi mật khẩu thành công. Vui lòng đăng nhập lại", null);
    }

    @GetMapping("/me")
    public ApiResponse<AuthResponse.UserProfileDto> me() {
        return ApiResponse.ok(authService.getCurrentProfile());
    }

    private String extractRefreshToken(HttpServletRequest request, Map<String, String> body) {
        if (request.getCookies() != null) {
            for (Cookie c : request.getCookies()) {
                if (REFRESH_COOKIE_NAME.equals(c.getName()) && c.getValue() != null && !c.getValue().isBlank()) {
                    return c.getValue();
                }
            }
        }
        return body != null ? body.get("refreshToken") : null;
    }

    private void setRefreshCookie(HttpServletResponse response, String value, long maxAgeSeconds) {
        ResponseCookie cookie = ResponseCookie.from(REFRESH_COOKIE_NAME, value)
                .httpOnly(true)
                .secure(cookieSecure)
                .path("/api/auth")
                .maxAge(maxAgeSeconds)
                .sameSite("Lax")
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }
}
