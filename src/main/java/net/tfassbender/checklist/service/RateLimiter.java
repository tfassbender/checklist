package net.tfassbender.checklist.service;

import jakarta.enterprise.context.ApplicationScoped;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;

/**
 * In-memory sliding-window rate limiter for login and registration.
 * Counts are lost on restart, which is fine for slowing down guessing.
 */
@ApplicationScoped
public class RateLimiter {

    private static final int CLEANUP_THRESHOLD = 10_000;

    private record Attempts(Duration window, Deque<Instant> times) {
        void removeExpired(Instant now) {
            Instant windowStart = now.minus(window);
            while (!times.isEmpty() && times.peekFirst().isBefore(windowStart)) {
                times.pollFirst();
            }
        }
    }

    private final Map<String, Attempts> attemptsByKey = new HashMap<>();

    public synchronized boolean isBlocked(String key, int maxAttempts) {
        Attempts attempts = attemptsByKey.get(key);
        if (attempts == null) {
            return false;
        }
        attempts.removeExpired(Instant.now());
        return attempts.times().size() >= maxAttempts;
    }

    public synchronized void record(String key, Duration window) {
        Instant now = Instant.now();
        attemptsByKey.computeIfAbsent(key, k -> new Attempts(window, new ArrayDeque<>())).times().addLast(now);
        // keeps the map from growing forever when someone tries many names
        if (attemptsByKey.size() > CLEANUP_THRESHOLD) {
            attemptsByKey.values().forEach(attempts -> attempts.removeExpired(now));
            attemptsByKey.values().removeIf(attempts -> attempts.times().isEmpty());
        }
    }
}
