package com.linkintersystems.dashboard;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;

/**
 * How the router treats requests. Enabled: the classifier picks a route. Disabled: every request goes to the
 * default route. Bypassed: every request is forwarded unchanged to {@code bypassServer}, a {@code dashboard.servers} entry.
 */
public record RouterState(@NotNull Mode mode, String bypassServer) {
    public static final RouterState ENABLED = new RouterState(Mode.ENABLED, null);

    public enum Mode {
        @JsonProperty("enabled") ENABLED,
        @JsonProperty("disabled") DISABLED,
        @JsonProperty("bypassed") BYPASSED
    }

    @JsonIgnore
    @AssertTrue(message = "a bypassed router needs a target server")
    public boolean isBypassServerSet() {
        return mode != Mode.BYPASSED || (bypassServer != null && !bypassServer.isBlank());
    }
}
