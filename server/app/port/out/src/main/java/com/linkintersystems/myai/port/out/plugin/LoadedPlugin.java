package com.linkintersystems.myai.port.out.plugin;

import com.linkintersystems.myai.domain.plugin.PluginDescriptor;
import com.linkintersystems.myai.plugin.api.MyaiPlugin;
import java.util.Objects;
import java.util.Optional;

public record LoadedPlugin(PluginDescriptor descriptor, MyaiPlugin plugin, PluginResources resources) {

    public LoadedPlugin {
        Objects.requireNonNull(descriptor, "descriptor");
        Objects.requireNonNull(plugin, "plugin");
        Objects.requireNonNull(resources, "resources");
    }

    public <K extends MyaiPlugin> Optional<K> as(Class<K> kind) {
        Objects.requireNonNull(kind, "kind");
        return Optional.of(plugin).filter(kind::isInstance).map(kind::cast);
    }
}
