package com.buildingcare.security;

import com.buildingcare.exception.BusinessException;
import com.buildingcare.exception.TooManyRequestsException;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Sliding-window rate limiter and duplicate-burst anti-spam guard for HomeHub Chat.
 */
@Component
public class ChatRateLimiter {

    private static final int MAX_MESSAGES_PER_WINDOW = 20;
    private static final long WINDOW_SECONDS = 15L;
    private static final int MAX_IDENTICAL_BURST = 3;
    private static final long IDENTICAL_WINDOW_SECONDS = 12L;
    private static final int PRUNE_EVERY_CALLS = 100;
    private static final int MAX_TRACKED_USERS = 5000;

    private final ConcurrentHashMap<Long, UserSendHistory> userHistories = new ConcurrentHashMap<>();
    private final AtomicInteger callCounter = new AtomicInteger(0);

    public void checkAndRecordMessage(Long userId, String normalizedContent) {
        if (userId == null) {
            return;
        }
        Instant now = Instant.now();
        Instant windowCutoff = now.minusSeconds(WINDOW_SECONDS);
        Instant burstCutoff = now.minusSeconds(IDENTICAL_WINDOW_SECONDS);

        if (callCounter.incrementAndGet() % PRUNE_EVERY_CALLS == 0 || userHistories.size() > MAX_TRACKED_USERS) {
            pruneExpired(windowCutoff);
        }

        UserSendHistory history = userHistories.computeIfAbsent(userId, id -> new UserSendHistory());
        synchronized (history) {
            while (!history.timestamps.isEmpty() && history.timestamps.peekFirst().isBefore(windowCutoff)) {
                history.timestamps.pollFirst();
            }
            if (history.timestamps.size() >= MAX_MESSAGES_PER_WINDOW) {
                throw new TooManyRequestsException(
                        "Bạn đang gửi tin nhắn quá nhanh. Vui lòng chờ vài giây rồi thử lại");
            }

            if (normalizedContent != null && !normalizedContent.isBlank()) {
                while (!history.recentTexts.isEmpty() && history.recentTexts.peekFirst().timestamp().isBefore(burstCutoff)) {
                    history.recentTexts.pollFirst();
                }
                long sameCount = history.recentTexts.stream()
                        .filter(entry -> entry.text().equalsIgnoreCase(normalizedContent))
                        .count();
                if (sameCount >= MAX_IDENTICAL_BURST) {
                    throw new BusinessException(
                            "Phát hiện gửi lặp nội dung liên tục. Vui lòng tránh spam trong phòng chat");
                }
                history.recentTexts.addLast(new RecentText(normalizedContent, now));
            }

            history.timestamps.addLast(now);
        }
    }

    public void clear() {
        userHistories.clear();
        callCounter.set(0);
    }

    private void pruneExpired(Instant cutoff) {
        Iterator<Map.Entry<Long, UserSendHistory>> it = userHistories.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Long, UserSendHistory> entry = it.next();
            UserSendHistory history = entry.getValue();
            synchronized (history) {
                while (!history.timestamps.isEmpty() && history.timestamps.peekFirst().isBefore(cutoff)) {
                    history.timestamps.pollFirst();
                }
                while (!history.recentTexts.isEmpty() && history.recentTexts.peekFirst().timestamp().isBefore(cutoff)) {
                    history.recentTexts.pollFirst();
                }
                if (history.timestamps.isEmpty() && history.recentTexts.isEmpty()) {
                    it.remove();
                }
            }
        }
    }

    private static class UserSendHistory {
        final Deque<Instant> timestamps = new ArrayDeque<>();
        final Deque<RecentText> recentTexts = new ArrayDeque<>();
    }

    private record RecentText(String text, Instant timestamp) {}
}
