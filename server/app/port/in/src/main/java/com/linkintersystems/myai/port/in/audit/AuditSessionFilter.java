package com.linkintersystems.myai.port.in.audit;

import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;

public record AuditSessionFilter(Optional<String> user, Optional<String> agent, Optional<LocalDate> since) {

    public static final AuditSessionFilter NONE = new AuditSessionFilter(Optional.empty(), Optional.empty(), Optional.empty());

    public AuditSessionFilter {
        Objects.requireNonNull(user, "user");
        Objects.requireNonNull(agent, "agent");
        Objects.requireNonNull(since, "since");
    }
}
