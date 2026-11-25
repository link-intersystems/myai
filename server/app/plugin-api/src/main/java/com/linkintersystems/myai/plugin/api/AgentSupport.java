package com.linkintersystems.myai.plugin.api;

import java.util.Optional;

public interface AgentSupport {

    TypeId id();

    String displayName();

    boolean recognizes(AgentRequest request);

    default boolean fallback() {
        return false;
    }

    SessionIdProvider sessionIds();

    default Optional<ThreadIdProvider> threadIds() {
        return Optional.empty();
    }

    ConversationExtractor conversations();
}
