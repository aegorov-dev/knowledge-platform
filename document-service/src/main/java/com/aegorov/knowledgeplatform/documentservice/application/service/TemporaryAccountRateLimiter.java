package com.aegorov.knowledgeplatform.documentservice.application.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class TemporaryAccountRateLimiter {

    private final Clock clock;
    private final int maxAttempts;
    private final Duration window;
    private final ConcurrentHashMap<String, Deque<Instant>> attemptsByClient = new ConcurrentHashMap<>();

    public TemporaryAccountRateLimiter(
            Clock clock,
            @Value("${knowledge-platform.demo-account.rate-limit.max-attempts:5}") int maxAttempts,
            @Value("${knowledge-platform.demo-account.rate-limit.window:PT1H}") Duration window) {
        this.clock = clock;
        this.maxAttempts = maxAttempts;
        this.window = window;
    }

    public boolean tryAcquire(String clientKey) {
        Instant now = clock.instant();
        Deque<Instant> attempts = attemptsByClient.computeIfAbsent(clientKey, ignored -> new ArrayDeque<>());
        synchronized (attempts) {
            Instant earliestAllowed = now.minus(window);
            while (!attempts.isEmpty() && !attempts.peekFirst().isAfter(earliestAllowed)) {
                attempts.removeFirst();
            }
            if (attempts.size() >= maxAttempts) {
                return false;
            }
            attempts.addLast(now);
            return true;
        }
    }
}
