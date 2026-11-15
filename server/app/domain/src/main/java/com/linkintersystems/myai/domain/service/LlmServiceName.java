package com.linkintersystems.myai.domain.service;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

public record LlmServiceName(String value) {

    private static final int MAX_LENGTH = 64;
    private static final int MAX_HOST_NAME_LENGTH = 63;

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

    public Optional<LlmServiceHostName> hostName() {
        String label = hostNameCharacters();
        return label.isEmpty() ? Optional.empty() : Optional.of(new LlmServiceHostName(label));
    }

    private String hostNameCharacters() {
        String dashed = value.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-");
        String shortened = withoutOuterDashes(dashed);
        return withoutOuterDashes(shortened.substring(0, Math.min(shortened.length(), MAX_HOST_NAME_LENGTH)));
    }

    private String withoutOuterDashes(String label) {
        return label.replaceAll("^-+|-+$", "");
    }

    @Override
    public String toString() {
        return value;
    }
}
