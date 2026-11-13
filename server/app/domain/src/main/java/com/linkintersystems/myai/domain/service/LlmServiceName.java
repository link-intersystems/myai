package com.linkintersystems.myai.domain.service;

import java.util.Locale;
import java.util.Objects;

public record LlmServiceName(String value) {

    private static final int MAX_LENGTH = 64;

    public LlmServiceName {
        Objects.requireNonNull(value, "value");
        value = value.strip();
        if (value.isEmpty() || value.length() > MAX_LENGTH) {
            throw new IllegalArgumentException("An LLM service name must have 1 to " + MAX_LENGTH + " characters");
        }
    }

    public boolean sameAs(LlmServiceName other) {
        return value.toLowerCase(Locale.ROOT).equals(other.value.toLowerCase(Locale.ROOT));
    }

    @Override
    public String toString() {
        return value;
    }
}
