package com.linkintersystems.myai.port.out.plugin;

import java.nio.file.Path;
import java.util.Objects;

public record UnreadablePluginArchive(Path file, String reason) {

    public UnreadablePluginArchive {
        Objects.requireNonNull(file, "file");
        Objects.requireNonNull(reason, "reason");
    }
}
