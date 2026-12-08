package com.linkintersystems.myai.application.router;

import com.linkintersystems.myai.domain.routing.EffortOverride;
import com.linkintersystems.myai.plugin.api.Effort;
import java.util.Objects;
import java.util.Optional;

final class Efforts {

    Optional<Effort> effective(EffortOverride strategyWide, Optional<Effort> routes) {
        Objects.requireNonNull(strategyWide, "strategyWide");
        Objects.requireNonNull(routes, "routes");
        return of(strategyWide).or(() -> routes);
    }

    private Optional<Effort> of(EffortOverride override) {
        return switch (override) {
            case NONE -> Optional.empty();
            case OFF -> Optional.of(Effort.OFF);
            case LOW -> Optional.of(Effort.LOW);
            case MEDIUM -> Optional.of(Effort.MEDIUM);
            case HIGH -> Optional.of(Effort.HIGH);
            case MAX -> Optional.of(Effort.MAX);
        };
    }
}
