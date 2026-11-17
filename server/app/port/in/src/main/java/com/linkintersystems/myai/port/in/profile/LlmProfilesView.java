package com.linkintersystems.myai.port.in.profile;

import java.util.List;
import java.util.Objects;

public record LlmProfilesView(boolean enabled, List<LlmProfileView> profiles, List<LlmProfileServiceOption> services,
        List<LlmProfileStrategyOption> strategies) {

    public LlmProfilesView {
        profiles = List.copyOf(Objects.requireNonNull(profiles, "profiles"));
        services = List.copyOf(Objects.requireNonNull(services, "services"));
        strategies = List.copyOf(Objects.requireNonNull(strategies, "strategies"));
    }
}
