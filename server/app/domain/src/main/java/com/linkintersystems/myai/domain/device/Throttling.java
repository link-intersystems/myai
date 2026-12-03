package com.linkintersystems.myai.domain.device;

import java.util.Objects;
import java.util.Set;

public record Throttling(Set<ThrottleReason> reasons) {

    public static final Throttling NONE = new Throttling(Set.of());

    public Throttling {
        reasons = Set.copyOf(Objects.requireNonNull(reasons, "reasons"));
    }

    public boolean throttled() {
        return !reasons.isEmpty();
    }
}
