package com.linkintersystems.myai.domain.routing;

import java.util.Map;
import java.util.Objects;

public record RoutingStrategyConfig(RoutingStrategyId id, RoutingStrategyName name, RoutingStrategyTypeId type,
        Map<String, String> settings) {

    public RoutingStrategyConfig {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(type, "type");
        settings = Map.copyOf(Objects.requireNonNull(settings, "settings"));
    }

    public RoutingStrategyConfig configured(RoutingStrategyName name, Map<String, String> settings) {
        return new RoutingStrategyConfig(id, name, type, settings);
    }
}
