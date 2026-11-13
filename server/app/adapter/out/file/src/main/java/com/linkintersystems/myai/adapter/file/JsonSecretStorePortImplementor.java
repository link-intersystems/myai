package com.linkintersystems.myai.adapter.file;

import com.fasterxml.jackson.core.type.TypeReference;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.port.out.service.SecretStorePort;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

public final class JsonSecretStorePortImplementor implements SecretStorePort {

    private static final String DIRECTORY = "secrets";
    private static final String FILE_NAME = "llm-service-secrets.json";
    private static final Set<PosixFilePermission> OWNER_ONLY_FILE = PosixFilePermissions.fromString("rw-------");
    private static final Set<PosixFilePermission> OWNER_ONLY_DIRECTORY = PosixFilePermissions.fromString("rwx------");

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
        createOwnerOnlyDirectory();
        file().write(all);
    }

    private void createOwnerOnlyDirectory() {
        Path directory = dataDirectory.resolve(DIRECTORY);
        try {
            if (!Files.isDirectory(directory)) {
                Files.createDirectories(directory, PosixFilePermissions.asFileAttribute(OWNER_ONLY_DIRECTORY));
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot create " + directory, e);
        }
    }

    private JsonFile<Map<String, Map<String, String>>> file() {
        return new JsonFile<>(dataDirectory.resolve(DIRECTORY).resolve(FILE_NAME), new TypeReference<>() {
        }, PosixFilePermissions.asFileAttribute(OWNER_ONLY_FILE));
    }
}
