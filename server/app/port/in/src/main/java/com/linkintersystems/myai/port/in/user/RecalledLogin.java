package com.linkintersystems.myai.port.in.user;

import java.time.Instant;
import java.util.Objects;

public record RecalledLogin(AuthenticatedUser user, Instant expiresAt) {

    public RecalledLogin {
        Objects.requireNonNull(user, "user");
        Objects.requireNonNull(expiresAt, "expiresAt");
    }
}
