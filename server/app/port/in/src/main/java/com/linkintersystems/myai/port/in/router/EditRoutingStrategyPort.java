package com.linkintersystems.myai.port.in.router;

import com.linkintersystems.myai.domain.routing.RoutingStrategyTypeId;
import java.util.List;
import java.util.Map;

public interface EditRoutingStrategyPort {

    RoutingStrategyEditor editor(RoutingStrategyTypeId id);

    StrategyEditOutcome submit(RoutingStrategyTypeId id, Map<String, List<String>> form);
}
