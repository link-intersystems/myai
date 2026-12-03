package com.linkintersystems.myai.plugins.modelbased;

import com.linkintersystems.myai.plugin.api.InferenceRequest;
import com.linkintersystems.myai.plugin.api.RequestKind;
import com.linkintersystems.myai.plugin.api.RoutingDecision;
import com.linkintersystems.myai.plugin.api.RoutingStrategy;
import com.linkintersystems.myai.plugins.routing.RouteEffort;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

final class ModelRoutes implements RoutingStrategy {

    private final List<Map<String, String>> routes;
    private final Map<String, String> defaultRoute;

    ModelRoutes(List<Map<String, String>> routes, Map<String, String> defaultRoute) {
        this.routes = List.copyOf(Objects.requireNonNull(routes, "routes"));
        this.defaultRoute = Map.copyOf(Objects.requireNonNull(defaultRoute, "defaultRoute"));
    }

    @Override
    public RoutingDecision decide(InferenceRequest request) {
        return switch (request.kind()) {
            case MODELS -> new RoutingDecision.ListModels(routes.stream().map(route -> route.get("name")).toList());
            case OTHER -> hasNoDefault() ? noDefault(request)
                    : new RoutingDecision.ForwardUnchanged(defaultService(), Optional.empty());
            case MESSAGES, CHAT_COMPLETIONS -> routeFor(request);
        };
    }

    private RoutingDecision routeFor(InferenceRequest request) {
        String requested = request.model().orElse("");
        return routes.stream().filter(route -> route.get("name").equals(requested)).findFirst()
                .map(route -> to(route, requested))
                .orElseGet(() -> hasNoDefault() ? noDefault(request) : to(defaultRoute, requested));
    }

    private boolean hasNoDefault() {
        return defaultService().isEmpty();
    }

    private String defaultService() {
        return defaultRoute.getOrDefault("service", "");
    }

    private RoutingDecision to(Map<String, String> route, String requested) {
        String model = route.getOrDefault("model", "");
        return new RoutingDecision.RouteTo(route.get("service"), model.isEmpty() ? requested : model, new RouteEffort().of(route));
    }

    private RoutingDecision noDefault(InferenceRequest request) {
        return new RoutingDecision.Reject(request.kind() == RequestKind.OTHER ? 404 : 400,
                "No route for the model " + request.model().orElse("(none)") + " and no default route");
    }
}
