package com.linkintersystems.myai.port.out.plugin;

import java.util.List;
import java.util.Objects;

public record PluginArchiveListing(List<PluginArchive> archives, List<UnreadablePluginArchive> unreadable) {

    public PluginArchiveListing {
        archives = List.copyOf(Objects.requireNonNull(archives, "archives"));
        unreadable = List.copyOf(Objects.requireNonNull(unreadable, "unreadable"));
    }
}
