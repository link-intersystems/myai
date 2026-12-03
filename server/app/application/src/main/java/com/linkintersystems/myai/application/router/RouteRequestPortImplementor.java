package com.linkintersystems.myai.application.router;

import com.linkintersystems.myai.application.plugin.ServiceDirectory;
import com.linkintersystems.myai.application.service.ServiceEndpoint;
import com.linkintersystems.myai.application.service.ServiceEndpoints;
import com.linkintersystems.myai.domain.routing.EffortOverride;
import com.linkintersystems.myai.domain.routing.RouterApiMode;
import com.linkintersystems.myai.domain.routing.RoutingStrategyConfig;
import com.linkintersystems.myai.plugin.api.ApiFlavor;
import com.linkintersystems.myai.plugin.api.Effort;
import com.linkintersystems.myai.plugin.api.InferenceRequest;
import com.linkintersystems.myai.plugin.api.RequestKind;
import com.linkintersystems.myai.plugin.api.RoutingDecision;
import com.linkintersystems.myai.plugin.api.RoutingStrategy;
import com.linkintersystems.myai.plugin.api.Settings;
import com.linkintersystems.myai.port.in.router.RouteRequestPort;
import com.linkintersystems.myai.port.in.router.RoutedTo;
import com.linkintersystems.myai.port.in.router.RouterRequest;
import com.linkintersystems.myai.port.in.router.RouterResponse;
import com.linkintersystems.myai.port.out.router.ApiTranslationPort;
import com.linkintersystems.myai.port.out.router.ForwardedRequest;
import com.linkintersystems.myai.port.out.router.ForwardingPort;
import com.linkintersystems.myai.port.out.router.InferenceJsonPort;
import com.linkintersystems.myai.port.out.router.RouterSettingsRepositoryPort;
import java.io.IOException;
import java.io.OutputStream;
import java.net.URI;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public final class RouteRequestPortImplementor implements RouteRequestPort {

    private static final Map<String, String> JSON = Map.of("Content-Type", "application/json");

    private final RouterSettingsRepositoryPort settings;
    private final RoutingStrategyTypes strategies;
    private final ServiceEndpoints endpoints;
    private final ServiceDirectory directory;
    private final InferenceJsonPort json;
    private final ApiTranslationPort translation;
    private final ForwardingPort forwarding;

    public RouteRequestPortImplementor(RouterSettingsRepositoryPort settings, RoutingStrategyTypes strategies,
            ServiceEndpoints endpoints, ServiceDirectory directory, InferenceJsonPort json, ApiTranslationPort translation,
            ForwardingPort forwarding) {
        this.settings = Objects.requireNonNull(settings, "settings");
        this.strategies = Objects.requireNonNull(strategies, "strategies");
        this.endpoints = Objects.requireNonNull(endpoints, "endpoints");
        this.directory = Objects.requireNonNull(directory, "directory");
        this.json = Objects.requireNonNull(json, "json");
        this.translation = Objects.requireNonNull(translation, "translation");
        this.forwarding = Objects.requireNonNull(forwarding, "forwarding");
    }

    @Override
    public void route(RouterRequest request, RouterResponse response) throws IOException {
        Objects.requireNonNull(request, "request");
        Objects.requireNonNull(response, "response");
        RequestKind kind = new RequestKinds().of(request.method(), request.path());
        Optional<RoutingStrategy> strategy = activeStrategy();
        if (strategy.isEmpty()) {
            error(response, kind, 503, unavailableReason());
            return;
        }
        RoutingDecision decision = strategy.get().decide(inferenceRequest(kind, request));
        switch (decision) {
            case RoutingDecision.RouteTo routeTo -> {
                response.routed(routedTo(routeTo.service(), Optional.of(routeTo.model())));
                forward(request, kind, new Destination(routeTo.service(), effort(routeTo.effort())),
                        json.withModel(request.body(), routeTo.model()), response);
            }
            case RoutingDecision.ForwardUnchanged unchanged -> {
                byte[] body = replacedModel(request.body(), unchanged);
                response.routed(routedTo(unchanged.service(), body.length > 0 ? json.model(body) : Optional.empty()));
                forward(request, kind, new Destination(unchanged.service(), effort(Optional.empty())), body, response);
            }
            case RoutingDecision.ListModels list -> write(response, 200, json.modelList(answeringApi(), list.models()));
            case RoutingDecision.Reject reject -> error(response, kind, reject.status(), reject.reason());
        }
    }

    private Optional<RoutingStrategy> activeStrategy() {
        return settings.load().active().flatMap(active -> strategies.find(active.type())
                .map(type -> type.type().create(new Settings(active.settings(), Map.of()), directory)));
    }

    private RoutedTo routedTo(String service, Optional<String> model) {
        String strategy = settings.load().active().map(active -> active.name().value()).orElse("");
        return new RoutedTo(strategy, service, model);
    }

    private Optional<Effort> effort(Optional<Effort> routes) {
        EffortOverride strategyWide = settings.load().active().map(RoutingStrategyConfig::effort).orElse(EffortOverride.NONE);
        return new Efforts().effective(strategyWide, routes);
    }

    private ApiFlavor answeringApi() {
        RouterApiMode mode = settings.load().active().map(RoutingStrategyConfig::apiMode).orElse(RouterApiMode.OPENAI);
        return new ApiFlavors().of(mode);
    }

    private String unavailableReason() {
        return settings.load().active()
                .map(active -> "The plugin of the active routing strategy " + active.name()
                        + " is missing: activate another one on the routing page")
                .orElse("No routing strategy is active: activate one on the routing page");
    }

    private InferenceRequest inferenceRequest(RequestKind kind, RouterRequest request) {
        boolean hasBody = request.body().length > 0;
        Optional<String> model = hasBody ? json.model(request.body()) : Optional.empty();
        boolean inference = kind == RequestKind.MESSAGES || kind == RequestKind.CHAT_COMPLETIONS;
        String routingText = inference && hasBody ? json.routingText(kind, request.body()) : "";
        return new InferenceRequest(kind, request.path(), model, routingText);
    }

    private byte[] replacedModel(byte[] body, RoutingDecision.ForwardUnchanged decision) {
        boolean hasModel = body.length > 0 && json.model(body).isPresent();
        return decision.replaceModel().filter(model -> hasModel).map(model -> json.withModel(body, model)).orElse(body);
    }

    private void forward(RouterRequest request, RequestKind kind, Destination destination, byte[] body, RouterResponse response)
            throws IOException {
        switch (endpoints.endpointOf(destination.service())) {
            case ServiceEndpoint.Reachable reachable -> forward(request, kind, reachable, destination.effort(), body, response);
            case ServiceEndpoint.Unreachable unreachable -> error(response, kind, 503, unreachable.reason());
        }
    }

    private void forward(RouterRequest request, RequestKind kind, ServiceEndpoint.Reachable service, Optional<Effort> effort,
            byte[] body, RouterResponse response) throws IOException {
        Optional<ApiFlavor> client = new ApiFlavors().ofClient(kind);
        if (client.isEmpty()) {
            forwarding.forward(forwardedRequest(request, service, request.path(), body), response::start);
            return;
        }
        if (service.apis().contains(client.get())) {
            forwarding.forward(forwardedRequest(request, service, request.path(), withEffort(client.get(), body, effort)),
                    response::start);
            return;
        }
        Optional<ApiFlavor> spoken = new ApiFlavors().translatableTo(client.get(), service.apis());
        if (spoken.isEmpty()) {
            error(response, kind, 502, service.name() + " speaks neither the Anthropic nor the OpenAI API");
            return;
        }
        String path = new ApiFlavors().pathOf(spoken.get()) + new ApiFlavors().queryOf(request.path());
        Optional<byte[]> translated = translated(client.get(), spoken.get(), body);
        if (translated.isEmpty()) {
            error(response, kind, 400, "The request cannot be translated for " + service.name() + ": it is no JSON object");
            return;
        }
        forwarding.forward(forwardedRequest(request, service, path, withEffort(spoken.get(), translated.get(), effort)),
                translation.response(client.get(), spoken.get(), response::start));
    }

    private byte[] withEffort(ApiFlavor api, byte[] body, Optional<Effort> effort) {
        return effort.filter(chosen -> body.length > 0).map(chosen -> json.withEffort(api, body, chosen)).orElse(body);
    }

    private Optional<byte[]> translated(ApiFlavor client, ApiFlavor service, byte[] body) {
        try {
            return Optional.of(translation.request(client, service, body));
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }

    private ForwardedRequest forwardedRequest(RouterRequest request, ServiceEndpoint.Reachable service, String path,
            byte[] body) {
        return new ForwardedRequest(request.method(), URI.create(withoutTrailingSlash(service.address().toString()) + path),
                new ForwardedHeaders().of(request.headers(), service.headers()), body);
    }

    private String withoutTrailingSlash(String address) {
        return address.endsWith("/") ? address.substring(0, address.length() - 1) : address;
    }

    private void error(RouterResponse response, RequestKind kind, int status, String message) throws IOException {
        write(response, status, json.error(kind, status, message));
    }

    private void write(RouterResponse response, int status, byte[] body) throws IOException {
        try (OutputStream out = response.start(status, JSON)) {
            out.write(body);
        }
    }

    private record Destination(String service, Optional<Effort> effort) {

        private Destination {
            Objects.requireNonNull(service, "service");
            Objects.requireNonNull(effort, "effort");
        }
    }
}
