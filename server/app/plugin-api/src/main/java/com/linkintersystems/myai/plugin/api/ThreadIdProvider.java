package com.linkintersystems.myai.plugin.api;

import java.util.Optional;

public interface ThreadIdProvider {

    Optional<String> threadId(AgentRequest request);
}
