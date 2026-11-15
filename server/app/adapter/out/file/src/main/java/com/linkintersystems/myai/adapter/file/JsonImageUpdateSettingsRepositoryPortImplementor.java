package com.linkintersystems.myai.adapter.file;

import com.fasterxml.jackson.core.type.TypeReference;
import com.linkintersystems.myai.domain.image.ImageUpdateSettings;
import com.linkintersystems.myai.port.out.image.ImageUpdateSettingsRepositoryPort;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

public final class JsonImageUpdateSettingsRepositoryPortImplementor implements ImageUpdateSettingsRepositoryPort {

    private static final String FILE_NAME = "image-update-settings.json";

    private final Path dataDirectory;

    public JsonImageUpdateSettingsRepositoryPortImplementor(Path dataDirectory) {
        this.dataDirectory = Objects.requireNonNull(dataDirectory, "dataDirectory");
    }

    @Override
    public synchronized ImageUpdateSettings load() {
        return file().read().map(this::settingsOf).orElse(ImageUpdateSettings.DEFAULTS);
    }

    @Override
    public synchronized void save(ImageUpdateSettings settings) {
        file().write(new StoredSettings(settings.enabled(), settings.intervalHours(),
                settings.switchedOnAt().map(Instant::toString).orElse(null)));
    }

    private ImageUpdateSettings settingsOf(StoredSettings stored) {
        ImageUpdateSettings defaults = ImageUpdateSettings.DEFAULTS;
        return new ImageUpdateSettings(Objects.requireNonNullElse(stored.enabled(), defaults.enabled()),
                Duration.ofHours(Objects.requireNonNullElse(stored.intervalHours(), defaults.intervalHours())),
                Optional.ofNullable(stored.switchedOnAt()).map(Instant::parse));
    }

    private JsonFile<StoredSettings> file() {
        return new JsonFile<>(dataDirectory.resolve(FILE_NAME), new TypeReference<>() {
        });
    }

    private record StoredSettings(Boolean enabled, Long intervalHours, String switchedOnAt) {
    }
}
