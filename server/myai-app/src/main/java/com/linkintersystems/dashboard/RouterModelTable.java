package com.linkintersystems.dashboard;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;

/**
 * What a model-routed router is served: {@link ModelRoutes} with each server's URL and token (the token only
 * for the router itself, see {@link RouterTable}). Targets without a URL go to the router's own Ollama, targets
 * without a model keep the request's model.
 */
public record RouterModelTable(ModelRouting modelRouting) {
    public record ModelRouting(Target defaultRoute, List<Target> routes) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Target(String name, String server, String url, String token, String model) {
    }
}
