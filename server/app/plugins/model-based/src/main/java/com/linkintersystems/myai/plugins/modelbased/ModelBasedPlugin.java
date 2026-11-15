package com.linkintersystems.myai.plugins.modelbased;

import com.linkintersystems.myai.plugin.api.MyaiPlugin;
import com.linkintersystems.myai.plugin.api.RoutingStrategyType;
import java.util.List;

public final class ModelBasedPlugin implements MyaiPlugin {

    @Override
    public List<RoutingStrategyType> routingStrategyTypes() {
        return List.of(new ModelBasedStrategyType());
    }
}
