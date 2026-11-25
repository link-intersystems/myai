package com.linkintersystems.myai.port.out.audit;

import com.linkintersystems.myai.domain.audit.AuditSession;
import com.linkintersystems.myai.domain.audit.AuditSessionId;
import com.linkintersystems.myai.domain.audit.RecordedExchange;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface AuditRepositoryPort {

    List<AuditSession> sessions();

    Optional<AuditSession> session(AuditSessionId id);

    void save(AuditSession session);

    Optional<RecordedExchange> latestExchange(AuditSessionId id, int thread);

    void saveLatestExchange(AuditSessionId id, int thread, RecordedExchange exchange);

    int deleteLastActiveBefore(Instant cutoff);
}
