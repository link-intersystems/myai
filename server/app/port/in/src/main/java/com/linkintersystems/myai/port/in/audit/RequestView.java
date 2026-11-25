package com.linkintersystems.myai.port.in.audit;

import java.time.Instant;
import java.util.Objects;

public record RequestView(Instant at, long durationMillis, int status, String outcome, String path, String strategy,
        String service, String model) {

    public RequestView {
        Objects.requireNonNull(at, "at");
        Objects.requireNonNull(outcome, "outcome");
        Objects.requireNonNull(path, "path");
        Objects.requireNonNull(strategy, "strategy");
        Objects.requireNonNull(service, "service");
        Objects.requireNonNull(model, "model");
    }
}
