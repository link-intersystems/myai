package com.linkintersystems.myai.port.in.router;

import com.linkintersystems.myai.domain.routing.RoutingStrategyId;

public interface EditRoutingStrategyPort {

    RoutingStrategyEditor editor(RoutingStrategyId id);

    StrategyEditOutcome submit(RoutingStrategyId id, RoutingStrategyChanges changes);
}
