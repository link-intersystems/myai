package com.linkintersystems.myai.port.out.plugin;

import com.linkintersystems.myai.plugin.api.MyaiPlugin;
import java.util.HashSet;
import java.util.Set;

public class PluginClassLoadingPortMock implements PluginClassLoadingPort {

    private final Set<PluginArchive> failing = new HashSet<>();

    @Override
    public LoadedPlugin load(PluginArchive archive) {
        if (failing.contains(archive)) {
            throw new PluginLoadingException("Cannot load " + archive.file());
        }
        return new LoadedPlugin(archive.descriptor(), new MyaiPlugin() {
        }, new PluginResourcesMock());
    }

    public void failOn(PluginArchive archive) {
        failing.add(archive);
    }
}
