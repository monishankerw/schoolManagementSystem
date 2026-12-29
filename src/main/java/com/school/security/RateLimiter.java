package com.school.security;

import com.school.exception.RateLimitExceededException;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Sliding-window rate limiter for sensitive actions (per user, per email or per IP). In-memory, so limits are per
 * application instance; Nginx rate limits (deploy/nginx) add a shared outer layer.
 */
@Component
public class RateLimiter {

    private final Map<String, Deque<Long>> windows = new ConcurrentHashMap<>();
    private final Clock clock;

    public RateLimiter() {
        this(Clock.systemUTC());
    }

    RateLimiter(Clock clock) {
        this.clock = clock;
    }

    /**
     * Records one attempt for {@code key}, or throws when {@code limit} attempts already happened within {@code window}.
     */
    public void check(String key, int limit, Duration window, String message) {
        long now = clock.millis();
        long start = now - window.toMillis();
        Deque<Long> hits = windows.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (hits) {
            while (!hits.isEmpty() && hits.peekFirst() <= start) {
                hits.pollFirst();
            }
            if (hits.size() >= limit) {
                long retryAfter = Math.max(1, (hits.peekFirst() + window.toMillis() - now) / 1000);
                throw new RateLimitExceededException(message, retryAfter);
            }
            hits.addLast(now);
        }
        if (windows.size() > 50_000) {
            windows.entrySet().removeIf(e -> {
                synchronized (e.getValue()) {
                    return e.getValue().isEmpty() || e.getValue().peekLast() <= start;
                }
            });
        }
    }

    /** For tests and admin tooling. */
    public void reset() {
        windows.clear();
    }
}
