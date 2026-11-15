package com.linkintersystems.myai.adapter.file;

import com.fasterxml.jackson.core.type.TypeReference;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.port.out.service.LlmServiceRunStatePort;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

public final class JsonLlmServiceRunStatePortImplementor implements LlmServiceRunStatePort {

    private static final String FILE_NAME = "running-services.json";

    private final Path dataDirectory;

    public JsonLlmServiceRunStatePortImplementor(Path dataDirectory) {
        this.dataDirectory = Objects.requireNonNull(dataDirectory, "dataDirectory");
    }

    @Override
    public synchronized Set<LlmServiceId> running() {
        return Set.copyOf(stored());
    }

    @Override
    public synchronized void markRunning(LlmServiceId service) {
        Set<LlmServiceId> running = stored();
        if (running.add(Objects.requireNonNull(service, "service"))) {
            save(running);
        }
    }

    @Override
    public synchronized void markStopped(LlmServiceId service) {
        Set<LlmServiceId> running = stored();
        if (running.remove(Objects.requireNonNull(service, "service"))) {
            save(running);
        }
    }

    private Set<LlmServiceId> stored() {
        return file().read().orElse(List.of()).stream().map(LlmServiceId::new)
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private void save(Set<LlmServiceId> running) {
        file().write(running.stream().map(LlmServiceId::value).toList());
    }

    private JsonFile<List<String>> file() {
        return new JsonFile<>(dataDirectory.resolve(FILE_NAME), new TypeReference<>() {
        });
    }
}
