package com.buildingcare.security;

import com.buildingcare.config.AiProperties;
import com.buildingcare.exception.TooManyRequestsException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

@Component
@RequiredArgsConstructor
public class AiChatRateLimiter {

    private static final int PRUNE_EVERY_CALLS = 100;
    private static final int MAX_TRACKED_USERS = 2000;

    private final AiProperties aiProperties;
    private final ConcurrentHashMap<Long, Deque<Instant>> requestLogs = new ConcurrentHashMap<>();
    private final AtomicInteger callCounter = new AtomicInteger(0);

    public void checkAndRecord(Long userId) {
        if (userId == null) {
            return;
        }
        int maxRequests = Math.max(1, aiProperties.getRateLimitMaxRequests());
        long windowSeconds = Math.max(1L, aiProperties.getRateLimitWindowSeconds());
        Instant now = Instant.now();
        Instant cutoff = now.minusSeconds(windowSeconds);

        if (callCounter.incrementAndGet() % PRUNE_EVERY_CALLS == 0 || requestLogs.size() > MAX_TRACKED_USERS) {
            pruneExpiredEntries(cutoff);
        }

        Deque<Instant> timestamps = requestLogs.computeIfAbsent(userId, id -> new ArrayDeque<>());
        synchronized (timestamps) {
            while (!timestamps.isEmpty() && timestamps.peekFirst().isBefore(cutoff)) {
                timestamps.pollFirst();
            }
            if (timestamps.size() >= maxRequests) {
                throw new TooManyRequestsException(
                        "Bạn đang gửi quá nhiều tin nhắn tới trợ lý AI. Vui lòng chờ ít phút hoặc dùng biểu mẫu truyền thống");
            }
            timestamps.addLast(now);
        }
    }

    public int pruneExpiredEntries(Instant cutoff) {
        int removed = 0;
        Iterator<Map.Entry<Long, Deque<Instant>>> iterator = requestLogs.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<Long, Deque<Instant>> entry = iterator.next();
            Deque<Instant> timestamps = entry.getValue();
            synchronized (timestamps) {
                while (!timestamps.isEmpty() && timestamps.peekFirst().isBefore(cutoff)) {
                    timestamps.pollFirst();
                }
                if (timestamps.isEmpty()) {
                    iterator.remove();
                    removed++;
                }
            }
        }
        return removed;
    }

    public int trackedUserCount() {
        return requestLogs.size();
    }

    public void clear() {
        requestLogs.clear();
        callCounter.set(0);
    }
}
