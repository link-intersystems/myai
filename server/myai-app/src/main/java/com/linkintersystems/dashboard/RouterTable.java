package com.linkintersystems.dashboard;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;

/**
 * The routing table as the router receives it: each route with its server's URL and token, so the router
 * needs no server list of its own. Routes without a server have neither and go to the router's own Ollama.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record RouterTable(String routerModel, String instructions, String defaultRoute, List<Route> routes) {
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Route(String name, String model, String condition, String server, String url, String token) {
    }
}
