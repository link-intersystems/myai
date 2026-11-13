package com.linkintersystems.myai.port.in.router;

import com.linkintersystems.myai.domain.routing.RoutingStrategyTypeId;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public record RoutingStrategiesView(List<RoutingStrategyView> strategies, Optional<RoutingStrategyTypeId> unavailableActive) {

    public RoutingStrategiesView {
        strategies = List.copyOf(Objects.requireNonNull(strategies, "strategies"));
        Objects.requireNonNull(unavailableActive, "unavailableActive");
    }
}
