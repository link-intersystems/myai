package com.linkintersystems.myai.application.backup;

import com.linkintersystems.myai.domain.routing.RouterSettings;
import com.linkintersystems.myai.domain.routing.RoutingStrategyConfig;
import java.util.Objects;

final class RestoredRouting {

    private final RouterSettings current;

    RestoredRouting(RouterSettings current) {
        this.current = Objects.requireNonNull(current, "current");
    }

    RouterSettings with(RouterSettings restored) {
        Objects.requireNonNull(restored, "restored");
        RouterSettings merged = current;
        for (RoutingStrategyConfig strategy : restored.strategies()) {
            merged = merged.with(strategy);
        }
        return restored.activeStrategy().map(merged::activated).orElse(merged);
    }
}
