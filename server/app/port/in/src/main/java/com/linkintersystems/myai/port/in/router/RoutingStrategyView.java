package com.linkintersystems.myai.port.in.router;

import com.linkintersystems.myai.domain.routing.RoutingStrategyTypeId;
import java.util.Objects;

public record RoutingStrategyView(RoutingStrategyTypeId id, String displayName, boolean active) {

    public RoutingStrategyView {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(displayName, "displayName");
    }
}
