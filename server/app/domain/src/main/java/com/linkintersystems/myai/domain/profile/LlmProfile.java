package com.linkintersystems.myai.domain.profile;

import com.linkintersystems.myai.domain.routing.RoutingStrategyId;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import java.util.HashSet;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

public record LlmProfile(LlmProfileId id, LlmProfileName name, Set<LlmServiceId> services,
        Optional<RoutingStrategyId> routingStrategy) {

    public LlmProfile {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(name, "name");
        services = Set.copyOf(Objects.requireNonNull(services, "services"));
        Objects.requireNonNull(routingStrategy, "routingStrategy");
    }

    public boolean contains(LlmServiceId service) {
        return services.contains(Objects.requireNonNull(service, "service"));
    }

    public LlmProfile configured(LlmProfileName name, Set<LlmServiceId> services, Optional<RoutingStrategyId> routingStrategy) {
        return new LlmProfile(id, name, services, routingStrategy);
    }

    public LlmProfile withoutService(LlmServiceId service) {
        Set<LlmServiceId> remaining = new HashSet<>(services);
        remaining.remove(Objects.requireNonNull(service, "service"));
        return new LlmProfile(id, name, remaining, routingStrategy);
    }

    public LlmProfile withoutStrategy(RoutingStrategyId strategy) {
        Objects.requireNonNull(strategy, "strategy");
        return new LlmProfile(id, name, services, routingStrategy.filter(own -> !own.equals(strategy)));
    }
}
