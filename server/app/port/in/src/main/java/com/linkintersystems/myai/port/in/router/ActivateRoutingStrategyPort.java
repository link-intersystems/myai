package com.linkintersystems.myai.port.in.router;

import com.linkintersystems.myai.domain.routing.RoutingStrategyId;

public interface ActivateRoutingStrategyPort {

    void activate(RoutingStrategyId strategy);

    void deactivate();
}
