package com.linkintersystems.myai.application.containerfile;

import com.linkintersystems.myai.domain.containerfile.ContainerFilesSettings;
import com.linkintersystems.myai.port.in.containerfile.ContainerFilesSettingsPort;
import com.linkintersystems.myai.port.out.container.ContainerFilesSettingsRepositoryPort;
import java.util.Objects;

public final class ContainerFilesSettingsPortImplementor implements ContainerFilesSettingsPort {

    private final ContainerFilesSettingsRepositoryPort repository;

    public ContainerFilesSettingsPortImplementor(ContainerFilesSettingsRepositoryPort repository) {
        this.repository = Objects.requireNonNull(repository, "repository");
    }

    @Override
    public ContainerFilesSettings settings() {
        return repository.load();
    }

    @Override
    public void change(ContainerFilesSettings settings) {
        repository.save(Objects.requireNonNull(settings, "settings"));
    }
}
