package com.linkintersystems.myai.port.out.service;

import com.linkintersystems.myai.domain.service.LlmServiceId;
import java.util.HashMap;
import java.util.Map;

public class SecretStorePortMock implements SecretStorePort {

    private final Map<LlmServiceId, Map<String, String>> secrets = new HashMap<>();

    @Override
    public Map<String, String> secretsOf(LlmServiceId service) {
        return secrets.getOrDefault(service, Map.of());
    }

    @Override
    public void replace(LlmServiceId service, Map<String, String> secrets) {
        this.secrets.put(service, Map.copyOf(secrets));
    }

    @Override
    public void delete(LlmServiceId service) {
        secrets.remove(service);
    }
}
