package com.linkintersystems.myai.port.out.service;

import com.linkintersystems.myai.domain.service.LlmServiceId;
import java.util.Map;

public interface SecretStorePort {

    Map<String, String> secretsOf(LlmServiceId service);

    void replace(LlmServiceId service, Map<String, String> secrets);

    void delete(LlmServiceId service);
}
