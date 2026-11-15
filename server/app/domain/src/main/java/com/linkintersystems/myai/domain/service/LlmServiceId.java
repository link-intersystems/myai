package com.linkintersystems.myai.domain.service;

import java.util.Objects;
import java.util.regex.Pattern;

public record LlmServiceId(String value) {

    private static final Pattern FORMAT = Pattern.compile("[a-z0-9]+(-[a-z0-9]+)*");

    public LlmServiceId {
        Objects.requireNonNull(value, "value");
        if (!FORMAT.matcher(value).matches()) {
            throw new IllegalArgumentException("Invalid LLM service id: " + value);
        }
    }

    @Override
    public String toString() {
        return value;
    }
}
