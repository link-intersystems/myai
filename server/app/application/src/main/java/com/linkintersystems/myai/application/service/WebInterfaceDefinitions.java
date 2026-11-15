package com.linkintersystems.myai.application.service;

import com.linkintersystems.myai.domain.service.LlmService;
import com.linkintersystems.myai.domain.service.WebInterfaceName;
import com.linkintersystems.myai.plugin.api.LlmServiceType;
import com.linkintersystems.myai.plugin.api.WebInterfaceDefinition;
import com.linkintersystems.myai.plugin.api.WebInterfaces;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

final class WebInterfaceDefinitions {

    private final LlmServiceType type;

    WebInterfaceDefinitions(LlmServiceType type) {
        this.type = Objects.requireNonNull(type, "type");
    }

    List<WebInterfaceDefinition> all() {
        return type instanceof WebInterfaces web ? List.copyOf(web.webInterfaces()) : List.of();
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
}
