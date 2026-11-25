package com.linkintersystems.myai.application.audit;

import com.linkintersystems.myai.domain.audit.AuditSession;
import com.linkintersystems.myai.port.in.audit.AuditSessionFilter;
import com.linkintersystems.myai.port.in.audit.AuditSessionSummary;
import com.linkintersystems.myai.port.in.audit.ListAuditSessionsPort;
import com.linkintersystems.myai.port.in.user.AuthenticatedUser;
import com.linkintersystems.myai.port.out.audit.AuditRepositoryPort;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

public final class ListAuditSessionsPortImplementor implements ListAuditSessionsPort {

    private final AuditRepositoryPort repository;
    private final AgentSupports agents;
    private final ZoneId zone;

    public ListAuditSessionsPortImplementor(AuditRepositoryPort repository, AgentSupports agents, ZoneId zone) {
        this.repository = Objects.requireNonNull(repository, "repository");
        this.agents = Objects.requireNonNull(agents, "agents");
        this.zone = Objects.requireNonNull(zone, "zone");
    }

    @Override
    public List<AuditSessionSummary> sessions(AuthenticatedUser viewer, AuditSessionFilter filter) {
        Objects.requireNonNull(viewer, "viewer");
        Objects.requireNonNull(filter, "filter");
        AuditVisibility visibility = new AuditVisibility(viewer);
        return repository.sessions().stream()
                .filter(visibility::sees)
                .filter(session -> matches(session, filter))
                .sorted(Comparator.comparing(AuditSession::lastActivity).reversed())
                .map(new AuditSessionSummaries(agents)::of)
                .toList();
    }

    private boolean matches(AuditSession session, AuditSessionFilter filter) {
        return filter.user().map(user -> session.caller().isUser(user)).orElse(true)
                && filter.agent().map(session.agent()::equals).orElse(true)
                && filter.since().map(day -> !session.lastActivity().isBefore(day.atStartOfDay(zone).toInstant())).orElse(true);
    }
}
