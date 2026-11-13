package com.linkintersystems.myai.plugin.api;

import java.util.Objects;

public record HostMount(String hostPath, String target, boolean readOnly) {

    public HostMount {
        Objects.requireNonNull(hostPath, "hostPath");
        Objects.requireNonNull(target, "target");
        if (!hostPath.startsWith("/") || !target.startsWith("/") || hostPath.contains("..")) {
            throw new IllegalArgumentException("Host mounts need absolute paths: " + hostPath + " -> " + target);
        }
    }
}
