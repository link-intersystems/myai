package com.linkintersystems.myai.port.in.profile;

import com.linkintersystems.myai.domain.profile.LlmProfileName;
import com.linkintersystems.myai.domain.routing.RoutingStrategyId;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

public record LlmProfileDraft(LlmProfileName name, Set<LlmServiceId> services, Optional<RoutingStrategyId> routingStrategy) {

    public LlmProfileDraft {
        Objects.requireNonNull(name, "name");
        services = Set.copyOf(Objects.requireNonNull(services, "services"));
        Objects.requireNonNull(routingStrategy, "routingStrategy");
    }
}
