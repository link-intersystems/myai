package com.linkintersystems.myai.port.out.plugin;

import java.util.ArrayList;
import java.util.List;

public class BundledPluginsPortMock implements BundledPluginsPort {

    private final List<PluginArchive> archives = new ArrayList<>();

    @Override
    public PluginArchiveListing bundledPlugins() {
        return new PluginArchiveListing(archives, List.of());
    }

    public void put(PluginArchive archive) {
        archives.add(archive);
    }
}
