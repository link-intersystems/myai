package com.linkintersystems.myai.plugin.api;

import java.net.URI;

public interface ExternalLlmServiceType extends LlmServiceType {

    URI endpoint(LlmServiceConfig config);
}
