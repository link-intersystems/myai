package com.linkintersystems.myai.domain.service;

import java.util.Objects;
import java.util.regex.Pattern;

public record LlmServiceUrlName(String value) {

    private static final int MAX_LENGTH = 64;
    private static final Pattern FORMAT = Pattern.compile("[a-z0-9]+(-[a-z0-9]+)*");
    private static final Pattern UUID_FORMAT = Pattern.compile("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");

    public LlmServiceUrlName {
        Objects.requireNonNull(value, "value");
        if (value.length() > MAX_LENGTH || !FORMAT.matcher(value).matches()) {
            throw new IllegalArgumentException("A URL name must have 1 to " + MAX_LENGTH
                    + " lowercase letters, digits and single dashes between them");
        }
        if (UUID_FORMAT.matcher(value).matches()) {
            throw new IllegalArgumentException("A URL name must not look like the id of an LLM service");
        }
    }

    @Override
    public String toString() {
        return value;
    }
}
