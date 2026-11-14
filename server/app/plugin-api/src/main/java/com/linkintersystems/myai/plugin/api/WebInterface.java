package com.linkintersystems.myai.plugin.api;

import java.util.Optional;

public interface WebInterface {

    Optional<String> webInterfacePath(LlmServiceConfig config);
}
