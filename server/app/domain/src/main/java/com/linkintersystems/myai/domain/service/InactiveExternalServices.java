package com.linkintersystems.myai.domain.service;

import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

public record InactiveExternalServices(Set<LlmServiceId> services) {

    public static final InactiveExternalServices NONE = new InactiveExternalServices(Set.of());

    public InactiveExternalServices {
        services = Set.copyOf(Objects.requireNonNull(services, "services"));
    }

    public boolean isActive(LlmServiceId service) {
        return !services.contains(Objects.requireNonNull(service, "service"));
    }

    public InactiveExternalServices deactivated(LlmServiceId service) {
        Set<LlmServiceId> inactive = new HashSet<>(services);
        inactive.add(Objects.requireNonNull(service, "service"));
        return new InactiveExternalServices(inactive);
    }

    public InactiveExternalServices activated(LlmServiceId service) {
        Set<LlmServiceId> inactive = new HashSet<>(services);
        inactive.remove(Objects.requireNonNull(service, "service"));
        return new InactiveExternalServices(inactive);
    }
}
