package com.linkintersystems.myai.application.service;

import com.linkintersystems.myai.domain.device.LlmDevice;
import com.linkintersystems.myai.domain.service.LlmService;
import com.linkintersystems.myai.plugin.api.LlmServiceConfig;
import com.linkintersystems.myai.plugin.api.Secret;
import com.linkintersystems.myai.plugin.api.Settings;
import com.linkintersystems.myai.port.out.service.SecretStorePort;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

final class LlmServiceConfigs {

    private final SecretStorePort secrets;

    LlmServiceConfigs(SecretStorePort secrets) {
        this.secrets = Objects.requireNonNull(secrets, "secrets");
    }

    LlmServiceConfig forPage(LlmService service, List<LlmDevice> found) {
        return config(service, found, new ServiceSecrets().redacted(secrets.secretsOf(service.id())));
    }

    LlmServiceConfig forContainer(LlmService service, List<LlmDevice> found) {
        Map<String, Secret> revealed = new LinkedHashMap<>();
        secrets.secretsOf(service.id()).forEach((key, value) -> revealed.put(key, new Secret(value)));
        return config(service, found, revealed);
    }

    private LlmServiceConfig config(LlmService service, List<LlmDevice> found, Map<String, Secret> serviceSecrets) {
        return new LlmServiceConfig(service.id().value(), service.name().value(),
                new Settings(service.settings(), serviceSecrets), new PluginDevices().assigned(service.devices(), found));
    }
}
