package com.linkintersystems.myai.boot.testplugin;

import com.linkintersystems.myai.plugin.api.RoutingPlugin;
import com.linkintersystems.myai.plugin.api.RoutingStrategyType;
import java.util.List;

public final class GreetingRoutingPlugin implements RoutingPlugin {

    @Override
    public List<RoutingStrategyType> routingStrategyTypes() {
        return List.of(new GreetingRoutingStrategyType());
    }
}
