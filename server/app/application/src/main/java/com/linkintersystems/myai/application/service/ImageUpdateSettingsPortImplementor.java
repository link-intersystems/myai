package com.linkintersystems.myai.application.service;

import com.linkintersystems.myai.domain.image.ImageUpdateSettings;
import com.linkintersystems.myai.port.in.image.ImageUpdateSettingsPort;
import com.linkintersystems.myai.port.out.image.ImageUpdateSettingsRepositoryPort;
import java.time.Clock;
import java.time.Duration;
import java.util.Objects;

public final class ImageUpdateSettingsPortImplementor implements ImageUpdateSettingsPort {

    private final ImageUpdateSettingsRepositoryPort repository;
    private final Clock clock;

    public ImageUpdateSettingsPortImplementor(ImageUpdateSettingsRepositoryPort repository, Clock clock) {
        this.repository = Objects.requireNonNull(repository, "repository");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    @Override
    public ImageUpdateSettings settings() {
        return repository.load();
    }

    @Override
    public synchronized void change(boolean enabled, Duration interval) {
        repository.save(repository.load().changed(enabled, Objects.requireNonNull(interval, "interval"), clock.instant()));
    }
}
