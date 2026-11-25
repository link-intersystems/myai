package com.linkintersystems.myai.port.out.audit;

import com.linkintersystems.myai.domain.audit.AuditSession;
import com.linkintersystems.myai.domain.audit.AuditSessionId;
import com.linkintersystems.myai.domain.audit.RecordedExchange;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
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
    public void delete(Collection<AuditSessionId> ids) {
        ids.forEach(id -> {
            sessions.remove(id);
            exchanges.keySet().removeIf(key -> key.startsWith(id + "/"));
        });
    }

    @Override
    public void export(Collection<AuditSessionId> ids, OutputStream out) throws IOException {
        for (AuditSessionId id : ids) {
            out.write((id + "\n").getBytes(StandardCharsets.UTF_8));
        }
    }

    @Override
    public long storedBytes(AuditSessionId id) {
        return exchanges.entrySet().stream().filter(entry -> entry.getKey().startsWith(id + "/"))
                .mapToLong(entry -> entry.getValue().requestBody().length + entry.getValue().responseBody().length)
                .sum();
    }

    public int size() {
        return sessions.size();
    }

    private String key(AuditSessionId id, int thread) {
        return id + "/" + thread;
    }
}
