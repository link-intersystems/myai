package com.linkintersystems.myai.plugin.api;

import java.util.List;

public non-sealed interface RoutingPlugin extends MyaiPlugin {

    List<RoutingStrategyType> routingStrategyTypes();
}
