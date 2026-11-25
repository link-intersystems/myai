package com.linkintersystems.myai.plugins.agentcodex;

import com.linkintersystems.myai.plugin.api.AgentRequest;
import com.linkintersystems.myai.plugin.api.AgentSupport;
import com.linkintersystems.myai.plugin.api.ConversationExtractor;
import com.linkintersystems.myai.plugin.api.SessionIdProvider;
import com.linkintersystems.myai.plugin.api.ThreadIdProvider;
import com.linkintersystems.myai.plugin.api.TypeId;
import com.linkintersystems.myai.plugins.agentsupport.HeaderSessionIds;
import com.linkintersystems.myai.plugins.agentsupport.HeaderThreadIds;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

final class CodexSupport implements AgentSupport {

    static final String TURN_METADATA_HEADER = "x-codex-turn-metadata";

    @Override
    public TypeId id() {
        return new TypeId("codex");
    }

    @Override
    public String displayName() {
        return "Codex";
    }

    @Override
    public boolean recognizes(AgentRequest request) {
        Objects.requireNonNull(request, "request");
        return request.header(TURN_METADATA_HEADER).isPresent()
                || request.header("originator").filter(originator -> originator.startsWith("codex")).isPresent();
    }

    @Override
    public SessionIdProvider sessionIds() {
        return new HeaderSessionIds(List.of("session-id"));
    }

    @Override
    public Optional<ThreadIdProvider> threadIds() {
        return Optional.of(new HeaderThreadIds("x-codex-window-id"));
    }

    @Override
    public ConversationExtractor conversations() {
        return new CodexConversations();
    }
}
