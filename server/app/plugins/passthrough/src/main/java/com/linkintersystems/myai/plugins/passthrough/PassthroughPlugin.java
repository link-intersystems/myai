package com.linkintersystems.myai.plugins.passthrough;

import com.linkintersystems.myai.plugin.api.RoutingPlugin;
import com.linkintersystems.myai.plugin.api.RoutingStrategyType;
import java.util.List;

public final class PassthroughPlugin implements RoutingPlugin {

    @Override
    public List<RoutingStrategyType> routingStrategyTypes() {
        return List.of(new PassthroughStrategyType());
    }
}
