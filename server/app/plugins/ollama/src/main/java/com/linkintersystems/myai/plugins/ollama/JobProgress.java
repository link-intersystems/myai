package com.linkintersystems.myai.plugins.ollama;

import java.util.Objects;

public record JobProgress(String status, long completed, long total, boolean failed, ProgressUnit unit) {

    public JobProgress {
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(unit, "unit");
    }

    JobProgress(String status, long completed, long total, boolean failed) {
        this(status, completed, total, failed, ProgressUnit.BYTES);
    }

    JobProgress(String status) {
        this(status, 0, 0, false);
    }

    public boolean hasSize() {
        return total > 0;
    }

    public long percent() {
        return hasSize() ? Math.min(100, 100 * completed / total) : 0;
    }

    public String size() {
        return unit.format(completed, total);
    }
}
