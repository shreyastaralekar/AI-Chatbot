package com.shreyas.aichatbot.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Sliding-window limit on chat messages per user (protects the free API quotas and the server). */
@Component
public class ChatRateLimiter {

    private static final long WINDOW_MILLIS = 60_000;

    private final int maxPerMinute;
    private final Map<String, Deque<Long>> hits = new ConcurrentHashMap<>();

    public ChatRateLimiter(@Value("${app.rate-limit.messages-per-minute:20}") int maxPerMinute) {
        this.maxPerMinute = maxPerMinute;
    }

    public boolean tryAcquire(String user) {
        return tryAcquire(user, System.currentTimeMillis());
    }

    boolean tryAcquire(String user, long nowMillis) {
        if (maxPerMinute <= 0 || user == null) {
            return true;   // limiting disabled
        }
        Deque<Long> window = hits.computeIfAbsent(user, key -> new ArrayDeque<>());
        synchronized (window) {
            while (!window.isEmpty() && nowMillis - window.peekFirst() >= WINDOW_MILLIS) {
                window.pollFirst();
            }
            if (window.size() >= maxPerMinute) {
                return false;
            }
            window.addLast(nowMillis);
            return true;
        }
    }
}
