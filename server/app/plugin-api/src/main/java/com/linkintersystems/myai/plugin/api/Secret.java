package com.linkintersystems.myai.plugin.api;

import java.util.Objects;

public final class Secret {

    public static final Secret REDACTED = new Secret();

    private final String value;

    public Secret(String value) {
        Objects.requireNonNull(value, "value");
        if (value.isBlank()) {
            throw new IllegalArgumentException("A secret must not be blank");
        }
        this.value = value;
    }

    private Secret() {
        this.value = null;
    }

    public boolean isRedacted() {
        return value == null;
    }

    public String reveal() {
        if (isRedacted()) {
            throw new IllegalStateException("Secrets are not revealed while rendering a page");
        }
        return value;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Secret secret && Objects.equals(value, secret.value);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(value);
    }

    @Override
    public String toString() {
        return "Secret[****]";
    }
}
