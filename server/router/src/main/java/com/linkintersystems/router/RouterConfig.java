package com.linkintersystems.router;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * The routing table as served by the myai app at /api/router-config, or a bypass: then every request is
 * forwarded unchanged to {@code bypass.url}. A route's condition is the criterion the classifier model uses
 * to pick that route. A route or bypass with a {@code url} goes to that server, sending its {@code token} if it
 * has one; a route without goes to the main Ollama. A bypass {@code model} replaces the model of every request;
 * without one the client's model is kept.
 */
public record RouterConfig(String routerModel,
                           String instructions,
                           String defaultRoute,
                           List<Route> routes,
                           Bypass bypass) {
    public record Route(String name, String model, String condition, String server, String url, String token) {
    }

    public record Bypass(String server, String url, String token, String model) {
    }

    public boolean bypassed() {
        return bypass != null;
    }

    public String bypassUrl() {
        return RouterProperties.stripTrailingSlashes(bypass.url());
    }

    public Route route(String name) {
        return routes.stream().filter(route -> route.name().equals(name)).findFirst().orElseThrow();
    }

    /** Route name to model, in configured order. */
    public Map<String, String> models() {
        return routes.stream().collect(Collectors.toMap(
                Route::name, Route::model, (a, b) -> a, java.util.LinkedHashMap::new));
    }

    /** Throws {@link IllegalArgumentException} unless this is a usable routing table or bypass. */
    public RouterConfig validate() {
        if (bypass != null) {
            if (bypass.url() == null || !isHttp(bypass.url())) {
                throw new IllegalArgumentException("bypass without an http(s) url");
            }
            return this;
        }
        require(routerModel, "missing routerModel");
        require(instructions, "missing instructions");
        require(defaultRoute, "missing defaultRoute");
        if (routes == null || routes.isEmpty()) {
            throw new IllegalArgumentException("no routes");
        }
        var names = new HashSet<String>();
        for (var route : routes) {
            if (route == null) {
                throw new IllegalArgumentException("route is not an object");
            }
            require(route.name(), "route without name");
            require(route.model(), "route without model");
            require(route.condition(), "route without condition");
            if (route.url() != null && !isHttp(route.url())) {
                throw new IllegalArgumentException("route " + route.name() + " without an http(s) url");
            }
            if (!names.add(route.name())) {
                throw new IllegalArgumentException("duplicate route " + route.name());
            }
        }
        if (!names.contains(defaultRoute)) {
            throw new IllegalArgumentException("default route is not one of the routes");
        }
        return this;
    }

    private static boolean isHttp(String url) {
        return url.startsWith("http://") || url.startsWith("https://");
    }

    private static void require(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(message);
        }
    }
}
