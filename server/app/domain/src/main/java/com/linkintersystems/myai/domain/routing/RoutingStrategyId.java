package com.linkintersystems.myai.domain.routing;

import java.util.Objects;
import java.util.regex.Pattern;

public record RoutingStrategyId(String value) {

    private static final Pattern FORMAT = Pattern.compile("[a-z0-9]+(-[a-z0-9]+)*");

    public RoutingStrategyId {
        Objects.requireNonNull(value, "value");
        if (!FORMAT.matcher(value).matches()) {
            throw new IllegalArgumentException("Invalid routing strategy id: " + value);
        }
    }

    @Override
    public String toString() {
        return value;
    }
}
