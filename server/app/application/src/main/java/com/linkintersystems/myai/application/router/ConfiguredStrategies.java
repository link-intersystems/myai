package com.linkintersystems.myai.application.router;

import com.linkintersystems.myai.domain.routing.RoutingStrategyConfig;
import com.linkintersystems.myai.domain.routing.RoutingStrategyId;
import com.linkintersystems.myai.domain.routing.RoutingStrategyName;
import com.linkintersystems.myai.port.in.router.RoutingStrategyNameTakenException;
import com.linkintersystems.myai.port.in.router.RoutingStrategyNotFoundException;
import com.linkintersystems.myai.port.out.router.RouterSettingsRepositoryPort;
import java.util.Objects;
import java.util.Optional;

final class ConfiguredStrategies {

    private final RouterSettingsRepositoryPort settings;

    ConfiguredStrategies(RouterSettingsRepositoryPort settings) {
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    RoutingStrategyConfig require(RoutingStrategyId id) {
        Objects.requireNonNull(id, "id");
        return settings.load().find(id).orElseThrow(() -> new RoutingStrategyNotFoundException(id));
    }

    void requireUniqueName(RoutingStrategyName name, Optional<RoutingStrategyId> renamed) {
        boolean taken = settings.load().strategies().stream()
                .filter(strategy -> renamed.filter(strategy.id()::equals).isEmpty())
                .anyMatch(strategy -> strategy.name().sameAs(name));
        if (taken) {
            throw new RoutingStrategyNameTakenException(name);
        }
    }
}
