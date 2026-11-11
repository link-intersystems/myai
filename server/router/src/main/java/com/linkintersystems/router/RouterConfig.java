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
 * without one the client's model is kept. With {@code modelRouting}, the request's model picks the route instead:
 * the route of that name, else the default route, each sent to its server with its model (or the client's).
 */
public record RouterConfig(String routerModel,
                           String instructions,
                           String defaultRoute,
                           List<Route> routes,
                           Bypass bypass,
                           ModelRouting modelRouting) {
    public record Route(String name, String model, String condition, String server, String url, String token) {
    }

    public record Bypass(String server, String url, String token, String model) {
    }

    public record ModelRouting(Target defaultRoute, List<Target> routes) {
        public ModelRouting {
            routes = routes != null ? routes : List.of();
        }

        /** The route named after the requested model, else the default route. */
        public Target target(String requestedModel) {
            return routes.stream().filter(route -> route.name().equals(requestedModel)).findFirst()
                    .orElse(defaultRoute);
        }
    }

    /** A model route; the default route has no name. Without a url: the main Ollama; without a model: the client's. */
    public record Target(String name, String server, String url, String token, String model) {
    }

    public boolean modelRouted() {
        return bypass == null && modelRouting != null;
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
        if (modelRouting != null) {
            return validateModelRouting();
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

    private RouterConfig validateModelRouting() {
        if (modelRouting.defaultRoute() == null) {
            throw new IllegalArgumentException("model routing without defaultRoute");
        }
        requireHttpOrNone(modelRouting.defaultRoute(), "default model route");
        var names = new HashSet<String>();
        for (var route : modelRouting.routes()) {
            if (route == null) {
                throw new IllegalArgumentException("model route is not an object");
            }
            require(route.name(), "model route without name");
            requireHttpOrNone(route, "model route " + route.name());
            if (!names.add(route.name())) {
                throw new IllegalArgumentException("duplicate model route " + route.name());
            }
        }
        return this;
    }

    private static void requireHttpOrNone(Target target, String what) {
        if (target.url() != null && !isHttp(target.url())) {
            throw new IllegalArgumentException(what + " without an http(s) url");
        }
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
