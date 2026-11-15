package com.linkintersystems.myai.domain.user;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

public record RememberedLogin(String tokenHash, UserName user, Instant expiresAt) {

    public RememberedLogin {
        Objects.requireNonNull(tokenHash, "tokenHash");
        Objects.requireNonNull(user, "user");
        Objects.requireNonNull(expiresAt, "expiresAt");
    }

    public RememberedLogin renewedAt(Instant now, Duration duration) {
        return new RememberedLogin(tokenHash, user, now.plus(duration));
    }

    public boolean isRenewalDueAt(Instant now, Duration duration, Duration granularity) {
        return expiresAt.isBefore(now.plus(duration).minus(granularity));
    }

    public boolean isExpiredAt(Instant now) {
        return !now.isBefore(expiresAt);
    }

    @Override
    public String toString() {
        return "RememberedLogin[" + user + " until " + expiresAt + "]";
    }
}
