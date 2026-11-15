package com.linkintersystems.myai.port.in.router;

import com.linkintersystems.myai.domain.routing.RoutingStrategyTypeId;
import java.util.Objects;

public record RoutingStrategyTypeView(RoutingStrategyTypeId id, String displayName) {

    public RoutingStrategyTypeView {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(displayName, "displayName");
    }
}
