package com.linkintersystems.myai.domain.profile;

import java.util.Objects;
import java.util.regex.Pattern;

public record LlmProfileId(String value) {

    private static final Pattern FORMAT = Pattern.compile("[a-z0-9]+(-[a-z0-9]+)*");

    public LlmProfileId {
        Objects.requireNonNull(value, "value");
        if (!FORMAT.matcher(value).matches()) {
            throw new IllegalArgumentException("Invalid LLM profile id: " + value);
        }
    }

    @Override
    public String toString() {
        return value;
    }
}
