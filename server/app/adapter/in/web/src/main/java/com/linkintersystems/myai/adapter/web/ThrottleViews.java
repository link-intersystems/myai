package com.linkintersystems.myai.adapter.web;

import com.linkintersystems.myai.domain.device.ThrottleReason;
import com.linkintersystems.myai.domain.device.Throttling;
import java.util.Optional;
import java.util.stream.Collectors;

final class ThrottleViews {

    ThrottleView of(Optional<Throttling> throttling) {
        return throttling.map(this::known).orElseGet(() -> new ThrottleView("unknown", ""));
    }

    private ThrottleView known(Throttling throttling) {
        if (!throttling.throttled()) {
            return new ThrottleView("unthrottled", "Not throttled");
        }
        return new ThrottleView("throttled", "Throttled: " + throttling.reasons().stream().sorted().map(this::reason)
                .collect(Collectors.joining(", ")));
    }

    private String reason(ThrottleReason reason) {
        return switch (reason) {
            case POWER_LIMIT -> "power limit reached";
            case THERMAL_LIMIT -> "critical temperature reached";
        };
    }
}
