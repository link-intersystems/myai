package com.linkintersystems.myai.application.router;

import com.linkintersystems.myai.domain.routing.RouterSettings;
import com.linkintersystems.myai.domain.routing.RoutingStrategyTypeId;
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
    public synchronized void activate(RoutingStrategyTypeId strategy) {
        ProvidedRoutingStrategyType type = types.find(Objects.requireNonNull(strategy, "strategy"))
                .orElseThrow(() -> new IllegalArgumentException("No plugin provides the routing strategy " + strategy));
        RouterSettings router = settings.load();
        RouterSettings configured = router.settingsOf(strategy).isPresent() ? router
                : router.withSettings(strategy, type.type().defaultSettings().values());
        settings.save(configured.activated(strategy));
    }
}
