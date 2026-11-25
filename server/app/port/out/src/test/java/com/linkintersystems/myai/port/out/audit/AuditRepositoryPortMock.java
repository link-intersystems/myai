package com.linkintersystems.myai.port.out.audit;

import com.linkintersystems.myai.domain.audit.AuditSession;
import com.linkintersystems.myai.domain.audit.AuditSessionId;
import com.linkintersystems.myai.domain.audit.RecordedExchange;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

public class AuditRepositoryPortMock implements AuditRepositoryPort {

    private final Map<AuditSessionId, AuditSession> sessions = new ConcurrentHashMap<>();
    private final Map<String, RecordedExchange> exchanges = new ConcurrentHashMap<>();

    @Override
    public List<AuditSession> sessions() {
        return new ArrayList<>(sessions.values());
    }

    @Override
    public Optional<AuditSession> session(AuditSessionId id) {
        return Optional.ofNullable(sessions.get(id));
    }

    @Override
    public void save(AuditSession session) {
        sessions.put(session.id(), session);
    }

    @Override
    public Optional<RecordedExchange> latestExchange(AuditSessionId id, int thread) {
        return Optional.ofNullable(exchanges.get(key(id, thread)));
    }

    @Override
    public void saveLatestExchange(AuditSessionId id, int thread, RecordedExchange exchange) {
        exchanges.put(key(id, thread), exchange);
    }

    @Override
    public int deleteLastActiveBefore(Instant cutoff) {
        List<AuditSession> old = sessions.values().stream().filter(session -> session.lastActivity().isBefore(cutoff)).toList();
        old.forEach(session -> {
            sessions.remove(session.id());
            exchanges.keySet().removeIf(key -> key.startsWith(session.id() + "/"));
        });
        return old.size();
    }

    public int size() {
        return sessions.size();
    }

    private String key(AuditSessionId id, int thread) {
        return id + "/" + thread;
    }
}
