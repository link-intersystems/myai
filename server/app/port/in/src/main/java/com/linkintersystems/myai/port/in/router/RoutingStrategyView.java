package com.linkintersystems.myai.port.in.router;

import com.linkintersystems.myai.domain.routing.RoutingStrategyId;
import com.linkintersystems.myai.domain.routing.RoutingStrategyName;
import com.linkintersystems.myai.domain.routing.RoutingStrategyTypeId;
import java.util.Objects;
import java.util.Optional;

public record RoutingStrategyView(RoutingStrategyId id, RoutingStrategyName name, RoutingStrategyTypeId type,
        Optional<String> typeDisplayName, boolean active) {

    public RoutingStrategyView {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(typeDisplayName, "typeDisplayName");
    }

    public boolean isUnknownType() {
        return typeDisplayName.isEmpty();
    }
}
