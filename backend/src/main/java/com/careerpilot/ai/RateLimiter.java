package com.careerpilot.ai;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import org.springframework.stereotype.Component;

/**
 * Bellek içi, kayan 60 saniyelik pencere ile basit istek sınırlayıcı. Tek kullanıcılı bir
 * uygulama için harici bir rate-limit kütüphanesi (ör. Resilience4j) gereksiz mühendislik
 * karmaşıklığı olurdu — bu küçük, senkronize deque yeterlidir.
 */
@Component
public class RateLimiter {

    private final Deque<Instant> callTimestamps = new ArrayDeque<>();

    /** Çağrı yapılabilirse {@code true} döner ve zaman damgasını kaydeder; aksi halde {@code false}. */
    public synchronized boolean tryAcquire(int limitPerMinute) {
        Instant now = Instant.now();
        Instant windowStart = now.minusSeconds(60);
        while (!callTimestamps.isEmpty() && callTimestamps.peekFirst().isBefore(windowStart)) {
            callTimestamps.pollFirst();
        }
        if (callTimestamps.size() >= limitPerMinute) {
            return false;
        }
        callTimestamps.addLast(now);
        return true;
    }
}
