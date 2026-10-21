package com.linkintersystems.dashboard;

import com.fasterxml.jackson.annotation.JsonInclude;

/** What a bypassed router is served instead of a routing table: where to forward every request to. */
public record RouterBypass(Target bypass) {
    /**
     * The token, if the server has one, is sent only to the router itself (see {@link RouterTable}); the model,
     * if set, replaces the one each request asks for.
     */
    public record Target(String server, String url, @JsonInclude(JsonInclude.Include.NON_NULL) String token,
                         @JsonInclude(JsonInclude.Include.NON_NULL) String model) {
    }
}
