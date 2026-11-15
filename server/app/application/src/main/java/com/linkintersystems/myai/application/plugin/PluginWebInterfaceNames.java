package com.linkintersystems.myai.application.plugin;

import com.linkintersystems.myai.domain.service.WebInterfaceName;
import com.linkintersystems.myai.plugin.api.LlmServiceType;
import com.linkintersystems.myai.plugin.api.MyaiPlugin;
import com.linkintersystems.myai.plugin.api.WebInterfaceDefinition;
import com.linkintersystems.myai.plugin.api.WebInterfaces;
import java.util.HashSet;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

final class PluginWebInterfaceNames {

    private final MyaiPlugin plugin;

    PluginWebInterfaceNames(MyaiPlugin plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
    }

    Optional<String> problem() {
        return plugin.llmServiceTypes().stream().flatMap(type -> problemOf(type).stream()).findFirst();
    }

    private Optional<String> problemOf(LlmServiceType type) {
        if (!(type instanceof WebInterfaces web)) {
            return Optional.empty();
        }
        Set<String> seen = new HashSet<>();
        for (WebInterfaceDefinition definition : web.webInterfaces()) {
            try {
                new WebInterfaceName(definition.name());
            } catch (IllegalArgumentException e) {
                return Optional.of(type.displayName() + ": " + e.getMessage());
            }
            if (!seen.add(definition.name())) {
                return Optional.of(type.displayName() + " declares the web interface " + definition.name() + " twice");
            }
        }
        return Optional.empty();
    }
}
