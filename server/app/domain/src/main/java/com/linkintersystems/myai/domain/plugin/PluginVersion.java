package com.linkintersystems.myai.domain.plugin;

import java.util.Arrays;
import java.util.Objects;
import java.util.regex.Pattern;

public final class PluginVersion implements Comparable<PluginVersion> {

    private static final Pattern FORMAT = Pattern.compile("\\d+(\\.\\d+)*");

    private final String text;

    public PluginVersion(String text) {
        Objects.requireNonNull(text, "text");
        if (!FORMAT.matcher(text).matches()) {
            throw new IllegalArgumentException("Invalid plugin version: " + text);
        }
        this.text = text;
    }

    public boolean isNewerThan(PluginVersion other) {
        return compareTo(other) > 0;
    }

    @Override
    public int compareTo(PluginVersion other) {
        return Arrays.compare(segments(), other.segments());
    }

    private int[] segments() {
        return Arrays.stream(text.split("\\.")).mapToInt(Integer::parseInt).toArray();
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof PluginVersion version && compareTo(version) == 0;
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(segments());
    }

    @Override
    public String toString() {
        return text;
    }
}
