package com.linkintersystems.myai.port.in.router;

import com.linkintersystems.myai.domain.routing.RoutingStrategyName;

public class RoutingStrategyNameTakenException extends RuntimeException {

    public RoutingStrategyNameTakenException(RoutingStrategyName name) {
        super("Another routing strategy is already named " + name);
    }
}
