package com.linkintersystems.myai.plugins.agentsupport;

import com.linkintersystems.myai.plugin.api.AgentRequest;
import com.linkintersystems.myai.plugin.api.SessionIdProvider;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class HeaderSessionIds implements SessionIdProvider {

    private final List<String> headers;

    public HeaderSessionIds(List<String> headers) {
        this.headers = List.copyOf(Objects.requireNonNull(headers, "headers"));
    }

    @Override
    public Optional<String> sessionId(AgentRequest request) {
        Objects.requireNonNull(request, "request");
        return headers.stream().flatMap(header -> request.header(header).stream()).findFirst();
    }
}
