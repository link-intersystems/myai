package com.linkintersystems.myai.port.in.audit;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

public record AuditSessionDetail(AuditSessionSummary summary, Optional<String> clientSessionId, List<ThreadView> threads) {

    public AuditSessionDetail {
        Objects.requireNonNull(summary, "summary");
        Objects.requireNonNull(clientSessionId, "clientSessionId");
        threads = List.copyOf(Objects.requireNonNull(threads, "threads"));
    }
}
