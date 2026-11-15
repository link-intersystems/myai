package com.linkintersystems.myai.application.service;

import com.linkintersystems.myai.domain.service.LlmService;
import com.linkintersystems.myai.domain.service.WebInterfaceName;
import com.linkintersystems.myai.plugin.api.LlmServiceConfig;
import com.linkintersystems.myai.plugin.api.LlmServiceType;
import com.linkintersystems.myai.plugin.api.WebInterfaceDefinition;
import com.linkintersystems.myai.plugin.api.WebInterfaces;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

final class WebInterfaceDefinitions {

    private final LlmServiceType type;
    private final LlmServiceConfig config;

    WebInterfaceDefinitions(LlmServiceType type, LlmServiceConfig config) {
        this.type = Objects.requireNonNull(type, "type");
        this.config = Objects.requireNonNull(config, "config");
    }

    List<WebInterfaceDefinition> all() {
        if (!(type instanceof WebInterfaces web)) {
            return List.of();
        }
        Set<String> seen = new HashSet<>();
        return web.webInterfaces(config).stream().filter(definition -> hasValidName(definition) && seen.add(definition.name()))
                .toList();
    }

    List<WebInterfaceDefinition> exportedBy(LlmService service) {
        Objects.requireNonNull(service, "service");
        return all().stream().filter(definition -> isExported(definition, service)).toList();
    }

    Optional<WebInterfaceDefinition> exportedBy(LlmService service, String name) {
        Objects.requireNonNull(name, "name");
        return exportedBy(service).stream().filter(definition -> definition.name().equals(name)).findFirst();
    }

    boolean isExported(WebInterfaceDefinition definition, LlmService service) {
        return service.webInterfaces().exports(new WebInterfaceName(definition.name()), definition.exportedByDefault());
    }

    private boolean hasValidName(WebInterfaceDefinition definition) {
        try {
            new WebInterfaceName(definition.name());
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }
}
