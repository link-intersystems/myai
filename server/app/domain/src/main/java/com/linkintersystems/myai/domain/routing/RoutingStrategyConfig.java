package com.linkintersystems.myai.domain.routing;

import java.util.Map;
import java.util.Objects;

public record RoutingStrategyConfig(RoutingStrategyId id, RoutingStrategyName name, RoutingStrategyTypeId type,
        Map<String, String> settings, RouterApiMode apiMode, EffortOverride effort) {

    public RoutingStrategyConfig {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(type, "type");
        settings = Map.copyOf(Objects.requireNonNull(settings, "settings"));
        Objects.requireNonNull(apiMode, "apiMode");
        Objects.requireNonNull(effort, "effort");
    }

    public RoutingStrategyConfig(RoutingStrategyId id, RoutingStrategyName name, RoutingStrategyTypeId type,
            Map<String, String> settings, RouterApiMode apiMode) {
        this(id, name, type, settings, apiMode, EffortOverride.NONE);
    }

    public RoutingStrategyConfig(RoutingStrategyId id, RoutingStrategyName name, RoutingStrategyTypeId type,
            Map<String, String> settings) {
        this(id, name, type, settings, RouterApiMode.OPENAI);
    }

    public RoutingStrategyConfig configured(RoutingStrategyName name, Map<String, String> settings) {
        return new RoutingStrategyConfig(id, name, type, settings, apiMode, effort);
    }

    public RoutingStrategyConfig answeringIn(RouterApiMode mode) {
        return new RoutingStrategyConfig(id, name, type, settings, mode, effort);
    }

    public RoutingStrategyConfig overridingEffort(EffortOverride effort) {
        return new RoutingStrategyConfig(id, name, type, settings, apiMode, effort);
    }
}
