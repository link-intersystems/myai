package com.linkintersystems.myai.adapter.file;

import com.fasterxml.jackson.core.type.TypeReference;
import com.linkintersystems.myai.domain.containerfile.ContainerFilesSettings;
import com.linkintersystems.myai.domain.containerfile.ReadBudget;
import com.linkintersystems.myai.port.out.container.ContainerFilesSettingsRepositoryPort;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Objects;

public final class JsonContainerFilesSettingsRepositoryPortImplementor implements ContainerFilesSettingsRepositoryPort {

    private static final String FILE_NAME = "container-files.json";
    private static final long KILOBYTE = 1024;

    private final Path dataDirectory;

    public JsonContainerFilesSettingsRepositoryPortImplementor(Path dataDirectory) {
        this.dataDirectory = Objects.requireNonNull(dataDirectory, "dataDirectory");
    }

    @Override
    public synchronized ContainerFilesSettings load() {
        return file().read().map(this::settingsOf).orElse(ContainerFilesSettings.DEFAULTS);
    }

    @Override
    public synchronized void save(ContainerFilesSettings settings) {
        file().write(new StoredSettings(settings.enabled(), settings.budget().time().toSeconds(),
                settings.budget().megabytes(), settings.previewKilobytes(), settings.maxEntries()));
    }

    private ContainerFilesSettings settingsOf(StoredSettings stored) {
        ContainerFilesSettings defaults = ContainerFilesSettings.DEFAULTS;
        ReadBudget budget = new ReadBudget(
                Duration.ofSeconds(Objects.requireNonNullElse(stored.budgetSeconds(), defaults.budget().time().toSeconds())),
                Objects.requireNonNullElse(stored.budgetMegabytes(), defaults.budget().megabytes()) * KILOBYTE * KILOBYTE);
        return new ContainerFilesSettings(Objects.requireNonNullElse(stored.enabled(), defaults.enabled()), budget,
                Math.toIntExact(Objects.requireNonNullElse(stored.previewKilobytes(), defaults.previewKilobytes()) * KILOBYTE),
                Objects.requireNonNullElse(stored.maxEntries(), defaults.maxEntries()));
    }

    private JsonFile<StoredSettings> file() {
        return new JsonFile<>(dataDirectory.resolve(FILE_NAME), new TypeReference<>() {
        });
    }

    private record StoredSettings(Boolean enabled, Long budgetSeconds, Long budgetMegabytes, Integer previewKilobytes,
            Integer maxEntries) {
    }
}
