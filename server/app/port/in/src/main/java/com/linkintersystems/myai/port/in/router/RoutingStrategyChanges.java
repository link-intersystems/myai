package com.linkintersystems.myai.port.in.router;

import com.linkintersystems.myai.domain.routing.EffortOverride;
import com.linkintersystems.myai.domain.routing.RouterApiMode;
import com.linkintersystems.myai.domain.routing.RoutingStrategyName;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public record RoutingStrategyChanges(RoutingStrategyName name, Optional<RouterApiMode> apiMode, Optional<EffortOverride> effort,
        Map<String, List<String>> pluginFields) {

    public RoutingStrategyChanges {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(apiMode, "apiMode");
        Objects.requireNonNull(effort, "effort");
        pluginFields = Map.copyOf(Objects.requireNonNull(pluginFields, "pluginFields"));
    }

    public RoutingStrategyChanges(RoutingStrategyName name, Optional<RouterApiMode> apiMode, Map<String, List<String>> pluginFields) {
        this(name, apiMode, Optional.empty(), pluginFields);
    }
}
