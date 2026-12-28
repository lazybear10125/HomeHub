package com.buildingcare.security;

import com.buildingcare.exception.TooManyRequestsException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class LoginAttemptService {

    @Value("${app.login.max-user-failures:5}")
    private int maxUserFailures;

    @Value("${app.login.max-ip-failures:15}")
    private int maxIpFailures;

    @Value("${app.login.lock-seconds:300}")
    private long lockSeconds;

    private static final class AttemptBucket {
        int failures;
        Instant windowStart = Instant.now();
        Instant lockedUntil;
    }

    private final ConcurrentHashMap<String, AttemptBucket> buckets = new ConcurrentHashMap<>();

    public void checkAllowed(String username, String clientIp) {
        Instant now = Instant.now();
        checkKey("user:" + normalizeUsername(username), now);
        if (clientIp != null && !clientIp.isBlank() && !"unknown".equals(clientIp)) {
            checkKey("ip:" + clientIp.trim(), now);
        }
    }

    public void recordFailure(String username, String clientIp) {
        Instant now = Instant.now();
        recordKey("user:" + normalizeUsername(username), Math.max(1, maxUserFailures), now);
        if (clientIp != null && !clientIp.isBlank() && !"unknown".equals(clientIp)) {
            recordKey("ip:" + clientIp.trim(), Math.max(1, maxIpFailures), now);
        }
    }

    public void recordSuccess(String username, String clientIp) {
        buckets.remove("user:" + normalizeUsername(username));
        if (clientIp != null && !clientIp.isBlank() && !"unknown".equals(clientIp)) {
            buckets.remove("ip:" + clientIp.trim());
        }
    }

    private void checkKey(String key, Instant now) {
        AttemptBucket bucket = buckets.get(key);
        if (bucket == null) {
            return;
        }
        synchronized (bucket) {
            if (bucket.lockedUntil != null) {
                if (now.isBefore(bucket.lockedUntil)) {
                    throw new TooManyRequestsException(
                            "Quá nhiều lần đăng nhập thất bại. Vui lòng thử lại sau ít phút");
                }
                bucket.failures = 0;
                bucket.lockedUntil = null;
                bucket.windowStart = now;
            }
        }
    }

    private void recordKey(String key, int threshold, Instant now) {
        long window = Math.max(1L, lockSeconds);
        AttemptBucket bucket = buckets.computeIfAbsent(key, k -> new AttemptBucket());
        synchronized (bucket) {
            if (bucket.lockedUntil != null && !now.isBefore(bucket.lockedUntil)) {
                bucket.failures = 0;
                bucket.lockedUntil = null;
                bucket.windowStart = now;
            } else if (bucket.windowStart.plusSeconds(window).isBefore(now)) {
                bucket.failures = 0;
                bucket.windowStart = now;
            }
            bucket.failures++;
            if (bucket.failures >= threshold) {
                bucket.lockedUntil = now.plusSeconds(window);
            }
        }
    }

    private static String normalizeUsername(String username) {
        return username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
    }

    public void clear() {
        buckets.clear();
    }
}
