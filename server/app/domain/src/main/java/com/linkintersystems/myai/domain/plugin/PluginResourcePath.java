package com.linkintersystems.myai.domain.plugin;

import java.util.Arrays;
import java.util.Objects;
import java.util.Set;

public record PluginResourcePath(String value) {

    private static final Set<String> FORBIDDEN_SEGMENTS = Set.of("", ".", "..");

    public PluginResourcePath {
        Objects.requireNonNull(value, "value");
        if (value.contains("\\") || Arrays.stream(value.split("/", -1)).anyMatch(FORBIDDEN_SEGMENTS::contains)) {
            throw new IllegalArgumentException("Invalid plugin resource path: " + value);
        }
    }

    public PluginResourcePath under(String directory) {
        return new PluginResourcePath(directory + "/" + value);
    }

    public String fileName() {
        return value.substring(value.lastIndexOf('/') + 1);
    }

    @Override
    public String toString() {
        return value;
    }
}
