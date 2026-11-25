package com.linkintersystems.myai.plugins.agentopencode;

import com.linkintersystems.myai.plugin.api.AgentRequest;
import com.linkintersystems.myai.plugin.api.AgentSupport;
import com.linkintersystems.myai.plugin.api.ConversationExtractor;
import com.linkintersystems.myai.plugin.api.SessionIdProvider;
import com.linkintersystems.myai.plugin.api.TypeId;
import com.linkintersystems.myai.plugins.agentsupport.ApiFormatConversations;
import com.linkintersystems.myai.plugins.agentsupport.HeaderSessionIds;
import java.util.List;
import java.util.Objects;

final class OpenCodeSupport implements AgentSupport {

    private static final String SESSION_HEADER = "x-opencode-session-id";

    @Override
    public TypeId id() {
        return new TypeId("opencode");
    }

    @Override
    public String displayName() {
        return "OpenCode";
    }

    @Override
    public boolean recognizes(AgentRequest request) {
        Objects.requireNonNull(request, "request");
        return request.header(SESSION_HEADER).isPresent()
                || request.header("User-Agent").filter(agent -> agent.startsWith("opencode/")).isPresent();
    }

    @Override
    public SessionIdProvider sessionIds() {
        return new HeaderSessionIds(List.of(SESSION_HEADER, "x-session-id"));
    }

    @Override
    public ConversationExtractor conversations() {
        return new ApiFormatConversations();
    }
}
