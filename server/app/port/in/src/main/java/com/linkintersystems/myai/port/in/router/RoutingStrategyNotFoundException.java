package com.linkintersystems.myai.port.in.router;

import com.linkintersystems.myai.domain.routing.RoutingStrategyId;

public class RoutingStrategyNotFoundException extends RuntimeException {

    public RoutingStrategyNotFoundException(RoutingStrategyId id) {
        super("There is no routing strategy " + id);
    }
}
