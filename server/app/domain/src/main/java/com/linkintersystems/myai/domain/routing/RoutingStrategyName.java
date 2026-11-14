package com.linkintersystems.myai.domain.routing;

import java.util.Locale;
import java.util.Objects;

public record RoutingStrategyName(String value) {

    private static final int MAX_LENGTH = 64;

    public RoutingStrategyName {
        Objects.requireNonNull(value, "value");
        value = value.strip();
        if (value.isEmpty() || value.length() > MAX_LENGTH) {
            throw new IllegalArgumentException("A routing strategy name must have 1 to " + MAX_LENGTH + " characters");
        }
    }

    public boolean sameAs(RoutingStrategyName other) {
        return value.toLowerCase(Locale.ROOT).equals(other.value.toLowerCase(Locale.ROOT));
    }

    @Override
    public String toString() {
        return value;
    }
}
