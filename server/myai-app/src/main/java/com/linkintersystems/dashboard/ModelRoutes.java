package com.linkintersystems.dashboard;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.HashSet;
import java.util.List;

/**
 * The model-based routing table: a request whose {@code model} is a route's name goes to that route's server
 * with the route's model instead; any other request goes to the default route. A server is a
 * {@code dashboard.servers} name, or the router's own Ollama when there is none; without a model the
 * request's own model is kept.
 */
public record ModelRoutes(@NotNull @Valid Target defaultRoute,
                          @NotNull @Size(max = 50) List<@NotNull @Valid Route> routes) {
    public static final ModelRoutes EMPTY = new ModelRoutes(new Target(null, null), List.of());

    public record Target(@Size(max = 200) String server, @Size(max = 200) String model) {
        public Target {
            server = blankToNull(server);
            model = blankToNull(model);
        }
    }

    public record Route(@NotBlank @Pattern(regexp = "[A-Za-z0-9._:/-]{1,100}",
                                message = "a model route's name must be 1-100 letters, digits, '.', '_', ':', '/' or '-'") String name,
                        @Size(max = 200) String server,
                        @Size(max = 200) String model) {
        public Route {
            server = blankToNull(server);
            model = blankToNull(model);
        }

        public Target target() {
            return new Target(server, model);
        }
    }

    @JsonIgnore
    @AssertTrue(message = "model route names must be unique")
    public boolean isRouteNamesUnique() {
        if (routes == null) return true;
        var names = new HashSet<String>();
        return routes.stream().allMatch(r -> r == null || names.add(r.name()));
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
