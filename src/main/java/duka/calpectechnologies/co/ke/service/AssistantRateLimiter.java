package duka.calpectechnologies.co.ke.service;

import duka.calpectechnologies.co.ke.exception.AiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Lightweight in-memory limits so a single user or anonymous visitor cannot
 * hammer the AI provider. Fine for the single-instance deployment.
 */
@Component
public class AssistantRateLimiter {

    private static final long WINDOW_MS = 60_000L;
    private static final String TOO_FAST = "You're sending messages too quickly. Please wait a moment and try again.";

    private final int supportPerMinute;
    private final int publicPerMinute;
    private final int publicDailyLimit;

    private final Map<String, Deque<Long>> windows = new ConcurrentHashMap<>();
    private final Object dailyLock = new Object();
    private LocalDate dailyDate = LocalDate.now();
    private int dailyUsed = 0;

    public AssistantRateLimiter(
            @Value("${duka.ai.support-per-minute:20}") int supportPerMinute,
            @Value("${duka.ai.public-per-minute:12}") int publicPerMinute,
            @Value("${duka.ai.public-daily-limit:2000}") int publicDailyLimit) {
        this.supportPerMinute = Math.max(1, supportPerMinute);
        this.publicPerMinute = Math.max(1, publicPerMinute);
        this.publicDailyLimit = Math.max(1, publicDailyLimit);
    }

    public void checkSupport(Long userId) {
        check("support:" + userId, supportPerMinute, TOO_FAST);
    }

    public void checkPublic(String ip) {
        check("public:" + ip, publicPerMinute, TOO_FAST);
        synchronized (dailyLock) {
            LocalDate today = LocalDate.now();
            if (!today.equals(dailyDate)) {
                dailyDate = today;
                dailyUsed = 0;
            }
            if (dailyUsed >= publicDailyLimit) {
                throw new AiException(HttpStatus.TOO_MANY_REQUESTS, "AI_RATE_LIMITED",
                        "The shopping assistant is busy right now. Please try again later.");
            }
            dailyUsed++;
        }
    }

    private void check(String key, int limit, String message) {
        long now = System.currentTimeMillis();
        Deque<Long> hits = windows.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (hits) {
            while (!hits.isEmpty() && now - hits.peekFirst() >= WINDOW_MS) {
                hits.pollFirst();
            }
            if (hits.size() >= limit) {
                throw new AiException(HttpStatus.TOO_MANY_REQUESTS, "AI_RATE_LIMITED", message);
            }
            hits.addLast(now);
        }
        if (windows.size() > 5000) {
            windows.entrySet().removeIf(entry -> {
                Deque<Long> deque = entry.getValue();
                synchronized (deque) {
                    return deque.isEmpty() || now - deque.peekLast() >= WINDOW_MS;
                }
            });
        }
    }
}
