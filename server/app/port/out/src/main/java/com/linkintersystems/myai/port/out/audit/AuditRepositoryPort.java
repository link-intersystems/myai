package com.linkintersystems.myai.port.out.audit;

import com.linkintersystems.myai.domain.audit.AuditSession;
import com.linkintersystems.myai.domain.audit.AuditSessionId;
import com.linkintersystems.myai.domain.audit.RecordedExchange;
import java.io.IOException;
import java.io.OutputStream;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AuditRepositoryPort {

    List<AuditSession> sessions();

    Optional<AuditSession> session(AuditSessionId id);

    void save(AuditSession session);

    Optional<RecordedExchange> latestExchange(AuditSessionId id, int thread);

    void saveLatestExchange(AuditSessionId id, int thread, RecordedExchange exchange);

    void delete(Collection<AuditSessionId> ids);

    long storedBytes(AuditSessionId id);

    void export(Collection<AuditSessionId> ids, OutputStream out) throws IOException;
}
