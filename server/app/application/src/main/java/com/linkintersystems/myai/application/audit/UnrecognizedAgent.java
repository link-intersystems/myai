package com.linkintersystems.myai.application.audit;

import com.linkintersystems.myai.plugin.api.AgentRequest;
import com.linkintersystems.myai.plugin.api.AgentSupport;
import com.linkintersystems.myai.plugin.api.Conversation;
import com.linkintersystems.myai.plugin.api.ConversationExtractor;
import com.linkintersystems.myai.plugin.api.SessionIdProvider;
import com.linkintersystems.myai.plugin.api.TypeId;

final class UnrecognizedAgent implements AgentSupport {

    static final UnrecognizedAgent INSTANCE = new UnrecognizedAgent();

    @Override
    public TypeId id() {
        return new TypeId("unrecognized");
    }

    @Override
    public String displayName() {
        return "Unrecognized client";
    }

    @Override
    public boolean recognizes(AgentRequest request) {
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
        return exchange -> Conversation.EMPTY;
    }
}
