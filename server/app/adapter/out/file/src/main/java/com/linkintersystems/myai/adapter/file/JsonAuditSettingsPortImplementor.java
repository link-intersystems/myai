package com.linkintersystems.myai.adapter.file;

import com.fasterxml.jackson.core.type.TypeReference;
import com.linkintersystems.myai.port.out.audit.AuditSettingsPort;
import java.nio.file.Path;
import java.util.Map;
import java.util.Objects;

public final class JsonAuditSettingsPortImplementor implements AuditSettingsPort {

    private static final String FILE_NAME = "audit-settings.json";
    private static final String ENABLED = "enabled";

    private final Path dataDirectory;

    public JsonAuditSettingsPortImplementor(Path dataDirectory) {
        this.dataDirectory = Objects.requireNonNull(dataDirectory, "dataDirectory");
    }

    @Override
    public synchronized boolean enabled() {
        return file().read().map(settings -> Boolean.TRUE.equals(settings.get(ENABLED))).orElse(false);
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
