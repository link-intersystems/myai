package com.linkintersystems.myai.adapter.registry;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class RetryAfterTest {

    private final Clock clock = Clock.fixed(Instant.parse("2026-11-15T10:00:00Z"), ZoneOffset.UTC);

    @Test
    void readsSecondsAndHttpDates() {
        assertThat(new RetryAfter(Optional.of("3600")).retryAt(clock)).contains(Instant.parse("2026-11-15T11:00:00Z"));
        assertThat(new RetryAfter(Optional.of("Sun, 15 Nov 2026 12:30:00 GMT")).retryAt(clock)).contains(Instant.parse("2026-11-15T12:30:00Z"));
    }

    @Test
    void ignoresAMissingOrUnreadableHeader() {
        assertThat(new RetryAfter(Optional.empty()).retryAt(clock)).isEmpty();
        assertThat(new RetryAfter(Optional.of("soon")).retryAt(clock)).isEmpty();
    }
}
