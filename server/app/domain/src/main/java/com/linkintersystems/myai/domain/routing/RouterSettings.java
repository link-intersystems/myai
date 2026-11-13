package com.linkintersystems.myai.domain.routing;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public record RouterSettings(Optional<RoutingStrategyTypeId> activeStrategy,
        Map<RoutingStrategyTypeId, Map<String, String>> strategySettings) {

    public static final RouterSettings NONE = new RouterSettings(Optional.empty(), Map.of());

    public RouterSettings {
        Objects.requireNonNull(activeStrategy, "activeStrategy");
        strategySettings = Map.copyOf(Objects.requireNonNull(strategySettings, "strategySettings"));
    }

    public Optional<Map<String, String>> settingsOf(RoutingStrategyTypeId strategy) {
        return Optional.ofNullable(strategySettings.get(strategy));
    }

    public RouterSettings activated(RoutingStrategyTypeId strategy) {
        return new RouterSettings(Optional.of(Objects.requireNonNull(strategy, "strategy")), strategySettings);
    }

    public RouterSettings withSettings(RoutingStrategyTypeId strategy, Map<String, String> settings) {
        Map<RoutingStrategyTypeId, Map<String, String>> changed = new LinkedHashMap<>(strategySettings);
        changed.put(Objects.requireNonNull(strategy, "strategy"), Map.copyOf(settings));
        return new RouterSettings(activeStrategy, changed);
    }
}
