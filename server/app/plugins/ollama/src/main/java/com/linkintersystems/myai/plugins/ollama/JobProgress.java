package com.linkintersystems.myai.plugins.ollama;

import java.util.Locale;
import java.util.Objects;

public record JobProgress(String status, long completed, long total, boolean failed) {

    private static final double GIGABYTE = 1024.0 * 1024 * 1024;

    public JobProgress {
        Objects.requireNonNull(status, "status");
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
        return String.format(Locale.ROOT, "%.1f / %.1f GB", completed / GIGABYTE, total / GIGABYTE);
    }
}
