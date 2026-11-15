package com.linkintersystems.myai.application.router;

import com.linkintersystems.myai.domain.routing.RoutingStrategyId;
import com.linkintersystems.myai.port.in.router.RemoveRoutingStrategyPort;
import com.linkintersystems.myai.port.out.router.RouterSettingsRepositoryPort;
import java.util.Objects;

public final class RemoveRoutingStrategyPortImplementor implements RemoveRoutingStrategyPort {

    private final RouterSettingsRepositoryPort settings;

    public RemoveRoutingStrategyPortImplementor(RouterSettingsRepositoryPort settings) {
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    @Override
    public synchronized void remove(RoutingStrategyId strategy) {
        new ConfiguredStrategies(settings).require(strategy);
        settings.save(settings.load().without(strategy));
    }
}
