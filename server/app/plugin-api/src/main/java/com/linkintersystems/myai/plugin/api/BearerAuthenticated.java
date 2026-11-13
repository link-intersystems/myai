package com.linkintersystems.myai.plugin.api;

import java.util.Optional;

public interface BearerAuthenticated {

    Optional<String> bearerToken(LlmServiceConfig config);
}
