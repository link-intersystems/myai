package com.linkintersystems.myai.plugins.agentclaudecode;

import com.linkintersystems.myai.plugin.api.AgentRequest;
import com.linkintersystems.myai.plugin.api.AgentSupport;
import com.linkintersystems.myai.plugin.api.ConversationExtractor;
import com.linkintersystems.myai.plugin.api.SessionIdProvider;
import com.linkintersystems.myai.plugin.api.TypeId;
import com.linkintersystems.myai.plugins.agentsupport.ApiFormatConversations;
import com.linkintersystems.myai.plugins.agentsupport.HeaderSessionIds;
import java.util.List;
import java.util.Objects;

final class ClaudeCodeSupport implements AgentSupport {

    private static final String SESSION_HEADER = "X-Claude-Code-Session-Id";

    @Override
    public TypeId id() {
        return new TypeId("claude-code");
    }

    @Override
    public String displayName() {
        return "Claude Code";
    }

    @Override
    public boolean recognizes(AgentRequest request) {
        Objects.requireNonNull(request, "request");
        return request.header(SESSION_HEADER).isPresent()
                || request.header("User-Agent").filter(agent -> agent.startsWith("claude-cli/")).isPresent();
    }

    @Override
    public SessionIdProvider sessionIds() {
        return new HeaderSessionIds(List.of(SESSION_HEADER));
    }

    @Override
    public ConversationExtractor conversations() {
        return new ApiFormatConversations();
    }
}
