package com.linkintersystems.myai.domain.routing;

import java.util.Objects;
import java.util.regex.Pattern;

public record RoutingStrategyTypeId(String value) {

    private static final Pattern FORMAT = Pattern.compile("[a-z0-9]+(-[a-z0-9]+)*");

    public RoutingStrategyTypeId {
        Objects.requireNonNull(value, "value");
        if (!FORMAT.matcher(value).matches()) {
            throw new IllegalArgumentException("Invalid routing strategy type id: " + value);
        }
    }

    @Override
    public String toString() {
        return value;
    }
}
