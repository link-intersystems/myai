package com.linkintersystems.myai.domain.user;

import java.time.Duration;
import java.util.Objects;

public record RememberMeSettings(boolean enabled, Duration duration, boolean renewOnUse) {

    public static final Duration SHORTEST = Duration.ofDays(1);
    public static final Duration LONGEST = Duration.ofDays(365);

    public RememberMeSettings {
        Objects.requireNonNull(duration, "duration");
        if (duration.compareTo(SHORTEST) < 0 || duration.compareTo(LONGEST) > 0) {
            throw new IllegalArgumentException("Remember me lasts 1 to 365 days");
        }
    }
}
