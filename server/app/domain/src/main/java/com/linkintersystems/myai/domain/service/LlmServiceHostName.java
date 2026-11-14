package com.linkintersystems.myai.domain.service;

import java.util.Objects;
import java.util.regex.Pattern;

public record LlmServiceHostName(String value) {

    private static final Pattern LABEL = Pattern.compile("[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?");

    public LlmServiceHostName {
        Objects.requireNonNull(value, "value");
        if (!LABEL.matcher(value).matches()) {
            throw new IllegalArgumentException("Invalid host name: " + value);
        }
    }

    @Override
    public String toString() {
        return value;
    }
}
