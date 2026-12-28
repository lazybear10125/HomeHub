package com.buildingcare.config;

import com.buildingcare.common.ApiResponse;
import com.buildingcare.security.JwtAuthenticationFilter;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.net.URI;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private static final List<String> OFFICIAL_VERCEL_ORIGINS = List.of(
            "https://frontend-tiktok-ui.vercel.app",
            "https://home-hub-tiktok-ui.vercel.app"
    );

    private static final List<String> CAPACITOR_NATIVE_ORIGINS = List.of(
            "capacitor://localhost",
            "ionic://localhost",
            "https://localhost"
    );

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final ObjectMapper objectMapper;
    private final org.springframework.core.env.Environment environment;

    @Value("${app.cors.allowed-origins:http://localhost:*,http://127.0.0.1:*}")
    private String allowedOrigins;

    @Value("${app.frontend-url:}")
    private String frontendUrl;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((req, res, authEx) -> {
                            res.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                            res.setContentType(MediaType.APPLICATION_JSON_VALUE);
                            res.setCharacterEncoding("UTF-8");
                            String msg = req.getAttribute("jwt_error") != null
                                    ? "Phiên đăng nhập đã hết hạn hoặc token không hợp lệ"
                                    : "Vui lòng đăng nhập để tiếp tục";
                            objectMapper.writeValue(res.getOutputStream(), ApiResponse.error(msg));
                        })
                        .accessDeniedHandler((req, res, deniedEx) -> {
                            res.setStatus(HttpServletResponse.SC_FORBIDDEN);
                            res.setContentType(MediaType.APPLICATION_JSON_VALUE);
                            res.setCharacterEncoding("UTF-8");
                            objectMapper.writeValue(res.getOutputStream(),
                                    ApiResponse.error("Bạn không có quyền truy cập tài nguyên này"));
                        }))
                .authorizeHttpRequests(auth -> {
                    auth
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers(
                                "/api/auth/login",
                                "/api/auth/register",
                                "/api/auth/forgot-password",
                                "/api/auth/reset-password",
                                "/api/auth/refresh",
                                "/api/auth/logout")
                        .permitAll()
                        .requestMatchers("/ws-chat", "/ws-chat/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/internal/jobs/run").permitAll()
                        .requestMatchers(HttpMethod.GET, "/uploads/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/health").permitAll();
                    if (!isProductionProfile()) {
                        auth.requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll();
                    } else {
                        auth.requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").hasRole("ADMIN");
                    }
                    auth.anyRequest().authenticated();
                })
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    private boolean isProductionProfile() {
        return Arrays.stream(environment.getActiveProfiles())
                .anyMatch(p -> "prod".equalsIgnoreCase(p)
                        || "production".equalsIgnoreCase(p)
                        || "render".equalsIgnoreCase(p));
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOriginPatterns(resolveAllowedOriginPatterns());
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of(
                "Authorization",
                "Content-Type",
                "Accept",
                "Origin",
                "X-Requested-With",
                "X-Client-Platform",
                "Cache-Control",
                "Pragma",
                "Access-Control-Request-Method",
                "Access-Control-Request-Headers"
        ));
        config.setExposedHeaders(List.of("Content-Disposition", "Content-Type", "Authorization"));
        config.setAllowCredentials(true);
        config.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    public List<String> resolveAllowedOriginPatterns() {
        boolean production = isProductionProfile();
        Set<String> originPatterns = new LinkedHashSet<>();

        Arrays.stream(allowedOrigins.split(","))
                .map(SecurityConfig::normalizeOriginPattern)
                .filter(pattern -> isSafeOriginPattern(pattern, production))
                .forEach(originPatterns::add);

        String normalizedFrontend = normalizeOriginPattern(frontendUrl);
        if (isSafeOriginPattern(normalizedFrontend, production)) {
            originPatterns.add(normalizedFrontend);
        }

        // Allow only verified production web domains and exact Capacitor native origins in all profiles
        originPatterns.addAll(OFFICIAL_VERCEL_ORIGINS);
        originPatterns.addAll(CAPACITOR_NATIVE_ORIGINS);

        if (!production) {
            originPatterns.add("http://localhost:*");
            originPatterns.add("http://127.0.0.1:*");
        }

        return List.copyOf(originPatterns);
    }

    private static String normalizeOriginPattern(String raw) {
        if (raw == null) {
            return "";
        }
        String trimmed = raw.trim();
        while (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1).trim();
        }
        return trimmed;
    }

    private static boolean isSafeOriginPattern(String pattern, boolean production) {
        if (pattern == null || pattern.isEmpty()) {
            return false;
        }
        if ("*".equals(pattern) || "http://*".equalsIgnoreCase(pattern) || "https://*".equalsIgnoreCase(pattern)
                || "https://*.vercel.app".equalsIgnoreCase(pattern)) {
            return false;
        }
        if (production && (pattern.contains("*") || pattern.contains("?"))) {
            return false;
        }
        try {
            String probe = pattern.replace("*", "sub");
            URI uri = URI.create(probe);
            String scheme = uri.getScheme();
            String host = uri.getHost();
            if ("capacitor".equalsIgnoreCase(scheme) || "ionic".equalsIgnoreCase(scheme)) {
                return "localhost".equalsIgnoreCase(host);
            }
            if (production) {
                if (!"https".equalsIgnoreCase(scheme) || host == null || host.isBlank()) {
                    return false;
                }
                if ("localhost".equalsIgnoreCase(host)) {
                    return uri.getPort() == -1;
                }
                return !"127.0.0.1".equals(host) && !"::1".equals(host) && !"[::1]".equals(host);
            }
            return ("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme))
                    && host != null
                    && !host.isBlank();
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration configuration) throws Exception {
        return configuration.getAuthenticationManager();
    }
}
