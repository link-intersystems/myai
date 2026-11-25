package com.linkintersystems.myai.application.audit;

import com.linkintersystems.myai.port.in.audit.AuditSessionFilter;
import com.linkintersystems.myai.port.in.audit.AuditSessionSummary;
import com.linkintersystems.myai.port.in.audit.ListAuditSessionsPort;
import com.linkintersystems.myai.port.in.user.AuthenticatedUser;
import com.linkintersystems.myai.port.out.audit.AuditRepositoryPort;
import java.time.Clock;
import java.util.List;
import java.util.Objects;

public final class ListAuditSessionsPortImplementor implements ListAuditSessionsPort {

    private final AuditRepositoryPort repository;
    private final AgentSupports agents;
    private final Clock clock;

    public ListAuditSessionsPortImplementor(AuditRepositoryPort repository, AgentSupports agents, Clock clock) {
        this.repository = Objects.requireNonNull(repository, "repository");
        this.agents = Objects.requireNonNull(agents, "agents");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    @Override
    public List<AuditSessionSummary> sessions(AuthenticatedUser viewer, AuditSessionFilter filter) {
        return new AuditSessionSelection(repository, clock).select(viewer, filter).stream()
                .map(new AuditSessionSummaries(agents, repository)::of)
                .toList();
    }
}
