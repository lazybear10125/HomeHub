package com.buildingcare.security;

import com.buildingcare.exception.TooManyRequestsException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class PasswordResetRateLimiter {

    @Value("${app.password-reset.rate-limit-max-requests:3}")
    private int maxRequests;

    @Value("${app.password-reset.rate-limit-window-seconds:300}")
    private long windowSeconds;

    private final ConcurrentHashMap<String, Deque<Instant>> requestLogs = new ConcurrentHashMap<>();

    public void checkAndRecord(String key) {
        if (key == null || key.isBlank()) {
            return;
        }
        Instant now = Instant.now();
        Instant cutoff = now.minusSeconds(windowSeconds);
        Deque<Instant> timestamps = requestLogs.computeIfAbsent(key, k -> new ArrayDeque<>());

        synchronized (timestamps) {
            while (!timestamps.isEmpty() && timestamps.peekFirst().isBefore(cutoff)) {
                timestamps.pollFirst();
            }
            if (timestamps.size() >= maxRequests) {
                throw new TooManyRequestsException(
                        "Bạn đã gửi quá nhiều yêu cầu đặt lại mật khẩu. Vui lòng thử lại sau ít phút");
            }
            timestamps.addLast(now);
        }
    }

    public void clear() {
        requestLogs.clear();
    }
}
