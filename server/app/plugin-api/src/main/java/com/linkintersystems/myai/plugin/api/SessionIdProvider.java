package com.linkintersystems.myai.plugin.api;

import java.util.Optional;

public interface SessionIdProvider {

    SessionIdProvider NONE = request -> Optional.empty();

    Optional<String> sessionId(AgentRequest request);
}
