package com.linkintersystems.myai.adapter.web;

import com.linkintersystems.myai.port.in.audit.AuditSessionSummary;
import java.util.Objects;

public record AuditSessionRow(AuditSessionSummary summary) {

    public AuditSessionRow {
        Objects.requireNonNull(summary, "summary");
    }

    public String size() {
        return new FileSize(summary.storedBytes()).text();
    }
}
