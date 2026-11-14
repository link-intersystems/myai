package com.linkintersystems.myai.adapter.file;

import com.fasterxml.jackson.core.type.TypeReference;
import com.linkintersystems.myai.port.out.service.LlmServiceBindingSettingsPort;
import java.nio.file.Path;
import java.util.Map;
import java.util.Objects;

public final class JsonLlmServiceBindingSettingsPortImplementor implements LlmServiceBindingSettingsPort {

    private static final String FILE_NAME = "service-binding.json";
    private static final String BOUND = "bound";

    private final Path dataDirectory;

    public JsonLlmServiceBindingSettingsPortImplementor(Path dataDirectory) {
        this.dataDirectory = Objects.requireNonNull(dataDirectory, "dataDirectory");
    }

    @Override
    public synchronized boolean bound() {
        return file().read().map(settings -> !Boolean.FALSE.equals(settings.get(BOUND))).orElse(true);
    }

    @Override
    public synchronized void save(boolean bound) {
        file().write(Map.of(BOUND, bound));
    }

    private JsonFile<Map<String, Boolean>> file() {
        return new JsonFile<>(dataDirectory.resolve(FILE_NAME), new TypeReference<>() {
        });
    }
}
