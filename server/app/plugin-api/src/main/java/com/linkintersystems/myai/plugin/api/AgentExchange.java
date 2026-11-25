package com.linkintersystems.myai.plugin.api;

import java.util.Objects;

public record AgentExchange(AgentRequest request, byte[] response) {

    public AgentExchange {
        Objects.requireNonNull(request, "request");
        response = Objects.requireNonNull(response, "response").clone();
    }

    public AgentExchange(AgentRequest request) {
        this(request, new byte[0]);
    }

    @Override
    public byte[] response() {
        return response.clone();
    }
}
