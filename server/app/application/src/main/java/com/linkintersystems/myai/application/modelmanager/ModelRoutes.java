package com.linkintersystems.myai.application.modelmanager;

import com.linkintersystems.myai.application.router.RoutingStrategyTypes;
import com.linkintersystems.myai.domain.service.LlmService;
import com.linkintersystems.myai.plugin.api.ModelReference;
import com.linkintersystems.myai.port.out.router.RouterSettingsRepositoryPort;
import java.util.List;
import java.util.Objects;

final class ModelRoutes {

    private final RouterSettingsRepositoryPort routerSettings;
    private final RoutingStrategyTypes strategyTypes;

    ModelRoutes(RouterSettingsRepositoryPort routerSettings, RoutingStrategyTypes strategyTypes) {
        this.routerSettings = Objects.requireNonNull(routerSettings, "routerSettings");
        this.strategyTypes = Objects.requireNonNull(strategyTypes, "strategyTypes");
    }

    List<String> using(LlmService service, String model) {
        ModelReference reference = new ModelReference(service.urlSegment(), model);
        return routerSettings.load().strategies().stream()
                .filter(strategy -> strategyTypes.referencedModels(strategy).contains(reference))
                .map(strategy -> strategy.name().value())
                .toList();
    }
}
