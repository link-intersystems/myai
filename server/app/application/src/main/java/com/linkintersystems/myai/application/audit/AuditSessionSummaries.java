package com.linkintersystems.myai.application.audit;

import com.linkintersystems.myai.domain.audit.AuditCaller;
import com.linkintersystems.myai.domain.audit.AuditSession;
import com.linkintersystems.myai.port.in.audit.AuditSessionSummary;
import java.util.List;
import java.util.Objects;

final class AuditSessionSummaries {

    private final AgentSupports agents;

    AuditSessionSummaries(AgentSupports agents) {
        this.agents = Objects.requireNonNull(agents, "agents");
    }

    AuditSessionSummary of(AuditSession session) {
        Objects.requireNonNull(session, "session");
        return new AuditSessionSummary(session.id().value(), agents.displayName(session.agent()), callerOf(session.caller()),
                session.started(), session.lastActivity(), session.requests().size(), List.copyOf(session.models()));
    }

    private String callerOf(AuditCaller caller) {
        return switch (caller.kind()) {
            case USER -> caller.name();
            case SERVICE -> "an LLM service";
            case ANONYMOUS -> "anonymous";
        };
    }
}
