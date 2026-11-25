package com.linkintersystems.myai.plugins.agentgeneric;

import com.linkintersystems.myai.plugin.api.AgentRequest;
import com.linkintersystems.myai.plugin.api.AgentSupport;
import com.linkintersystems.myai.plugin.api.ConversationExtractor;
import com.linkintersystems.myai.plugin.api.SessionIdProvider;
import com.linkintersystems.myai.plugin.api.TypeId;
import com.linkintersystems.myai.plugins.agentsupport.ApiFormatConversations;
import java.util.Objects;

final class GenericAgentSupport implements AgentSupport {

    @Override
    public TypeId id() {
        return new TypeId("generic");
    }

    @Override
    public String displayName() {
        return "Other client";
    }

    @Override
    public boolean recognizes(AgentRequest request) {
        Objects.requireNonNull(request, "request");
        return true;
    }

    @Override
    public boolean fallback() {
        return true;
    }

    @Override
    public SessionIdProvider sessionIds() {
        return SessionIdProvider.NONE;
    }

    @Override
    public ConversationExtractor conversations() {
        return new ApiFormatConversations();
    }
}
