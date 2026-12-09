package com.careerpilot.security;

import java.time.Clock;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;

/** Kaba kuvvet denemelerine karşı basit, bellek içi pencere: anahtar (IP|e-posta) başına dakikada 10 deneme. */
@Component
public class LoginAttemptLimiter {

    private final int maxAttempts;
    private static final long WINDOW_MILLIS = 60_000;

    private final Map<String, Deque<Long>> attempts = new ConcurrentHashMap<>();
    private final Clock clock = Clock.systemUTC();

    public LoginAttemptLimiter(
            @org.springframework.beans.factory.annotation.Value("${app.security.auth-attempts-per-minute:10}") int maxAttempts) {
        this.maxAttempts = maxAttempts;
    }

    /** @return false ise limit aşılmıştır. */
    public boolean tryAcquire(String key) {
        long now = clock.millis();
        Deque<Long> window = attempts.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (window) {
            while (!window.isEmpty() && now - window.peekFirst() > WINDOW_MILLIS) {
                window.pollFirst();
            }
            if (window.size() >= maxAttempts) {
                return false;
            }
            window.addLast(now);
            return true;
        }
    }
}
