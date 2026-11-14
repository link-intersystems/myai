package com.linkintersystems.myai.adapter.file;

import com.fasterxml.jackson.core.type.TypeReference;
import com.linkintersystems.myai.port.out.service.WebInterfaceSettingsPort;
import java.nio.file.Path;
import java.util.Map;
import java.util.Objects;

public final class JsonWebInterfaceSettingsPortImplementor implements WebInterfaceSettingsPort {

    private static final String FILE_NAME = "web-interfaces.json";
    private static final String FRAMED = "framed";

    private final Path dataDirectory;

    public JsonWebInterfaceSettingsPortImplementor(Path dataDirectory) {
        this.dataDirectory = Objects.requireNonNull(dataDirectory, "dataDirectory");
    }

    @Override
    public synchronized boolean framed() {
        return file().read().map(settings -> !Boolean.FALSE.equals(settings.get(FRAMED))).orElse(true);
    }

    @Override
    public synchronized void save(boolean framed) {
        file().write(Map.of(FRAMED, framed));
    }

    private JsonFile<Map<String, Boolean>> file() {
        return new JsonFile<>(dataDirectory.resolve(FILE_NAME), new TypeReference<>() {
        });
    }
}
