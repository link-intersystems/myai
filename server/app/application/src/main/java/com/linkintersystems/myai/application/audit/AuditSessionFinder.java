package com.linkintersystems.myai.application.audit;

import com.linkintersystems.myai.domain.audit.AuditCaller;
import com.linkintersystems.myai.domain.audit.AuditSession;
import com.linkintersystems.myai.domain.audit.AuditSessionId;
import com.linkintersystems.myai.port.out.audit.AuditRepositoryPort;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.Objects;
import java.util.Optional;

final class AuditSessionFinder {

    static final Duration IDLE_GAP = Duration.ofMinutes(30);

    private final AuditRepositoryPort repository;
    private final AuditSessionKeys keys = new AuditSessionKeys();

    AuditSessionFinder(AuditRepositoryPort repository) {
        this.repository = Objects.requireNonNull(repository, "repository");
    }

    AuditSession sessionFor(String agent, AuditCaller caller, Optional<String> clientSessionId, Instant at) {
        Objects.requireNonNull(agent, "agent");
        Objects.requireNonNull(caller, "caller");
        Objects.requireNonNull(clientSessionId, "clientSessionId");
        Objects.requireNonNull(at, "at");
        if (clientSessionId.isPresent()) {
            AuditSessionId id = keys.forClientSession(agent, caller, clientSessionId.get());
            return repository.session(id).orElseGet(() -> new AuditSession(id, agent, clientSessionId, caller, at));
        }
        return openSessionWithoutClientId(agent, caller, at)
                .orElseGet(() -> new AuditSession(keys.generated(agent), agent, Optional.empty(), caller, at));
    }

    private Optional<AuditSession> openSessionWithoutClientId(String agent, AuditCaller caller, Instant at) {
        return repository.sessions().stream()
                .filter(session -> session.agent().equals(agent) && session.caller().equals(caller))
                .filter(session -> session.clientSessionId().isEmpty())
                .filter(session -> session.activeWithin(IDLE_GAP, at))
                .max(Comparator.comparing(AuditSession::lastActivity));
    }
}
