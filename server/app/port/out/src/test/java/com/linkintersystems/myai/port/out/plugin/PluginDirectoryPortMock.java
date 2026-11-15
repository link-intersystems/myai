package com.linkintersystems.myai.port.out.plugin;

import java.util.ArrayList;
import java.util.List;

public class PluginDirectoryPortMock implements PluginDirectoryPort {

    private final List<PluginArchive> archives = new ArrayList<>();
    private final List<UnreadablePluginArchive> unreadable = new ArrayList<>();
    private final List<String> automaticUpdateEntries = new ArrayList<>();
    private boolean initialized;

    @Override
    public boolean isInitialized() {
        return initialized;
    }

    @Override
    public void markInitialized() {
        initialized = true;
    }

    @Override
    public PluginArchiveListing installedPlugins() {
        return new PluginArchiveListing(archives, unreadable);
    }

    @Override
    public List<String> automaticUpdateEntries() {
        return List.copyOf(automaticUpdateEntries);
    }

    @Override
    public void createAutomaticUpdateEntries(List<String> entries) {
        if (automaticUpdateEntries.isEmpty()) {
            automaticUpdateEntries.addAll(entries);
        }
    }

    @Override
    public void install(PluginArchive bundled) {
        archives.add(bundled);
    }

    @Override
    public void replace(PluginArchive installed, PluginArchive bundled) {
        if (!archives.remove(installed)) {
            throw new IllegalArgumentException("Not installed: " + installed);
        }
        archives.add(bundled);
    }

    public void put(PluginArchive archive) {
        archives.add(archive);
    }

    public void putUnreadable(UnreadablePluginArchive archive) {
        unreadable.add(archive);
    }

    public void putAutomaticUpdateEntry(String entry) {
        automaticUpdateEntries.add(entry);
    }

    public void initialize() {
        initialized = true;
    }

    public List<PluginArchive> archives() {
        return List.copyOf(archives);
    }
}
