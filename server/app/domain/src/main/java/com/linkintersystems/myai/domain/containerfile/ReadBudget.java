package com.linkintersystems.myai.domain.containerfile;

import java.time.Duration;
import java.util.Objects;

public record ReadBudget(Duration time, long bytes) {

    private static final long MEGABYTE = 1024L * 1024;
    private static final Duration MIN_TIME = Duration.ofSeconds(1);
    private static final Duration MAX_TIME = Duration.ofSeconds(300);
    private static final long MIN_BYTES = 16 * MEGABYTE;
    private static final long MAX_BYTES = 102_400 * MEGABYTE;

    public ReadBudget {
        Objects.requireNonNull(time, "time");
        if (time.compareTo(MIN_TIME) < 0 || time.compareTo(MAX_TIME) > 0) {
            throw new IllegalArgumentException("The read budget is 1 to 300 seconds");
        }
        if (bytes < MIN_BYTES || bytes > MAX_BYTES) {
            throw new IllegalArgumentException("The read budget is 16 to 102400 MB");
        }
    }

    public long megabytes() {
        return bytes / MEGABYTE;
    }
}
