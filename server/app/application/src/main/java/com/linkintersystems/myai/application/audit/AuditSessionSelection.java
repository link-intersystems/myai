package com.linkintersystems.myai.application.audit;

import com.linkintersystems.myai.domain.audit.AuditSession;
import com.linkintersystems.myai.port.in.audit.AuditSessionFilter;
import com.linkintersystems.myai.port.in.user.AuthenticatedUser;
import com.linkintersystems.myai.port.out.audit.AuditRepositoryPort;
import java.time.Clock;
import java.time.Duration;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

final class AuditSessionSelection {

    private final AuditRepositoryPort repository;
    private final Clock clock;

    AuditSessionSelection(AuditRepositoryPort repository, Clock clock) {
        this.repository = Objects.requireNonNull(repository, "repository");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    List<AuditSession> select(AuthenticatedUser viewer, AuditSessionFilter filter) {
        Objects.requireNonNull(viewer, "viewer");
        Objects.requireNonNull(filter, "filter");
        AuditVisibility visibility = new AuditVisibility(viewer);
        return repository.sessions().stream()
                .filter(visibility::sees)
                .filter(session -> matches(session, filter))
                .sorted(Comparator.comparing(AuditSession::lastActivity).reversed())
                .toList();
    }

    private boolean matches(AuditSession session, AuditSessionFilter filter) {
        return filter.user().map(user -> session.caller().isUser(user)).orElse(true)
                && filter.agent().map(session.agent()::equals).orElse(true)
                && filter.since().map(day -> !session.lastActivity().isBefore(day.atStartOfDay(clock.getZone()).toInstant()))
                        .orElse(true)
                && filter.inactiveDays().map(days -> session.lastActivity().isBefore(clock.instant().minus(Duration.ofDays(days))))
                        .orElse(true);
    }
}
