package com.linkintersystems.myai.adapter.pluginloader;

import com.linkintersystems.myai.port.out.plugin.BundledPluginsPort;
import com.linkintersystems.myai.port.out.plugin.PluginArchiveListing;
import java.nio.file.Path;
import java.util.Objects;

public final class BundledPluginsPortImplementor implements BundledPluginsPort {

    private final Path directory;

    public BundledPluginsPortImplementor(Path directory) {
        this.directory = Objects.requireNonNull(directory, "directory");
    }

    @Override
    public PluginArchiveListing bundledPlugins() {
        return new JarDirectory(directory, new PluginArchiveReader()).list();
    }
}
