package com.linkintersystems.myai.adapter.file;

import com.fasterxml.jackson.core.type.TypeReference;
import com.linkintersystems.myai.domain.modelmanager.ModelManagerSwitches;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.port.out.modelmanager.ModelManagerSwitchRepositoryPort;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

public final class JsonModelManagerSwitchRepositoryPortImplementor implements ModelManagerSwitchRepositoryPort {

    private static final String FILE_NAME = "model-manager.json";

    private final Path dataDirectory;

    public JsonModelManagerSwitchRepositoryPortImplementor(Path dataDirectory) {
        this.dataDirectory = Objects.requireNonNull(dataDirectory, "dataDirectory");
    }

    @Override
    public synchronized ModelManagerSwitches load() {
        return file().read().map(this::switchesOf).orElse(ModelManagerSwitches.ALL_ON);
    }

    @Override
    public synchronized void save(ModelManagerSwitches switches) {
        file().write(new StoredSwitches(switches.switchedOff().stream().map(LlmServiceId::value).sorted().toList()));
    }

    private ModelManagerSwitches switchesOf(StoredSwitches stored) {
        return new ModelManagerSwitches(Objects.requireNonNullElse(stored.switchedOff(), List.<String>of()).stream()
                .map(LlmServiceId::new).collect(Collectors.toUnmodifiableSet()));
    }

    private JsonFile<StoredSwitches> file() {
        return new JsonFile<>(dataDirectory.resolve(FILE_NAME), new TypeReference<>() {
        });
    }

    private record StoredSwitches(List<String> switchedOff) {
    }
}
