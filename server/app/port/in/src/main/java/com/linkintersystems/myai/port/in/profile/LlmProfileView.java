package com.linkintersystems.myai.port.in.profile;

import com.linkintersystems.myai.domain.profile.LlmProfileId;
import com.linkintersystems.myai.domain.profile.LlmProfileName;
import com.linkintersystems.myai.domain.profile.LlmProfileWarning;
import com.linkintersystems.myai.domain.routing.RoutingStrategyId;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

public record LlmProfileView(LlmProfileId id, LlmProfileName name, List<LlmProfileServiceOption> services,
        Optional<LlmProfileStrategyOption> routingStrategy, boolean active, List<LlmProfileWarning> warnings) {

    public LlmProfileView {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(name, "name");
        services = List.copyOf(Objects.requireNonNull(services, "services"));
        Objects.requireNonNull(routingStrategy, "routingStrategy");
        warnings = List.copyOf(Objects.requireNonNull(warnings, "warnings"));
    }

    public boolean contains(LlmServiceId service) {
        return services.stream().anyMatch(member -> member.id().equals(service));
    }

    public boolean uses(RoutingStrategyId strategy) {
        return routingStrategy.filter(own -> own.id().equals(strategy)).isPresent();
    }

    public String serviceNames() {
        return services.stream().map(member -> member.name().value()).collect(Collectors.joining(", "));
    }

    public String warningText() {
        return warnings.stream().map(LlmProfileWarning::message).collect(Collectors.joining("; "));
    }
}
