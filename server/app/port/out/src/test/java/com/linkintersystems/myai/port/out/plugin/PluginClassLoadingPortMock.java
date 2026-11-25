package com.linkintersystems.myai.port.out.plugin;

import com.linkintersystems.myai.plugin.api.LlmServicePlugin;
import com.linkintersystems.myai.plugin.api.MyaiPlugin;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class PluginClassLoadingPortMock implements PluginClassLoadingPort {

    private final Set<PluginArchive> failing = new HashSet<>();
    private final Map<PluginArchive, MyaiPlugin> provided = new HashMap<>();

    @Override
    public LoadedPlugin load(PluginArchive archive) {
        if (failing.contains(archive)) {
            throw new PluginLoadingException("Cannot load " + archive.file());
        }
        MyaiPlugin plugin = provided.getOrDefault(archive, (LlmServicePlugin) List::of);
        return new LoadedPlugin(archive.descriptor(), plugin, new PluginResourcesMock());
    }

    public void failOn(PluginArchive archive) {
        failing.add(archive);
    }

    public void provide(PluginArchive archive, MyaiPlugin plugin) {
        provided.put(archive, plugin);
    }
}
