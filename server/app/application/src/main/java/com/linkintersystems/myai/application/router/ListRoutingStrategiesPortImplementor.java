package com.linkintersystems.myai.application.router;

import com.linkintersystems.myai.domain.routing.RouterSettings;
import com.linkintersystems.myai.domain.routing.RoutingStrategyConfig;
import com.linkintersystems.myai.port.in.router.ListRoutingStrategiesPort;
import com.linkintersystems.myai.port.in.router.RoutingStrategiesView;
import com.linkintersystems.myai.port.in.router.RoutingStrategyTypeView;
import com.linkintersystems.myai.port.in.router.RoutingStrategyView;
import com.linkintersystems.myai.port.out.router.RouterSettingsRepositoryPort;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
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
        List<RoutingStrategyView> strategies = router.strategies().stream()
                .map(strategy -> view(router, strategy))
                .sorted(Comparator.comparing(strategy -> strategy.name().value().toLowerCase(Locale.ROOT)))
                .toList();
        return new RoutingStrategiesView(strategies, availableTypes());
    }

    private RoutingStrategyView view(RouterSettings router, RoutingStrategyConfig strategy) {
        return new RoutingStrategyView(strategy.id(), strategy.name(), strategy.type(),
                types.find(strategy.type()).map(type -> type.type().displayName()), router.isActive(strategy.id()));
    }

    private List<RoutingStrategyTypeView> availableTypes() {
        return types.all().stream()
                .map(type -> new RoutingStrategyTypeView(type.id(), type.type().displayName()))
                .sorted(Comparator.comparing(RoutingStrategyTypeView::displayName))
                .toList();
    }
}
