package com.linkintersystems.myai.domain.profile;

import com.linkintersystems.myai.domain.routing.RoutingStrategyName;
import java.util.List;
import java.util.Objects;

public record RoutingStrategyReferences(RoutingStrategyName strategy, List<RoutingTarget> targets) {

    public RoutingStrategyReferences {
        Objects.requireNonNull(strategy, "strategy");
        targets = List.copyOf(Objects.requireNonNull(targets, "targets"));
    }
}
