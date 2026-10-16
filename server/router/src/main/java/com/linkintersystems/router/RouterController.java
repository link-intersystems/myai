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
 * Anthropic- and OpenAI-compatible entry points: each request is classified to a route and forwarded to the
 * main Ollama with that route's model. While the myai app has the router bypassed, every request, on any path,
 * is forwarded unchanged to the bypass server instead.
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
            health.put("bypass", config.bypass());
            return health;
        }

        health.put("ollama_url", properties.ollamaUrl());
        health.put("ollama_router_url", properties.ollamaRouterUrl());
        health.put("myai_app_url", properties.myaiAppUrl());
        health.put("config_source", loaded.source());
        health.put("mode", config.routes().size() > 1 ? "routed" : "single_route");
        health.put("router_model", config.routerModel());
        health.put("default_route", config.defaultRoute());
        health.put("routes", config.models());
        return health;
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

    // Every request is routed, so the only model offered is the routed model id,
    // unless bypassed: then the server's own models are listed.
    @GetMapping("/v1/models")
    public void models(HttpServletRequest request, HttpServletResponse response) throws IOException {
        var config = configSource.load().config();

        if (config.bypassed()) {
            bypass(request, response, config.bypassUrl());
            return;
        }

        var model = new LinkedHashMap<String, Object>();
        model.put("id", properties.routedModelId());
        model.put("object", "model");
        model.put("created", 0);
        model.put("owned_by", "myai-router");
        writeJson(response, 200, Map.of("object", "list", "data", List.of(model)));
    }

    // While bypassed, everything else (e.g. Ollama's own /api/tags, /api/chat) is
    // forwarded as well; while routing there is nothing here.
    @RequestMapping("/**")
    public void passthrough(HttpServletRequest request, HttpServletResponse response) throws IOException {
        var config = configSource.load().config();

        if (config.bypassed()) {
            bypass(request, response, config.bypassUrl());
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
            bypass(request, response, config.bypassUrl());
            return;
        }

        ObjectNode body;
        try {
            body = (ObjectNode) mapper.readTree(request.getInputStream());
        } catch (Exception e) {
            writeJson(response, 400, Errors.body("invalid_request", "Request body is not a JSON object"));
            return;
        }

        var requestedModel = body.path("model").asText("unknown");
        ModelChooser.Choice choice;
        try {
            choice = chooser.choose(body.path("messages"), config);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            writeJson(response, 500, Errors.body("router_error", "Routing interrupted"));
            return;
        } catch (Exception e) {
            var reason = e.getClass().getSimpleName() + ": " + e.getMessage();
            log.warn("ROUTING ERROR: {}", reason);
            writeJson(response, 500, Errors.body("router_error", "Routing failed: " + reason));
            return;
        }

        log.info("route={} config={} requested_model={} selected_model={} confidence={} probabilities={}",
                choice.route(), loaded.source(), requestedModel, choice.model(),
                choice.confidence(), choice.probabilities());

        body.put("model", choice.model());
        upstream.forward("POST", properties.ollamaUrl() + path, headers, mapper.writeValueAsBytes(body), response);
    }

    /** Forwards the request as it is, so clients see and choose the server's own models. */
    private void bypass(HttpServletRequest request, HttpServletResponse response, String baseUrl)
            throws IOException {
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

        log.info("bypass {} {} -> {}", request.getMethod(), request.getRequestURI(), baseUrl);
        upstream.forward(request.getMethod(), url, headers, request.getInputStream().readAllBytes(), response);
    }

    private void writeJson(HttpServletResponse response, int status, Object body) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        mapper.writeValue(response.getOutputStream(), body);
    }
}
