package com.linkintersystems.myai.application.plugin;

import com.linkintersystems.myai.domain.plugin.PluginId;
import com.linkintersystems.myai.domain.plugin.PluginResourcePath;
import com.linkintersystems.myai.port.in.plugin.PluginAsset;
import com.linkintersystems.myai.port.in.plugin.ReadPluginAssetPort;
import java.util.Objects;
import java.util.Optional;

public final class ReadPluginAssetPortImplementor implements ReadPluginAssetPort {

    private static final String ASSET_DIRECTORY = "static";

    private final PluginRegistry registry;

    public ReadPluginAssetPortImplementor(PluginRegistry registry) {
        this.registry = Objects.requireNonNull(registry, "registry");
    }

    @Override
    public Optional<PluginAsset> readAsset(PluginId plugin, PluginResourcePath path) {
        Objects.requireNonNull(plugin, "plugin");
        Objects.requireNonNull(path, "path");
        return registry.find(plugin)
                .flatMap(loaded -> loaded.resources().read(path.under(ASSET_DIRECTORY)))
                .map(content -> new PluginAsset(path, content));
    }
}
