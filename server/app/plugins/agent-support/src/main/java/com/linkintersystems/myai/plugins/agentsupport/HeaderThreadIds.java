package com.linkintersystems.myai.plugins.agentsupport;

import com.linkintersystems.myai.plugin.api.AgentRequest;
import com.linkintersystems.myai.plugin.api.ThreadIdProvider;
import java.util.Objects;
import java.util.Optional;

public final class HeaderThreadIds implements ThreadIdProvider {

    private final String header;

    public HeaderThreadIds(String header) {
        this.header = Objects.requireNonNull(header, "header");
    }

    @Override
    public Optional<String> threadId(AgentRequest request) {
        return Objects.requireNonNull(request, "request").header(header);
    }
}
