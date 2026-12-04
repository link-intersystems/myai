package com.linkintersystems.myai.adapter.file;

import com.fasterxml.jackson.core.type.TypeReference;
import com.linkintersystems.myai.port.out.throughput.ThroughputSettingsRepositoryPort;
import java.nio.file.Path;
import java.util.Map;
import java.util.Objects;

public final class JsonThroughputSettingsRepositoryPortImplementor implements ThroughputSettingsRepositoryPort {

    private static final String FILE_NAME = "throughput-settings.json";
    private static final String ENABLED = "enabled";

    private final Path dataDirectory;

    public JsonThroughputSettingsRepositoryPortImplementor(Path dataDirectory) {
        this.dataDirectory = Objects.requireNonNull(dataDirectory, "dataDirectory");
    }

    @Override
    public synchronized boolean enabled() {
        return file().read().map(settings -> !Boolean.FALSE.equals(settings.get(ENABLED))).orElse(true);
    }

    @Override
    public synchronized void save(boolean enabled) {
        file().write(Map.of(ENABLED, enabled));
    }

    private JsonFile<Map<String, Boolean>> file() {
        return new JsonFile<>(dataDirectory.resolve(FILE_NAME), new TypeReference<>() {
        });
    }
}
