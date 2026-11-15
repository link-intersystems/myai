package com.linkintersystems.myai.domain.routing;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public record RouterSettings(Optional<RoutingStrategyId> activeStrategy, List<RoutingStrategyConfig> strategies) {

    public static final RouterSettings NONE = new RouterSettings(Optional.empty(), List.of());

    public RouterSettings {
        Objects.requireNonNull(activeStrategy, "activeStrategy");
        strategies = List.copyOf(Objects.requireNonNull(strategies, "strategies"));
        if (strategies.stream().map(RoutingStrategyConfig::id).distinct().count() != strategies.size()) {
            throw new IllegalArgumentException("Routing strategy ids must be unique");
        }
        List<RoutingStrategyConfig> configured = strategies;
        if (activeStrategy.filter(active -> configured.stream().noneMatch(strategy -> strategy.id().equals(active))).isPresent()) {
            throw new IllegalArgumentException("The active routing strategy " + activeStrategy.get() + " does not exist");
        }
    }

    public Optional<RoutingStrategyConfig> find(RoutingStrategyId id) {
        return strategies.stream().filter(strategy -> strategy.id().equals(id)).findFirst();
    }

    public Optional<RoutingStrategyConfig> active() {
        return activeStrategy.flatMap(this::find);
    }

    public boolean isActive(RoutingStrategyId id) {
        return activeStrategy.filter(id::equals).isPresent();
    }

    public RouterSettings activated(RoutingStrategyId id) {
        return new RouterSettings(Optional.of(Objects.requireNonNull(id, "id")), strategies);
    }

    public RouterSettings deactivated() {
        return new RouterSettings(Optional.empty(), strategies);
    }

    public RouterSettings with(RoutingStrategyConfig strategy) {
        Objects.requireNonNull(strategy, "strategy");
        List<RoutingStrategyConfig> changed = new ArrayList<>(strategies);
        changed.replaceAll(existing -> existing.id().equals(strategy.id()) ? strategy : existing);
        if (find(strategy.id()).isEmpty()) {
            changed.add(strategy);
        }
        return new RouterSettings(activeStrategy, changed);
    }

    public RouterSettings without(RoutingStrategyId id) {
        Objects.requireNonNull(id, "id");
        List<RoutingStrategyConfig> remaining = strategies.stream().filter(strategy -> !strategy.id().equals(id)).toList();
        return new RouterSettings(activeStrategy.filter(active -> !active.equals(id)), remaining);
    }
}
