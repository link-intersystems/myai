package com.linkintersystems.myai.adapter.file;

import com.fasterxml.jackson.core.type.TypeReference;
import com.linkintersystems.myai.domain.user.RememberMeSettings;
import com.linkintersystems.myai.port.out.user.RememberMeSettingsPort;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;
import java.util.Objects;

public final class JsonRememberMeSettingsPortImplementor implements RememberMeSettingsPort {

    private static final String FILE_NAME = "remember-me.json";
    private static final String ENABLED = "enabled";
    private static final String DURATION = "duration";
    private static final String RENEW_ON_USE = "renewOnUse";
    private static final RememberMeSettings DEFAULT = new RememberMeSettings(true, Duration.ofDays(30), true);

    private final Path dataDirectory;

    public JsonRememberMeSettingsPortImplementor(Path dataDirectory) {
        this.dataDirectory = Objects.requireNonNull(dataDirectory, "dataDirectory");
    }

    @Override
    public synchronized RememberMeSettings settings() {
        return file().read().map(stored -> new RememberMeSettings(
                Boolean.parseBoolean(stored.getOrDefault(ENABLED, String.valueOf(DEFAULT.enabled()))),
                Duration.parse(stored.getOrDefault(DURATION, DEFAULT.duration().toString())),
                Boolean.parseBoolean(stored.getOrDefault(RENEW_ON_USE, String.valueOf(DEFAULT.renewOnUse()))))).orElse(DEFAULT);
    }

    @Override
    public synchronized void save(RememberMeSettings settings) {
        file().write(Map.of(ENABLED, String.valueOf(settings.enabled()), DURATION, settings.duration().toString(),
                RENEW_ON_USE, String.valueOf(settings.renewOnUse())));
    }

    private JsonFile<Map<String, String>> file() {
        return new JsonFile<>(dataDirectory.resolve(FILE_NAME), new TypeReference<>() {
        });
    }
}
