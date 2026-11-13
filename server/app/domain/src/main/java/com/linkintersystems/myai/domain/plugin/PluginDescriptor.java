package com.linkintersystems.myai.domain.plugin;

import java.util.Objects;

public record PluginDescriptor(PluginId id, PluginVersion version, PluginApiVersion apiVersion) {

    public PluginDescriptor {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(version, "version");
        Objects.requireNonNull(apiVersion, "apiVersion");
    }
}
