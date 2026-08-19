package com.huangmin.agentscope.nacos.a2a.a2a;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class A2aRateLimiter {

    private static final Logger log = LoggerFactory.getLogger(A2aRateLimiter.class);

    private static final long CLEANUP_INTERVAL_MILLIS = 60_000L;

    @Value("${a2a.rate-limit.enabled:true}")
    private boolean enabled;

    @Value("${a2a.rate-limit.max-requests:60}")
    private int maxRequests;

    @Value("${a2a.rate-limit.window-seconds:60}")
    private int windowSeconds;

    private final Map<String, ConcurrentLinkedDeque<Long>> requestTimestamps =
            new ConcurrentHashMap<>();

    private volatile long lastCleanupMillis = 0L;

    public boolean allow(String requestId, String clientIp) {
        if (!enabled) {
            return true;
        }

        long now = System.currentTimeMillis();
        long windowStart = now - windowSeconds * 1000L;

        ConcurrentLinkedDeque<Long> timestamps =
                requestTimestamps.computeIfAbsent(clientIp, k -> new ConcurrentLinkedDeque<>());

        synchronized (timestamps) {
            while (!timestamps.isEmpty() && timestamps.peekFirst() < windowStart) {
                timestamps.pollFirst();
            }

            if (timestamps.size() >= maxRequests) {
                log.warn(
                        "[A2A] requestId={}, clientIp={}, rate limited ({} requests in {}s)",
                        requestId,
                        clientIp,
                        timestamps.size(),
                        windowSeconds);
                return false;
            }

            timestamps.addLast(now);
        }

        cleanupExpiredIfNeeded(now);
        return true;
    }

    /**
     * 定期清理已无有效请求记录的 IP 条目，避免 requestTimestamps 只增不删导致内存泄漏。
     */
    private void cleanupExpiredIfNeeded(long now) {
        if (now - lastCleanupMillis < CLEANUP_INTERVAL_MILLIS) {
            return;
        }
        synchronized (this) {
            if (now - lastCleanupMillis < CLEANUP_INTERVAL_MILLIS) {
                return;
            }
            lastCleanupMillis = now;
            long windowStart = now - windowSeconds * 1000L;
            requestTimestamps.entrySet().removeIf(entry -> {
                ConcurrentLinkedDeque<Long> deque = entry.getValue();
                synchronized (deque) {
                    while (!deque.isEmpty() && deque.peekFirst() < windowStart) {
                        deque.pollFirst();
                    }
                    return deque.isEmpty();
                }
            });
        }
    }
}
