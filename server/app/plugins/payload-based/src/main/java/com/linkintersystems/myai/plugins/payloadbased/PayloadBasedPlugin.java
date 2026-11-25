package com.linkintersystems.myai.plugins.payloadbased;

import com.linkintersystems.myai.plugin.api.RoutingPlugin;
import com.linkintersystems.myai.plugin.api.RoutingStrategyType;
import java.util.List;

public final class PayloadBasedPlugin implements RoutingPlugin {

    @Override
    public List<RoutingStrategyType> routingStrategyTypes() {
        return List.of(new PayloadBasedStrategyType());
    }
}
