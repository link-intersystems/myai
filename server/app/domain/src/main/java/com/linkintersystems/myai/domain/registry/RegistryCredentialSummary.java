package com.linkintersystems.myai.domain.registry;

import java.time.Instant;
import java.util.Objects;

public record RegistryCredentialSummary(RegistryHost registry, String userName, Instant savedAt) {

    public RegistryCredentialSummary {
        Objects.requireNonNull(registry, "registry");
        Objects.requireNonNull(userName, "userName");
        Objects.requireNonNull(savedAt, "savedAt");
    }
}
