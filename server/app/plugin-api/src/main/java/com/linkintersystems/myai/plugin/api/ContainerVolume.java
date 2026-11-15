package com.linkintersystems.myai.plugin.api;

import java.util.Objects;
import java.util.regex.Pattern;

public record ContainerVolume(String name, String target, boolean readOnly) {

    private static final Pattern NAME = Pattern.compile("[a-z0-9]+(-[a-z0-9]+)*");

    public ContainerVolume {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(target, "target");
        if (!NAME.matcher(name).matches()) {
            throw new IllegalArgumentException("Invalid volume name: " + name);
        }
        if (!target.startsWith("/")) {
            throw new IllegalArgumentException("A volume target must be an absolute path: " + target);
        }
    }
}
