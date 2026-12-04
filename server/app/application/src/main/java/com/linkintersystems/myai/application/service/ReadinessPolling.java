package com.linkintersystems.myai.application.service;

import java.time.Duration;
import java.util.Objects;

public record ReadinessPolling(Duration interval, int attempts) {

    public ReadinessPolling {
        Objects.requireNonNull(interval, "interval");
        if (interval.isNegative()) {
            throw new IllegalArgumentException("The readiness polling interval cannot be negative: " + interval);
        }
        if (attempts < 1) {
            throw new IllegalArgumentException("Readiness polling needs at least one attempt: " + attempts);
        }
    }
}
