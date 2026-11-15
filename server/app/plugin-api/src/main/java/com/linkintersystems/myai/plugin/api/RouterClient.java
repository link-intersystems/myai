package com.linkintersystems.myai.plugin.api;

import java.util.Map;

public interface RouterClient {

    Map<String, String> routerEnvironment(LlmServiceConfig config, RouterAccess access);
}
