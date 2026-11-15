package com.linkintersystems.myai.domain.image;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

public record ImageUpdateSettings(boolean enabled, Duration interval, Optional<Instant> switchedOnAt) {

    private static final Duration MIN_INTERVAL = Duration.ofHours(1);
    private static final Duration MAX_INTERVAL = Duration.ofDays(7);

    public static final ImageUpdateSettings DEFAULTS = new ImageUpdateSettings(true, Duration.ofDays(1), Optional.empty());

    public ImageUpdateSettings {
        Objects.requireNonNull(interval, "interval");
        Objects.requireNonNull(switchedOnAt, "switchedOnAt");
        if (interval.compareTo(MIN_INTERVAL) < 0 || interval.compareTo(MAX_INTERVAL) > 0) {
            throw new IllegalArgumentException("Image versions are checked every 1 to 168 hours");
        }
    }

    public ImageUpdateSettings changed(boolean newlyEnabled, Duration newInterval, Instant now) {
        Objects.requireNonNull(now, "now");
        boolean switchedOn = newlyEnabled && !enabled;
        return new ImageUpdateSettings(newlyEnabled, newInterval, switchedOn ? Optional.of(now) : switchedOnAt);
    }

    public long intervalHours() {
        return interval.toHours();
    }
}
