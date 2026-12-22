package com.linkintersystems.myai.domain.plugin;

import java.util.Arrays;
import java.util.Objects;
import java.util.regex.Pattern;

public final class PluginVersion implements Comparable<PluginVersion> {

    private static final String SNAPSHOT = "-SNAPSHOT";
    private static final Pattern FORMAT = Pattern.compile("\\d+(\\.\\d+)*(" + SNAPSHOT + ")?");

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

    private boolean isSnapshot() {
        return text.endsWith(SNAPSHOT);
    }

    @Override
    public int compareTo(PluginVersion other) {
        int bySegments = Arrays.compare(segments(), other.segments());
        return bySegments != 0 ? bySegments : Boolean.compare(other.isSnapshot(), isSnapshot());
    }

    private int[] segments() {
        String release = isSnapshot() ? text.substring(0, text.length() - SNAPSHOT.length()) : text;
        return Arrays.stream(release.split("\\.")).mapToInt(Integer::parseInt).toArray();
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof PluginVersion version && compareTo(version) == 0;
    }

    @Override
    public int hashCode() {
        return Objects.hash(Arrays.hashCode(segments()), isSnapshot());
    }

    @Override
    public String toString() {
        return text;
    }
}
