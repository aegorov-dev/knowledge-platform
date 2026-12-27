package com.aegorov.knowledgeplatform.documentservice.application.service;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class TemporaryAccountRateLimiterTest {

    @Test
    void limitsAccountCreationPerClientAndWindow() {
        var limiter = new TemporaryAccountRateLimiter(
                Clock.fixed(Instant.parse("2026-12-27T05:00:00Z"), ZoneOffset.UTC),
                2,
                Duration.ofHours(1));

        assertThat(limiter.tryAcquire("198.51.100.10")).isTrue();
        assertThat(limiter.tryAcquire("198.51.100.10")).isTrue();
        assertThat(limiter.tryAcquire("198.51.100.10")).isFalse();
        assertThat(limiter.tryAcquire("198.51.100.11")).isTrue();
    }
}
