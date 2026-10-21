package com.linkintersystems.dashboard;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.HashSet;
import java.util.List;

/**
 * The model router's routing table, as edited in the app and fetched by the router (server/router).
 * A route's condition is the criterion the classifier model uses to pick that route; its server is the
 * {@code dashboard.servers} entry that runs its model, or the router's own Ollama when there is none.
 */
public record RouterConfig(@NotBlank @Size(max = 200) String routerModel,
                           @NotBlank @Size(max = 2000) String instructions,
                           @NotBlank String defaultRoute,
                           @NotEmpty @Size(max = 20) List<@NotNull @Valid Route> routes) {
    public record Route(@NotBlank @Pattern(regexp = "[A-Za-z0-9_-]{1,40}", message = "route name must be 1-40 letters, digits, _ or -") String name,
                        @NotBlank @Size(max = 200) String model,
                        @NotBlank @Size(max = 2000) String condition,
                        @Size(max = 200) String server) {
    }

    /** What a disabled router is served: the default route alone, so the router needs no classification. */
    public RouterConfig withOnlyDefaultRoute() {
        return new RouterConfig(routerModel, instructions, defaultRoute,
                routes.stream().filter(r -> defaultRoute.equals(r.name())).toList());
    }

    @JsonIgnore
    @AssertTrue(message = "route names must be unique")
    public boolean isRouteNamesUnique() {
        if (routes == null) return true;
        var names = new HashSet<String>();
        return routes.stream().allMatch(r -> r == null || names.add(r.name()));
    }

    @JsonIgnore
    @AssertTrue(message = "default route must be one of the routes")
    public boolean isDefaultRouteKnown() {
        return routes == null || defaultRoute == null
                || routes.stream().anyMatch(r -> r != null && defaultRoute.equals(r.name()));
    }
}
