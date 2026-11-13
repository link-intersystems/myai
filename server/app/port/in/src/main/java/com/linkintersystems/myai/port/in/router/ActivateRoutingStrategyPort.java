package com.linkintersystems.myai.port.in.router;

import com.linkintersystems.myai.domain.routing.RoutingStrategyTypeId;

public interface ActivateRoutingStrategyPort {

    void activate(RoutingStrategyTypeId strategy);
}
