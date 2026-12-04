package com.linkintersystems.myai.plugin.api;

import java.util.List;

public sealed interface MyaiPlugin permits LlmServicePlugin, RoutingPlugin, AgentPlugin {

    String API_VERSION = "1.14";

    default List<String> assets() {
        return List.of();
    }
}
