package com.linkintersystems.myai.application.router;

import com.linkintersystems.myai.application.plugin.PluginRegistry;
import com.linkintersystems.myai.domain.routing.RoutingStrategyTypeId;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class RoutingStrategyTypes {

    private final PluginRegistry plugins;

    public RoutingStrategyTypes(PluginRegistry plugins) {
        this.plugins = Objects.requireNonNull(plugins, "plugins");
    }

    List<ProvidedRoutingStrategyType> all() {
        return plugins.all().stream()
                .flatMap(plugin -> plugin.plugin().routingStrategyTypes().stream()
                        .map(type -> new ProvidedRoutingStrategyType(plugin, type)))
                .toList();
    }

    Optional<ProvidedRoutingStrategyType> find(RoutingStrategyTypeId id) {
        return all().stream().filter(type -> type.id().equals(id)).findFirst();
    }

    ProvidedRoutingStrategyType require(RoutingStrategyTypeId id) {
        return find(Objects.requireNonNull(id, "id"))
                .orElseThrow(() -> new IllegalArgumentException("No plugin provides the routing strategy type " + id));
    }
}
