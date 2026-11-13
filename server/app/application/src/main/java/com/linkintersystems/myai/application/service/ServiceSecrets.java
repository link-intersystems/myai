package com.linkintersystems.myai.application.service;

import com.linkintersystems.myai.plugin.api.Secret;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

final class ServiceSecrets {

    Map<String, Secret> redacted(Map<String, String> stored) {
        Map<String, Secret> secrets = new LinkedHashMap<>();
        stored.keySet().forEach(key -> secrets.put(key, Secret.REDACTED));
        return secrets;
    }

    Map<String, String> afterSave(Map<String, Secret> saved, Map<String, String> stored) {
        Map<String, String> secrets = new LinkedHashMap<>();
        saved.forEach((key, secret) -> valueAfterSave(key, secret, stored)
                .ifPresent(value -> secrets.put(key, value)));
        return secrets;
    }

    Map<String, String> revealed(Map<String, Secret> secrets) {
        Map<String, String> values = new LinkedHashMap<>();
        secrets.forEach((key, secret) -> values.put(key, secret.reveal()));
        return values;
    }

    private Optional<String> valueAfterSave(String key, Secret secret, Map<String, String> stored) {
        return secret.isRedacted() ? Optional.ofNullable(stored.get(key)) : Optional.of(secret.reveal());
    }
}
