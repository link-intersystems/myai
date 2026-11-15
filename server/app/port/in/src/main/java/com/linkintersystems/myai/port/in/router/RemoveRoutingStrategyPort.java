package com.linkintersystems.myai.port.in.router;

import com.linkintersystems.myai.domain.routing.RoutingStrategyId;

public interface RemoveRoutingStrategyPort {

    void remove(RoutingStrategyId strategy);
}
