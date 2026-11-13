package com.linkintersystems.myai.domain.plugin;

import java.util.Objects;
import java.util.regex.Pattern;

public record PluginApiVersion(String value) {

    private static final Pattern FORMAT = Pattern.compile("\\d+\\.\\d+");

    public PluginApiVersion {
        Objects.requireNonNull(value, "value");
        if (!FORMAT.matcher(value).matches()) {
            throw new IllegalArgumentException("Invalid plugin API version: " + value);
        }
    }

    public boolean isSatisfiedBy(PluginApiVersion provided) {
        return major() == provided.major() && minor() <= provided.minor();
    }

    private int major() {
        return Integer.parseInt(value.substring(0, value.indexOf('.')));
    }

    private int minor() {
        return Integer.parseInt(value.substring(value.indexOf('.') + 1));
    }

    @Override
    public String toString() {
        return value;
    }
}
