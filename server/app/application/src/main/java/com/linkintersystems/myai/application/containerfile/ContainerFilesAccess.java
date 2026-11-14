package com.linkintersystems.myai.application.containerfile;

import com.linkintersystems.myai.domain.containerfile.ContainerFilesSettings;
import com.linkintersystems.myai.domain.service.LlmService;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.port.in.containerfile.ContainerFilesDisabledException;
import com.linkintersystems.myai.port.in.service.LlmServiceNotFoundException;
import com.linkintersystems.myai.port.out.container.ContainerFilesSettingsRepositoryPort;
import com.linkintersystems.myai.port.out.container.ContainerRuntimePort;
import com.linkintersystems.myai.port.out.container.ManagedContainer;
import com.linkintersystems.myai.port.out.service.LlmServiceRepositoryPort;
import java.util.Objects;
import java.util.Optional;

final class ContainerFilesAccess {

    private final LlmServiceRepositoryPort repository;
    private final ContainerRuntimePort runtime;
    private final ContainerFilesSettingsRepositoryPort settings;

    ContainerFilesAccess(LlmServiceRepositoryPort repository, ContainerRuntimePort runtime,
            ContainerFilesSettingsRepositoryPort settings) {
        this.repository = Objects.requireNonNull(repository, "repository");
        this.runtime = Objects.requireNonNull(runtime, "runtime");
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    Granted grant(LlmServiceId id) {
        LlmService service = repository.find(Objects.requireNonNull(id, "id")).orElseThrow(() -> new LlmServiceNotFoundException(id));
        ContainerFilesSettings current = settings.load();
        if (!current.enabled()) {
            throw new ContainerFilesDisabledException();
        }
        Optional<ManagedContainer> container = runtime.containers().stream()
                .filter(candidate -> candidate.service().equals(service.id())).findFirst();
        return new Granted(service, container, current);
    }

    record Granted(LlmService service, Optional<ManagedContainer> container, ContainerFilesSettings settings) {

        Granted {
            Objects.requireNonNull(service, "service");
            Objects.requireNonNull(container, "container");
            Objects.requireNonNull(settings, "settings");
        }
    }
}
