package com.linkintersystems.myai.domain.containerfile;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

public record ContainerFileEntry(String name, ContainerFileKind kind, long size, Instant modified,
        Optional<String> linkTarget) {

    public ContainerFileEntry {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(modified, "modified");
        Objects.requireNonNull(linkTarget, "linkTarget");
        if (name.isEmpty() || name.contains("/")) {
            throw new IllegalArgumentException("Not a file name: " + name);
        }
    }

    public boolean isDirectory() {
        return kind == ContainerFileKind.DIRECTORY;
    }
}
