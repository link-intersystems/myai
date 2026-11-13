package com.linkintersystems.myai.plugins.passthrough;

import com.linkintersystems.myai.plugin.api.MyaiPlugin;
import com.linkintersystems.myai.plugin.api.RoutingStrategyType;
import java.util.List;

public final class PassthroughPlugin implements MyaiPlugin {

    @Override
    public List<RoutingStrategyType> routingStrategyTypes() {
        return List.of(new PassthroughStrategyType());
    }
}
