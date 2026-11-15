package com.linkintersystems.myai.domain.plugin;

import java.util.Objects;
import java.util.regex.Pattern;

public record PluginId(String value) {

    private static final Pattern FORMAT = Pattern.compile("[a-z0-9]+(-[a-z0-9]+)*");

    public PluginId {
        Objects.requireNonNull(value, "value");
        if (!FORMAT.matcher(value).matches()) {
            throw new IllegalArgumentException("Invalid plugin id: " + value);
        }
    }

    @Override
    public String toString() {
        return value;
    }
}
