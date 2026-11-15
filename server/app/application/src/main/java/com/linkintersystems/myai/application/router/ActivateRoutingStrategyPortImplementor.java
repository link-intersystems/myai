package com.linkintersystems.myai.application.router;

import com.linkintersystems.myai.domain.routing.RoutingStrategyConfig;
import com.linkintersystems.myai.domain.routing.RoutingStrategyId;
import com.linkintersystems.myai.port.in.router.ActivateRoutingStrategyPort;
import com.linkintersystems.myai.port.out.router.RouterSettingsRepositoryPort;
import java.util.Objects;

public final class ActivateRoutingStrategyPortImplementor implements ActivateRoutingStrategyPort {

    private final RoutingStrategyTypes types;
    private final RouterSettingsRepositoryPort settings;

    public ActivateRoutingStrategyPortImplementor(RoutingStrategyTypes types, RouterSettingsRepositoryPort settings) {
        this.types = Objects.requireNonNull(types, "types");
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    @Override
    public synchronized void activate(RoutingStrategyId strategy) {
        RoutingStrategyConfig config = new ConfiguredStrategies(settings).require(strategy);
        types.require(config.type());
        settings.save(settings.load().activated(strategy));
    }

    @Override
    public synchronized void deactivate() {
        settings.save(settings.load().deactivated());
    }
}
