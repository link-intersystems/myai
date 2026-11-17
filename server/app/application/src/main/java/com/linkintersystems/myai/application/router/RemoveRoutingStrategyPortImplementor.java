package com.linkintersystems.myai.application.router;

import com.linkintersystems.myai.domain.routing.RoutingStrategyId;
import com.linkintersystems.myai.port.in.router.RemoveRoutingStrategyPort;
import com.linkintersystems.myai.port.out.profile.LlmProfileRepositoryPort;
import com.linkintersystems.myai.port.out.router.RouterSettingsRepositoryPort;
import java.util.Objects;

public final class RemoveRoutingStrategyPortImplementor implements RemoveRoutingStrategyPort {

    private final RouterSettingsRepositoryPort settings;
    private final LlmProfileRepositoryPort profiles;

    public RemoveRoutingStrategyPortImplementor(RouterSettingsRepositoryPort settings, LlmProfileRepositoryPort profiles) {
        this.settings = Objects.requireNonNull(settings, "settings");
        this.profiles = Objects.requireNonNull(profiles, "profiles");
    }

    @Override
    public synchronized void remove(RoutingStrategyId strategy) {
        new ConfiguredStrategies(settings).require(strategy);
        settings.save(settings.load().without(strategy));
        profiles.save(profiles.load().withoutStrategy(strategy));
    }
}
