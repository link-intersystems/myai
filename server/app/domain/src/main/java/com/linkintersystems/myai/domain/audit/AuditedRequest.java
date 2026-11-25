package com.linkintersystems.myai.domain.audit;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

public record AuditedRequest(Instant at, Duration duration, int status, RequestOutcome outcome, int thread,
        String path, Optional<String> strategy, Optional<String> service, Optional<String> model) {

    public AuditedRequest {
        Objects.requireNonNull(at, "at");
        Objects.requireNonNull(duration, "duration");
        Objects.requireNonNull(outcome, "outcome");
        Objects.requireNonNull(path, "path");
        Objects.requireNonNull(strategy, "strategy");
        Objects.requireNonNull(service, "service");
        Objects.requireNonNull(model, "model");
        if (thread < 1) {
            throw new IllegalArgumentException("Threads are numbered from 1: " + thread);
        }
    }
}
