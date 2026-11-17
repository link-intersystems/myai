package com.linkintersystems.myai.plugin.api;

import java.util.List;

public interface MyaiPlugin {

    String API_VERSION = "1.10";

    default List<LlmServiceType> llmServiceTypes() {
        return List.of();
    }

    default List<RoutingStrategyType> routingStrategyTypes() {
        return List.of();
    }

    default List<String> assets() {
        return List.of();
    }
}
