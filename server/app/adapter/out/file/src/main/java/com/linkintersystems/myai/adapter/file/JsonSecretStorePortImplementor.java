package com.linkintersystems.myai.adapter.file;

import com.fasterxml.jackson.core.type.TypeReference;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.port.out.service.SecretStorePort;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

public final class JsonSecretStorePortImplementor implements SecretStorePort {

    private static final String DIRECTORY = "secrets";
    private static final String FILE_NAME = "llm-service-secrets.json";

    private final Path dataDirectory;

    public JsonSecretStorePortImplementor(Path dataDirectory) {
        this.dataDirectory = Objects.requireNonNull(dataDirectory, "dataDirectory");
    }

    @Override
    public synchronized Map<String, String> secretsOf(LlmServiceId service) {
        return all().getOrDefault(service.value(), Map.of());
    }

    @Override
    public synchronized void replace(LlmServiceId service, Map<String, String> secrets) {
        Map<String, Map<String, String>> all = new LinkedHashMap<>(all());
        if (secrets.isEmpty()) {
            all.remove(service.value());
        } else {
            all.put(service.value(), Map.copyOf(secrets));
        }
        store(all);
    }

    @Override
    public synchronized void delete(LlmServiceId service) {
        replace(service, Map.of());
    }

    private Map<String, Map<String, String>> all() {
        return file().read().orElse(Map.of());
    }

    private void store(Map<String, Map<String, String>> all) {
        directory().create();
        file().write(all);
    }

    private OwnerOnlyDirectory directory() {
        return new OwnerOnlyDirectory(dataDirectory.resolve(DIRECTORY));
    }

    private JsonFile<Map<String, Map<String, String>>> file() {
        OwnerOnlyDirectory directory = directory();
        return new JsonFile<>(directory.resolve(FILE_NAME), new TypeReference<>() {
        }, directory.fileAttribute());
    }
}
