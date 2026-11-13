package com.linkintersystems.myai.application.router;

import com.linkintersystems.myai.domain.routing.RouterSettings;
import com.linkintersystems.myai.port.in.router.ListRoutingStrategiesPort;
import com.linkintersystems.myai.port.in.router.RoutingStrategiesView;
import com.linkintersystems.myai.port.in.router.RoutingStrategyView;
import com.linkintersystems.myai.port.out.router.RouterSettingsRepositoryPort;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

public final class ListRoutingStrategiesPortImplementor implements ListRoutingStrategiesPort {

    private final RoutingStrategyTypes types;
    private final RouterSettingsRepositoryPort settings;

    public ListRoutingStrategiesPortImplementor(RoutingStrategyTypes types, RouterSettingsRepositoryPort settings) {
        this.types = Objects.requireNonNull(types, "types");
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    @Override
    public RoutingStrategiesView strategies() {
        RouterSettings router = settings.load();
        List<RoutingStrategyView> strategies = types.all().stream()
                .map(type -> new RoutingStrategyView(type.id(), type.type().displayName(),
                        router.activeStrategy().filter(type.id()::equals).isPresent()))
                .sorted(Comparator.comparing(RoutingStrategyView::displayName))
                .toList();
        return new RoutingStrategiesView(strategies, router.activeStrategy().filter(active -> types.find(active).isEmpty()));
    }
}
