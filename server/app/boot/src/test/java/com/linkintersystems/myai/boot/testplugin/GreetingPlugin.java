package com.linkintersystems.myai.boot.testplugin;

import com.linkintersystems.myai.plugin.api.LlmServiceType;
import com.linkintersystems.myai.plugin.api.MyaiPlugin;
import com.linkintersystems.myai.plugin.api.RoutingStrategyType;
import java.util.List;

public final class GreetingPlugin implements MyaiPlugin {

    @Override
    public List<LlmServiceType> llmServiceTypes() {
        return List.of(new GreetingServiceType());
    }

    @Override
    public List<RoutingStrategyType> routingStrategyTypes() {
        return List.of(new GreetingRoutingStrategyType());
    }

    @Override
    public List<String> assets() {
        return List.of("greeting.css");
    }
}
