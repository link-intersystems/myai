package com.linkintersystems.myai.port.out.plugin;

import java.util.List;

public interface PluginDirectoryPort {

    boolean isInitialized();

    void markInitialized();

    PluginArchiveListing installedPlugins();

    List<String> automaticUpdateEntries();

    void createAutomaticUpdateEntries(List<String> entries);

    void install(PluginArchive bundled);

    void replace(PluginArchive installed, PluginArchive bundled);
}
