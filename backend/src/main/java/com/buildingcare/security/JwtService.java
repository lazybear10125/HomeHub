package com.buildingcare.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import java.util.Date;
import java.util.HexFormat;
import java.util.List;

@Slf4j
@Service
public class JwtService {

    @Value("${app.jwt.secret:}")
    private String configuredSecret;

    @Value("${app.jwt.access-expiration-ms:900000}")
    private long accessExpirationMs;

    @Value("${app.jwt.refresh-expiration-ms:604800000}")
    private long refreshExpirationMs;

    private final Environment environment;

    private SecretKey signingKey;

    public JwtService() {
        this(null);
    }

    @Autowired
    public JwtService(@org.springframework.lang.Nullable Environment environment) {
        this.environment = environment;
    }

    @PostConstruct
    public void init() {
        boolean prodProfile = isProductionProfile();
        if (configuredSecret == null || configuredSecret.isBlank()) {
            if (prodProfile) {
                throw new IllegalStateException("JWT_SECRET must be configured when running in a production profile.");
            }
            byte[] randomKey = new byte[48];
            new SecureRandom().nextBytes(randomKey);
            this.signingKey = Keys.hmacShaKeyFor(randomKey);
            log.warn("JWT_SECRET is not configured; generated an ephemeral signing key for this runtime.");
        } else {
            byte[] keyBytes;
            try {
                keyBytes = Decoders.BASE64.decode(configuredSecret);
            } catch (RuntimeException ex) {
                keyBytes = configuredSecret.getBytes(StandardCharsets.UTF_8);
            }
            if (keyBytes.length < 32) {
                if (prodProfile) {
                    throw new IllegalStateException("JWT_SECRET must be at least 32 bytes (256 bits) in a production profile.");
                }
                try {
                    keyBytes = MessageDigest.getInstance("SHA-256").digest(keyBytes);
                } catch (NoSuchAlgorithmException e) {
                    throw new IllegalStateException(e);
                }
            }
            this.signingKey = Keys.hmacShaKeyFor(keyBytes);
        }
    }

    private boolean isProductionProfile() {
        if (environment == null) {
            return false;
        }
        return Arrays.stream(environment.getActiveProfiles())
                .anyMatch(p -> "prod".equalsIgnoreCase(p)
                        || "production".equalsIgnoreCase(p)
                        || "render".equalsIgnoreCase(p));
    }

    public String generateAccessToken(CustomUserDetails user) {
        Date now = new Date();
        Date expiry = new Date(now.getTime() + accessExpirationMs);
        List<String> roles = user.getRoles().stream().map(Enum::name).toList();
        return Jwts.builder()
                .subject(user.getUsername())
                .claim("uid", user.getId())
                .claim("roles", roles)
                .issuedAt(now)
                .expiration(expiry)
                .signWith(signingKey)
                .compact();
    }

    public String generateOpaqueRefreshToken() {
        byte[] bytes = new byte[48];
        new SecureRandom().nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public String hashToken(String rawToken) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 not available", ex);
        }
    }

    public String extractUsername(String token) {
        return parseClaims(token).getSubject();
    }

    public boolean isTokenValid(String token, CustomUserDetails userDetails) {
        Claims claims = parseClaims(token);
        String username = claims.getSubject();
        Date expiration = claims.getExpiration();
        return username != null
                && username.equals(userDetails.getUsername())
                && expiration != null
                && expiration.after(new Date())
                && userDetails.isEnabled()
                && userDetails.isAccountNonLocked();
    }

    public long getAccessExpirationMs() {
        return accessExpirationMs;
    }

    public long getRefreshExpirationMs() {
        return refreshExpirationMs;
    }

    private Claims parseClaims(String token) {
        return Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}
