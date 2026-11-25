package com.linkintersystems.myai.plugins.modelbased;

import com.linkintersystems.myai.plugin.api.RoutingPlugin;
import com.linkintersystems.myai.plugin.api.RoutingStrategyType;
import java.util.List;

public final class ModelBasedPlugin implements RoutingPlugin {

    @Override
    public List<RoutingStrategyType> routingStrategyTypes() {
        return List.of(new ModelBasedStrategyType());
    }
}
