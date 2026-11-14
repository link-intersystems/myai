package com.linkintersystems.myai.adapter.file;

import com.fasterxml.jackson.core.type.TypeReference;
import com.linkintersystems.myai.port.out.user.RouterAccessSettingsPort;
import java.nio.file.Path;
import java.util.Map;
import java.util.Objects;

public final class JsonRouterAccessSettingsPortImplementor implements RouterAccessSettingsPort {

    private static final String FILE_NAME = "router-access.json";
    private static final String ANONYMOUS = "anonymous";

    private final Path dataDirectory;

    public JsonRouterAccessSettingsPortImplementor(Path dataDirectory) {
        this.dataDirectory = Objects.requireNonNull(dataDirectory, "dataDirectory");
    }

    @Override
    public synchronized boolean anonymousAllowed() {
        return file().read().map(settings -> Boolean.TRUE.equals(settings.get(ANONYMOUS))).orElse(false);
    }

    @Override
    public synchronized void save(boolean anonymousAllowed) {
        file().write(Map.of(ANONYMOUS, anonymousAllowed));
    }

    private JsonFile<Map<String, Boolean>> file() {
        return new JsonFile<>(dataDirectory.resolve(FILE_NAME), new TypeReference<>() {
        });
    }
}
