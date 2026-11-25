package com.linkintersystems.myai.port.in.audit;

import java.time.Instant;
import java.util.Objects;

public record AuditDeletion(Instant cutoff, int sessions) {

    public AuditDeletion {
        Objects.requireNonNull(cutoff, "cutoff");
    }
}
