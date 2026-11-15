package com.linkintersystems.myai.plugin.api;

import java.util.Objects;
import java.util.regex.Pattern;

public record TypeId(String value) {

    private static final Pattern FORMAT = Pattern.compile("[a-z0-9]+(-[a-z0-9]+)*");

    public TypeId {
        Objects.requireNonNull(value, "value");
        if (!FORMAT.matcher(value).matches()) {
            throw new IllegalArgumentException("Invalid type id: " + value);
        }
    }

    @Override
    public String toString() {
        return value;
    }
}
