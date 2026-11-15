package com.linkintersystems.myai.application.service;

import com.linkintersystems.myai.plugin.api.BearerAuthenticated;
import com.linkintersystems.myai.plugin.api.LlmServiceConfig;
import com.linkintersystems.myai.plugin.api.LlmServiceType;
import java.util.Map;

final class ServiceCredentials {

    Map<String, String> headersFor(LlmServiceType type, LlmServiceConfig config) {
        if (type instanceof BearerAuthenticated authenticated) {
            return authenticated.bearerToken(config)
                    .map(token -> Map.of("Authorization", "Bearer " + token))
                    .orElse(Map.of());
        }
        return Map.of();
    }
}
