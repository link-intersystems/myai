package com.linkintersystems.myai.port.in.profile;

import com.linkintersystems.myai.domain.routing.RoutingStrategyId;
import com.linkintersystems.myai.domain.routing.RoutingStrategyName;
import java.util.Objects;

public record LlmProfileStrategyOption(RoutingStrategyId id, RoutingStrategyName name) {

    public LlmProfileStrategyOption {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(name, "name");
    }
}
