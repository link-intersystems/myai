package com.linkintersystems.router;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Anthropic- and OpenAI-compatible entry points: each request is classified to a route (content-based) or picks
 * the route named after its model (model-based), and is forwarded with that route's model to its server, or to the
 * main Ollama when the route has none. While the myai app has the router
 * bypassed, every request, on any path, is forwarded unchanged to the bypass server instead.
 */
@RestController
public class RouterController {
    private static final Logger log = LoggerFactory.getLogger(RouterController.class);

    // Not passed on when forwarding a request unchanged; "expect" is also refused by java.net.http.
    private static final Set<String> HOP_BY_HOP_HEADERS = Set.of(
            "host", "content-length", "connection", "keep-alive", "proxy-connection",
            "te", "trailer", "transfer-encoding", "upgrade", "expect");

    private final RouterProperties properties;
    private final ConfigSource configSource;
    private final ModelChooser chooser;
    private final Upstream upstream;
    private final ObjectMapper mapper;

    public RouterController(RouterProperties properties, ConfigSource configSource, ModelChooser chooser,
                            Upstream upstream, ObjectMapper mapper) {
        this.properties = properties;
        this.configSource = configSource;
        this.chooser = chooser;
        this.upstream = upstream;
        this.mapper = mapper;
    }

    @GetMapping("/health")
    public Map<String, Object> health() {
        var loaded = configSource.load();
        var config = loaded.config();
        var health = new LinkedHashMap<String, Object>();
        health.put("status", "ok");

        if (config.bypassed()) {
            health.put("myai_app_url", properties.myaiAppUrl());
            health.put("config_source", loaded.source());
            health.put("mode", "bypassed");
            var bypass = new LinkedHashMap<String, String>();
            bypass.put("server", config.bypass().server());
            bypass.put("url", config.bypass().url());
            bypass.put("model", config.bypass().model() != null ? config.bypass().model() : "CLIENT");
            health.put("bypass", bypass);
            return health;
        }

        health.put("ollama_url", properties.ollamaUrl());
        health.put("ollama_router_url", properties.ollamaRouterUrl());
        health.put("myai_app_url", properties.myaiAppUrl());
        health.put("config_source", loaded.source());

        if (config.modelRouted()) {
            health.put("mode", "model");
            health.put("default_route", describe(config.modelRouting().defaultRoute()));
            var routes = new LinkedHashMap<String, Object>();
            config.modelRouting().routes().forEach(route -> routes.put(route.name(), describe(route)));
            health.put("model_routes", routes);
            return health;
        }

        health.put("mode", config.routes().size() > 1 ? "routed" : "single_route");
        health.put("router_model", config.routerModel());
        health.put("default_route", config.defaultRoute());
        health.put("routes", config.models());
        var servers = new LinkedHashMap<String, String>();
        config.routes().stream().filter(route -> route.url() != null)
                .forEach(route -> servers.put(route.name(), route.server() != null ? route.server() : route.url()));
        health.put("route_servers", servers);
        return health;
    }

    private Map<String, String> describe(RouterConfig.Target target) {
        var description = new LinkedHashMap<String, String>();
        description.put("server", target.server() != null ? target.server()
                : target.url() != null ? target.url() : properties.ollamaUrl());
        description.put("model", target.model() != null ? target.model() : "CLIENT");
        return description;
    }

    @PostMapping("/v1/messages")
    public void messages(HttpServletRequest request, HttpServletResponse response) throws IOException {
        var headers = new LinkedHashMap<String, String>();
        headers.put("content-type", "application/json");
        headers.put("x-api-key", properties.ollamaApiKey());
        var version = request.getHeader("anthropic-version");
        headers.put("anthropic-version", version != null ? version : "2023-06-01");
        var beta = request.getHeader("anthropic-beta");
        if (beta != null && !beta.isEmpty()) {
            headers.put("anthropic-beta", beta);
        }
        routeAndForward("/v1/messages", headers, request, response);
    }

    // OpenAI-compatible API, for clients such as IntelliJ that only speak OpenAI.
    @PostMapping("/v1/chat/completions")
    public void chatCompletions(HttpServletRequest request, HttpServletResponse response) throws IOException {
        var headers = Map.of(
                "content-type", "application/json",
                "authorization", "Bearer " + properties.ollamaApiKey());
        routeAndForward("/v1/chat/completions", headers, request, response);
    }

    // Content-routed, the only model offered is the routed model id; model-routed, the model routes' names;
    // bypassed, the server's own models.
    @GetMapping("/v1/models")
    public void models(HttpServletRequest request, HttpServletResponse response) throws IOException {
        var config = configSource.load().config();

        if (config.bypassed()) {
            bypass(request, response, config);
            return;
        }

        var ids = config.modelRouted()
                ? config.modelRouting().routes().stream().map(RouterConfig.Target::name).toList()
                : List.of(properties.routedModelId());
        var models = ids.stream().map(id -> {
            var model = new LinkedHashMap<String, Object>();
            model.put("id", id);
            model.put("object", "model");
            model.put("created", 0);
            model.put("owned_by", "myai-router");
            return model;
        }).toList();
        writeJson(response, 200, Map.of("object", "list", "data", models));
    }

    // While bypassed, everything else (e.g. Ollama's own /api/tags, /api/chat) is
    // forwarded as well; while routing there is nothing here.
    @RequestMapping("/**")
    public void passthrough(HttpServletRequest request, HttpServletResponse response) throws IOException {
        var config = configSource.load().config();

        if (config.bypassed()) {
            bypass(request, response, config);
            return;
        }

        writeJson(response, 404, Errors.body("not_found",
                "Not found: " + request.getRequestURI() + " (only forwarded while the router is bypassed)"));
    }

    private void routeAndForward(String path, Map<String, String> headers, HttpServletRequest request,
                                 HttpServletResponse response) throws IOException {
        // Fetched for every request, so edits in the myai app apply immediately.
        var loaded = configSource.load();
        var config = loaded.config();

        if (config.bypassed()) {
            bypass(request, response, config);
            return;
        }

        ObjectNode body;
        try {
            body = (ObjectNode) mapper.readTree(request.getInputStream());
        } catch (Exception e) {
            writeJson(response, 400, Errors.body("invalid_request", "Request body is not a JSON object"));
            return;
        }

        if (config.modelRouted()) {
            forwardByModel(path, headers, body, config.modelRouting(), loaded.source(), response);
            return;
        }

        var requestedModel = body.path("model").isTextual() ? body.get("model").asText() : null;
        ModelChooser.Choice choice;
        try {
            choice = chooser.choose(body.path("messages"), config);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            writeJson(response, 500, Errors.body("router_error", "Routing interrupted"));
            return;
        } catch (Exception e) {
            var reason = e.getClass().getSimpleName() + ": " + e.getMessage();
            log.warn("ROUTING ERROR mode=content path={} requested_model={}: {}", path, requestedModel, reason);
            writeJson(response, 500, Errors.body("router_error", "Routing failed: " + reason));
            return;
        }

        var route = config.route(choice.route());
        var baseUrl = route.url() != null ? RouterProperties.stripTrailingSlashes(route.url()) : properties.ollamaUrl();
        logDecision("content", path, requestedModel, choice.route(), route.server(), baseUrl, choice.model(),
                loaded.source(), "confidence=" + choice.confidence() + " probabilities=" + choice.probabilities());

        body.put("model", choice.model());
        upstream.forward("POST", baseUrl + path, withToken(headers, route.token()), mapper.writeValueAsBytes(body),
                response);
    }

    /** Sends the request to the route its model names, else the default route, with that route's model if it has one. */
    private void forwardByModel(String path, Map<String, String> headers, ObjectNode body,
                                RouterConfig.ModelRouting routing, String source, HttpServletResponse response)
            throws IOException {
        var requestedModel = body.path("model").isTextual() ? body.get("model").asText() : null;
        var target = routing.target(requestedModel);
        var baseUrl = target.url() != null ? RouterProperties.stripTrailingSlashes(target.url()) : properties.ollamaUrl();
        if (target.model() != null) {
            body.put("model", target.model());
        }
        logDecision("model", path, requestedModel, target.name() != null ? target.name() : "default",
                target.server(), baseUrl, body.path("model").asText(null), source, null);
        upstream.forward("POST", baseUrl + path, withToken(headers, target.token()), mapper.writeValueAsBytes(body),
                response);
    }

    /** With a server token, it replaces any key: as a Bearer token and, for Anthropic clients, as x-api-key. */
    private static Map<String, String> withToken(Map<String, String> headers, String token) {
        if (token == null || token.isBlank()) {
            return headers;
        }
        var replaced = new LinkedHashMap<String, String>(headers);
        replaced.keySet().removeIf(name -> name.equalsIgnoreCase("authorization") || name.equalsIgnoreCase("x-api-key"));
        replaced.put("authorization", "Bearer " + token);
        replaced.put("x-api-key", token);
        return replaced;
    }

    /**
     * Forwards the request as it is, so clients see and choose the server's own models; with a bypass model,
     * that model replaces the one in a JSON body that names one.
     */
    private void bypass(HttpServletRequest request, HttpServletResponse response, RouterConfig config)
            throws IOException {
        var baseUrl = config.bypassUrl();
        var headers = new LinkedHashMap<String, String>();
        for (var name : Collections.list(request.getHeaderNames())) {
            if (!HOP_BY_HOP_HEADERS.contains(name.toLowerCase(Locale.ROOT))) {
                headers.put(name, String.join(", ", Collections.list(request.getHeaders(name))));
            }
        }
        // The answer is streamed back raw, so it must not arrive compressed.
        headers.keySet().removeIf(name -> name.equalsIgnoreCase("accept-encoding"));
        headers.put("accept-encoding", "identity");

        var url = baseUrl + request.getRequestURI();
        if (request.getQueryString() != null) {
            url += "?" + request.getQueryString();
        }

        var body = request.getInputStream().readAllBytes();
        var requestedModel = requestedModel(body);
        var model = config.bypass().model();
        if (model != null && body.length > 0) {
            body = withModel(body, model);
        }

        logDecision("bypassed", request.getMethod() + " " + request.getRequestURI(), requestedModel, "bypass",
                config.bypass().server(), baseUrl, model != null ? model : requestedModel, "myai-app",
                model != null ? null : "model kept (CLIENT)");
        upstream.forward(request.getMethod(), url, withToken(headers, config.bypass().token()), body, response);
    }

    /**
     * One line per request: what the client asked for and where it went, in the same form for every mode, e.g.
     * {@code ROUTE mode=model path=/v1/messages requested_model=review -> route=review server=AI Main
     * (http://ollama-gpu:11434) target_model=qwen3.8:27b config=myai-app}.
     */
    private void logDecision(String mode, String path, String requestedModel, String route, String server,
                             String url, String targetModel, String source, String details) {
        log.info("ROUTE mode={} path={} requested_model={} -> route={} server={} ({}) target_model={} config={}{}",
                mode, path, requestedModel != null ? requestedModel : "-", route,
                server != null ? server : "main-ollama", url, targetModel != null ? targetModel : "-", source,
                details != null ? " " + details : "");
    }

    /** The "model" of a JSON object body, or null. */
    private String requestedModel(byte[] body) {
        if (body.length == 0) return null;
        try {
            var model = mapper.readTree(body).path("model");
            return model.isTextual() ? model.asText() : null;
        } catch (IOException e) {
            return null;
        }
    }

    /** The body with its "model" replaced, or unchanged unless it is a JSON object that has one. */
    private byte[] withModel(byte[] body, String model) {
        try {
            if (mapper.readTree(body) instanceof ObjectNode object && object.has("model")) {
                object.put("model", model);
                return mapper.writeValueAsBytes(object);
            }
        } catch (IOException e) {
            // Not JSON: nothing to replace.
        }
        return body;
    }

    private void writeJson(HttpServletResponse response, int status, Object body) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        mapper.writeValue(response.getOutputStream(), body);
    }
}
