package com.linkintersystems.myai.application.plugin;

import com.linkintersystems.myai.domain.plugin.PluginId;
import com.linkintersystems.myai.port.out.plugin.LoadedPlugin;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class PluginRegistry {

    private volatile List<LoadedPlugin> plugins = List.of();

    public void register(List<LoadedPlugin> plugins) {
        this.plugins = List.copyOf(Objects.requireNonNull(plugins, "plugins"));
    }

    public List<LoadedPlugin> all() {
        return plugins;
    }

    public Optional<LoadedPlugin> find(PluginId id) {
        return plugins.stream().filter(plugin -> plugin.descriptor().id().equals(id)).findFirst();
    }
}
