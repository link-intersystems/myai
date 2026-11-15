package com.linkintersystems.myai.domain.image;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

public record ImageUpdateFailure(String reason, Instant at, Optional<Instant> retryAt, boolean credentialRejected) {

    public ImageUpdateFailure {
        Objects.requireNonNull(reason, "reason");
        Objects.requireNonNull(at, "at");
        Objects.requireNonNull(retryAt, "retryAt");
    }

    public ImageUpdateFailure(String reason, Instant at, Optional<Instant> retryAt) {
        this(reason, at, retryAt, false);
    }

    boolean holdsBack(Instant now) {
        return retryAt.filter(now::isBefore).isPresent();
    }
}
