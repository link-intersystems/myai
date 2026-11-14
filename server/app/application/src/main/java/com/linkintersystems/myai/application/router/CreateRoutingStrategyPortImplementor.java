package com.linkintersystems.myai.application.router;

import com.linkintersystems.myai.domain.routing.RoutingStrategyConfig;
import com.linkintersystems.myai.domain.routing.RoutingStrategyId;
import com.linkintersystems.myai.domain.routing.RoutingStrategyName;
import com.linkintersystems.myai.domain.routing.RoutingStrategyTypeId;
import com.linkintersystems.myai.port.in.router.CreateRoutingStrategyPort;
import com.linkintersystems.myai.port.out.router.RouterSettingsRepositoryPort;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public final class CreateRoutingStrategyPortImplementor implements CreateRoutingStrategyPort {

    private final RoutingStrategyTypes types;
    private final RouterSettingsRepositoryPort settings;

    public CreateRoutingStrategyPortImplementor(RoutingStrategyTypes types, RouterSettingsRepositoryPort settings) {
        this.types = Objects.requireNonNull(types, "types");
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    @Override
    public synchronized RoutingStrategyId create(RoutingStrategyTypeId type, RoutingStrategyName name) {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(name, "name");
        ProvidedRoutingStrategyType provided = types.require(type);
        new ConfiguredStrategies(settings).requireUniqueName(name, Optional.empty());
        RoutingStrategyConfig strategy = new RoutingStrategyConfig(new RoutingStrategyId(UUID.randomUUID().toString()), name,
                type, provided.type().defaultSettings().values());
        settings.save(settings.load().with(strategy));
        return strategy.id();
    }
}
