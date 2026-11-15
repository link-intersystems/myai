package com.linkintersystems.myai.port.out.registry;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

public final class RegistryRateLimitedException extends ImageRegistryException {

    private final Optional<Instant> retryAt;

    public RegistryRateLimitedException(String message, Optional<Instant> retryAt) {
        super(message, null);
        this.retryAt = Objects.requireNonNull(retryAt, "retryAt");
    }

    public Optional<Instant> retryAt() {
        return retryAt;
    }
}
