package com.linkintersystems.myai.application.service;

import com.linkintersystems.myai.application.plugin.PluginRegistry;
import com.linkintersystems.myai.domain.service.LlmServiceTypeId;
import com.linkintersystems.myai.plugin.api.ExternalLlmServiceType;
import com.linkintersystems.myai.plugin.api.LlmServicePlugin;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class LlmServiceTypes {

    private final PluginRegistry plugins;

    public LlmServiceTypes(PluginRegistry plugins) {
        this.plugins = Objects.requireNonNull(plugins, "plugins");
    }

    List<ProvidedLlmServiceType> all() {
        return plugins.all().stream()
                .flatMap(plugin -> plugin.as(LlmServicePlugin.class).stream()
                        .flatMap(kind -> kind.llmServiceTypes().stream())
                        .map(type -> new ProvidedLlmServiceType(plugin, type)))
                .toList();
    }

    Optional<ProvidedLlmServiceType> find(LlmServiceTypeId id) {
        return all().stream().filter(type -> type.id().equals(id)).findFirst();
    }

    public boolean isExternal(LlmServiceTypeId id) {
        return find(Objects.requireNonNull(id, "id")).filter(type -> type.type() instanceof ExternalLlmServiceType).isPresent();
    }
}
