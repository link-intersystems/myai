package com.linkintersystems.myai.port.in.plugin;

import com.linkintersystems.myai.domain.plugin.PluginDescriptor;
import java.util.List;
import java.util.Objects;

public record PluginLoadReport(List<PluginDescriptor> loaded, List<RejectedPlugin> rejected) {

    public PluginLoadReport {
        loaded = List.copyOf(Objects.requireNonNull(loaded, "loaded"));
        rejected = List.copyOf(Objects.requireNonNull(rejected, "rejected"));
    }
}
