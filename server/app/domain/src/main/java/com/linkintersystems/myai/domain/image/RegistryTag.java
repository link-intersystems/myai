package com.linkintersystems.myai.domain.image;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

public record RegistryTag(String name, Optional<Instant> published) {

    public RegistryTag {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(published, "published");
        if (name.isBlank()) {
            throw new IllegalArgumentException("A registry tag needs a name");
        }
    }
}
