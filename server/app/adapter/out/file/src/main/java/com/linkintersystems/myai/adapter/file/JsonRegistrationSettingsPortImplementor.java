package com.linkintersystems.myai.adapter.file;

import com.fasterxml.jackson.core.type.TypeReference;
import com.linkintersystems.myai.domain.user.RegistrationMode;
import com.linkintersystems.myai.port.out.user.RegistrationSettingsPort;
import java.nio.file.Path;
import java.util.Map;
import java.util.Objects;

public final class JsonRegistrationSettingsPortImplementor implements RegistrationSettingsPort {

    private static final String FILE_NAME = "registration.json";
    private static final String MODE = "mode";

    private final Path dataDirectory;

    public JsonRegistrationSettingsPortImplementor(Path dataDirectory) {
        this.dataDirectory = Objects.requireNonNull(dataDirectory, "dataDirectory");
    }

    @Override
    public synchronized RegistrationMode mode() {
        return file().read().map(settings -> settings.get(MODE)).map(RegistrationMode::valueOf).orElse(RegistrationMode.DISABLED);
    }

    @Override
    public synchronized void save(RegistrationMode mode) {
        file().write(Map.of(MODE, mode.name()));
    }

    private JsonFile<Map<String, String>> file() {
        return new JsonFile<>(dataDirectory.resolve(FILE_NAME), new TypeReference<>() {
        });
    }
}
