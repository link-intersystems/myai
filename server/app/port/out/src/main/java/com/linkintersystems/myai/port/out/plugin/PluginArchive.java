package com.linkintersystems.myai.port.out.plugin;

import com.linkintersystems.myai.domain.plugin.PluginDescriptor;
import java.nio.file.Path;
import java.util.Objects;

public record PluginArchive(PluginDescriptor descriptor, Path file) {

    public PluginArchive {
        Objects.requireNonNull(descriptor, "descriptor");
        Objects.requireNonNull(file, "file");
    }
}
