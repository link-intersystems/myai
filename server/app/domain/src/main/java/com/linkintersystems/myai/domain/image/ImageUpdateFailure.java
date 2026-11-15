package com.linkintersystems.myai.domain.image;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

public record ImageUpdateFailure(String reason, Instant at, Optional<Instant> retryAt) {

    public ImageUpdateFailure {
        Objects.requireNonNull(reason, "reason");
        Objects.requireNonNull(at, "at");
        Objects.requireNonNull(retryAt, "retryAt");
    }

    boolean holdsBack(Instant now) {
        return retryAt.filter(now::isBefore).isPresent();
    }
}
