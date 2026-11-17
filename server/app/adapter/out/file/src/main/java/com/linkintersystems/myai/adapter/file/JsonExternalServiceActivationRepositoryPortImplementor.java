package com.linkintersystems.myai.adapter.file;

import com.fasterxml.jackson.core.type.TypeReference;
import com.linkintersystems.myai.domain.service.InactiveExternalServices;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.port.out.service.ExternalServiceActivationRepositoryPort;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

public final class JsonExternalServiceActivationRepositoryPortImplementor implements ExternalServiceActivationRepositoryPort {

    private static final String FILE_NAME = "inactive-external-services.json";

    private final Path dataDirectory;

    public JsonExternalServiceActivationRepositoryPortImplementor(Path dataDirectory) {
        this.dataDirectory = Objects.requireNonNull(dataDirectory, "dataDirectory");
    }

    @Override
    public synchronized InactiveExternalServices load() {
        return new InactiveExternalServices(file().read().orElse(List.of()).stream().map(LlmServiceId::new)
                .collect(Collectors.toSet()));
    }

    @Override
    public synchronized void save(InactiveExternalServices inactive) {
        Objects.requireNonNull(inactive, "inactive");
        file().write(inactive.services().stream().map(LlmServiceId::value).sorted().toList());
    }

    private JsonFile<List<String>> file() {
        return new JsonFile<>(dataDirectory.resolve(FILE_NAME), new TypeReference<>() {
        });
    }
}
