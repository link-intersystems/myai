package com.linkintersystems.myai.port.in.audit;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

public record AuditSessionSummary(String id, String agent, String caller, Instant started, Instant lastActivity,
        int requests, List<String> models, long storedBytes) {

    public AuditSessionSummary {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(agent, "agent");
        Objects.requireNonNull(caller, "caller");
        Objects.requireNonNull(started, "started");
        Objects.requireNonNull(lastActivity, "lastActivity");
        models = List.copyOf(Objects.requireNonNull(models, "models"));
    }
}
