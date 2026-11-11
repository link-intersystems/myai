package com.linkintersystems.dashboard;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * How the router treats requests. Enabled (content-based): the classifier picks a route. Disabled: every request
 * goes to the default route. Model: the request's model picks a {@link ModelRoutes} route. Bypassed: every request is forwarded unchanged to {@code bypassServer}, a {@code dashboard.servers}
 * entry, except that a {@code bypassModel} replaces the request's model; without one (CLIENT) the client chooses.
 */
public record RouterState(@NotNull Mode mode, String bypassServer, @Size(max = 200) String bypassModel) {
    public static final RouterState ENABLED = new RouterState(Mode.ENABLED, null, null);

    public RouterState {
        bypassModel = bypassModel == null || bypassModel.isBlank() ? null : bypassModel;
    }

    public enum Mode {
        @JsonProperty("enabled") ENABLED,
        @JsonProperty("disabled") DISABLED,
        @JsonProperty("bypassed") BYPASSED,
        @JsonProperty("model") MODEL
    }

    @JsonIgnore
    @AssertTrue(message = "a bypassed router needs a target server")
    public boolean isBypassServerSet() {
        return mode != Mode.BYPASSED || (bypassServer != null && !bypassServer.isBlank());
    }
}
