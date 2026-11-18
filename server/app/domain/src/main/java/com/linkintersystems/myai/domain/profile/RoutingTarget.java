package com.linkintersystems.myai.domain.profile;

import com.linkintersystems.myai.domain.service.LlmService;
import java.util.List;
import java.util.Objects;

public record RoutingTarget(List<LlmService> services) {

    public RoutingTarget {
        services = List.copyOf(Objects.requireNonNull(services, "services"));
    }

    boolean reachesAnyOf(LlmProfile profile) {
        return services.stream().anyMatch(service -> profile.contains(service.id()));
    }
}
