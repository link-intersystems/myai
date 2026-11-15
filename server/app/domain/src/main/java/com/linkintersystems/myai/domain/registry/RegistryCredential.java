package com.linkintersystems.myai.domain.registry;

import com.linkintersystems.myai.domain.secret.Secret;
import java.time.Instant;
import java.util.Objects;

public record RegistryCredential(RegistryHost registry, String userName, Secret secret, Instant savedAt) {

    public RegistryCredential {
        Objects.requireNonNull(registry, "registry");
        Objects.requireNonNull(userName, "userName");
        Objects.requireNonNull(secret, "secret");
        Objects.requireNonNull(savedAt, "savedAt");
        if (userName.isBlank()) {
            throw new IllegalArgumentException("A registry credential needs a user name");
        }
    }

    public RegistryCredentialSummary summary() {
        return new RegistryCredentialSummary(registry, userName, savedAt);
    }
}
