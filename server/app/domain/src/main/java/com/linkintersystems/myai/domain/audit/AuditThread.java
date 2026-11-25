package com.linkintersystems.myai.domain.audit;

import java.util.Objects;
import java.util.Optional;

public record AuditThread(int number, Optional<String> clientThreadId) {

    public AuditThread {
        Objects.requireNonNull(clientThreadId, "clientThreadId");
        if (number < 1) {
            throw new IllegalArgumentException("Threads are numbered from 1: " + number);
        }
    }
}
