package com.linkintersystems.myai.domain.containerfile;

import java.util.List;
import java.util.Objects;

public record ContainerPath(String value) {

    public static final ContainerPath ROOT = new ContainerPath("/");

    private static final String SEPARATOR = "/";

    public ContainerPath {
        Objects.requireNonNull(value, "value");
        if (!value.startsWith(SEPARATOR) || value.indexOf('\0') >= 0) {
            throw new IllegalArgumentException("Not an absolute container path: " + value);
        }
        value = SEPARATOR + String.join(SEPARATOR, new PathSegments(value).normalized());
    }

    public List<String> segments() {
        return new PathSegments(value).normalized();
    }

    public boolean isRoot() {
        return segments().isEmpty();
    }

    public String name() {
        return isRoot() ? SEPARATOR : segments().getLast();
    }

    public ContainerPath parent() {
        List<String> segments = segments();
        return isRoot() ? this : new ContainerPath(SEPARATOR + String.join(SEPARATOR, segments.subList(0, segments.size() - 1)));
    }

    public ContainerPath resolve(String relativeOrAbsolute) {
        Objects.requireNonNull(relativeOrAbsolute, "relativeOrAbsolute");
        return relativeOrAbsolute.startsWith(SEPARATOR) ? new ContainerPath(relativeOrAbsolute)
                : new ContainerPath(value + SEPARATOR + relativeOrAbsolute);
    }

    @Override
    public String toString() {
        return value;
    }
}
