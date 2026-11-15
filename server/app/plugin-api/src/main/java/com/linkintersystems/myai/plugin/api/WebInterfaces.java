package com.linkintersystems.myai.plugin.api;

import java.util.List;

public interface WebInterfaces {

    List<WebInterfaceDefinition> webInterfaces();

    default List<WebInterfaceDefinition> webInterfaces(LlmServiceConfig config) {
        return webInterfaces();
    }
}
