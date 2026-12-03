package com.linkintersystems.myai.plugins.payloadbased;

import com.linkintersystems.myai.plugin.api.InferenceRequest;
import com.linkintersystems.myai.plugin.api.RoutingContext;
import com.linkintersystems.myai.plugin.api.RoutingDecision;
import com.linkintersystems.myai.plugin.api.RoutingStrategy;
import com.linkintersystems.myai.plugins.routing.RouteEffort;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

final class PayloadRoutes implements RoutingStrategy {

    private final PayloadSettings settings;
    private final RoutingContext context;

    PayloadRoutes(PayloadSettings settings, RoutingContext context) {
        this.settings = Objects.requireNonNull(settings, "settings");
        this.context = Objects.requireNonNull(context, "context");
    }

    @Override
    public RoutingDecision decide(InferenceRequest request) {
        List<Map<String, String>> routes = settings.routes();
        if (routes.isEmpty()) {
            return new RoutingDecision.Reject(503, "Payload-based routing has no routes");
        }
        return switch (request.kind()) {
            case MODELS -> new RoutingDecision.ListModels(routes.stream().map(route -> route.get("name")).toList());
            case OTHER -> forwardToDefault(request);
            case MESSAGES, CHAT_COMPLETIONS -> to(chosen(request, routes), request);
        };
    }

    private Map<String, String> chosen(InferenceRequest request, List<Map<String, String>> routes) {
        Map<String, String> fallback = settings.defaultRoute();
        if (routes.size() == 1 || request.routingText().isBlank()) {
            return fallback;
        }
        return classifier().flatMap(model -> model.tryClassify(request.routingText(), routes))
                .flatMap(classification -> settings.route(classification.route()))
                .orElse(fallback);
    }

    private Optional<RouterModel> classifier() {
        return context.connectionTo(settings.classifierService())
                .map(connection -> new RouterModel(connection, settings.classifierModel(), settings.instructions()));
    }

    private RoutingDecision to(Map<String, String> route, InferenceRequest request) {
        if (route.get("service").isEmpty()) {
            return new RoutingDecision.Reject(503, "The route " + route.get("name") + " has no service");
        }
        String model = route.get("model");
        return new RoutingDecision.RouteTo(route.get("service"), model.isEmpty() ? request.model().orElse("") : model,
                new RouteEffort().of(route));
    }

    private RoutingDecision forwardToDefault(InferenceRequest request) {
        String service = settings.defaultRoute().get("service");
        return service.isEmpty() ? new RoutingDecision.Reject(404, "No route for " + request.path())
                : new RoutingDecision.ForwardUnchanged(service, Optional.empty());
    }
}
