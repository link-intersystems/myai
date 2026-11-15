package com.linkintersystems.myai.application.router;

import com.linkintersystems.myai.domain.routing.RoutingStrategyTypeId;
import com.linkintersystems.myai.plugin.api.RoutingStrategyType;
import com.linkintersystems.myai.port.out.plugin.LoadedPlugin;
import java.util.Objects;

record ProvidedRoutingStrategyType(LoadedPlugin plugin, RoutingStrategyType type) {

    ProvidedRoutingStrategyType {
        Objects.requireNonNull(plugin, "plugin");
        Objects.requireNonNull(type, "type");
    }

    RoutingStrategyTypeId id() {
        return new RoutingStrategyTypeId(type.id().value());
    }
}
