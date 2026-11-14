package com.linkintersystems.myai.port.in.router;

import com.linkintersystems.myai.domain.routing.RoutingStrategyName;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public record RoutingStrategyChanges(RoutingStrategyName name, Map<String, List<String>> pluginFields) {

    public RoutingStrategyChanges {
        Objects.requireNonNull(name, "name");
        pluginFields = Map.copyOf(Objects.requireNonNull(pluginFields, "pluginFields"));
    }
}
