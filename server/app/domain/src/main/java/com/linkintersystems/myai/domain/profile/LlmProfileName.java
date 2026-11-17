package com.linkintersystems.myai.domain.profile;

import java.util.Locale;
import java.util.Objects;

public record LlmProfileName(String value) {

    private static final int MAX_LENGTH = 64;

    public LlmProfileName {
        Objects.requireNonNull(value, "value");
        value = value.strip();
        if (value.isEmpty() || value.length() > MAX_LENGTH) {
            throw new IllegalArgumentException("An LLM profile name must have 1 to " + MAX_LENGTH + " characters");
        }
    }

    public boolean sameAs(LlmProfileName other) {
        return value.toLowerCase(Locale.ROOT).equals(other.value.toLowerCase(Locale.ROOT));
    }

    @Override
    public String toString() {
        return value;
    }
}
