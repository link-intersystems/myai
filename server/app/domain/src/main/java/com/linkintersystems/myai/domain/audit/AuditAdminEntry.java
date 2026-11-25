package com.linkintersystems.myai.domain.audit;

import java.time.Instant;
import java.util.Objects;

public record AuditAdminEntry(Instant at, String admin, String action) {

    public AuditAdminEntry {
        Objects.requireNonNull(at, "at");
        Objects.requireNonNull(admin, "admin");
        Objects.requireNonNull(action, "action");
    }
}
