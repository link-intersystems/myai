package com.linkintersystems.myai.plugins.modelbased;

import com.linkintersystems.myai.plugin.api.InferenceRequest;
import com.linkintersystems.myai.plugin.api.RequestKind;
import com.linkintersystems.myai.plugin.api.RoutingDecision;
import com.linkintersystems.myai.plugin.api.RoutingStrategy;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

final class ModelRoutes implements RoutingStrategy {

    private final List<Map<String, String>> routes;
    private final String defaultService;
    private final String defaultModel;

    ModelRoutes(List<Map<String, String>> routes, String defaultService, String defaultModel) {
        this.routes = List.copyOf(Objects.requireNonNull(routes, "routes"));
        this.defaultService = Objects.requireNonNull(defaultService, "defaultService");
        this.defaultModel = Objects.requireNonNull(defaultModel, "defaultModel");
    }

    @Override
    public RoutingDecision decide(InferenceRequest request) {
        return switch (request.kind()) {
            case MODELS -> new RoutingDecision.ListModels(routes.stream().map(route -> route.get("name")).toList());
            case OTHER -> defaultService.isEmpty() ? noDefault(request)
                    : new RoutingDecision.ForwardUnchanged(defaultService, Optional.empty());
            case MESSAGES, CHAT_COMPLETIONS -> routeFor(request);
        };
    }

    private RoutingDecision routeFor(InferenceRequest request) {
        String requested = request.model().orElse("");
        return routes.stream().filter(route -> route.get("name").equals(requested)).findFirst()
                .map(route -> to(route.get("service"), route.get("model"), requested))
                .orElseGet(() -> defaultService.isEmpty() ? noDefault(request) : to(defaultService, defaultModel, requested));
    }

    private RoutingDecision to(String service, String model, String requested) {
        return new RoutingDecision.RouteTo(service, model.isEmpty() ? requested : model);
    }

    private RoutingDecision noDefault(InferenceRequest request) {
        return new RoutingDecision.Reject(request.kind() == RequestKind.OTHER ? 404 : 400,
                "No route for the model " + request.model().orElse("(none)") + " and no default route");
    }
}
