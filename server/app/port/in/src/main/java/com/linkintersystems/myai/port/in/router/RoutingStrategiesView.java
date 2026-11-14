package com.linkintersystems.myai.port.in.router;

import java.util.List;
import java.util.Objects;

public record RoutingStrategiesView(List<RoutingStrategyView> strategies, List<RoutingStrategyTypeView> types) {

    public RoutingStrategiesView {
        strategies = List.copyOf(Objects.requireNonNull(strategies, "strategies"));
        types = List.copyOf(Objects.requireNonNull(types, "types"));
    }

    public boolean noneActive() {
        return strategies.stream().noneMatch(RoutingStrategyView::active);
    }
}
