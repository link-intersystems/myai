package com.linkintersystems.myai.application.audit;

import com.linkintersystems.myai.domain.audit.AuditCaller;
import com.linkintersystems.myai.domain.audit.AuditSession;
import com.linkintersystems.myai.port.in.audit.AuditSessionSummary;
import com.linkintersystems.myai.port.out.audit.AuditRepositoryPort;
import java.util.List;
import java.util.Objects;

final class AuditSessionSummaries {

    private final AgentSupports agents;
    private final AuditRepositoryPort repository;

    AuditSessionSummaries(AgentSupports agents, AuditRepositoryPort repository) {
        this.agents = Objects.requireNonNull(agents, "agents");
        this.repository = Objects.requireNonNull(repository, "repository");
    }

    AuditSessionSummary of(AuditSession session) {
        Objects.requireNonNull(session, "session");
        return new AuditSessionSummary(session.id().value(), agents.displayName(session.agent()), callerOf(session.caller()),
                session.started(), session.lastActivity(), session.requests().size(), List.copyOf(session.models()),
                repository.storedBytes(session.id()));
    }

    private String callerOf(AuditCaller caller) {
        return switch (caller.kind()) {
            case USER -> caller.name();
            case SERVICE -> "a service";
            case ANONYMOUS -> "anonymous";
        };
    }
}
