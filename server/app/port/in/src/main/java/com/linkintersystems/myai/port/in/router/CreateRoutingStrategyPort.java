package com.linkintersystems.myai.port.in.router;

import com.linkintersystems.myai.domain.routing.RoutingStrategyId;
import com.linkintersystems.myai.domain.routing.RoutingStrategyName;
import com.linkintersystems.myai.domain.routing.RoutingStrategyTypeId;

public interface CreateRoutingStrategyPort {

    RoutingStrategyId create(RoutingStrategyTypeId type, RoutingStrategyName name);
}
