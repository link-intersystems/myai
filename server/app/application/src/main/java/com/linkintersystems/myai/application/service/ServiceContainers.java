package com.linkintersystems.myai.application.service;

import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.port.out.container.ContainerRuntimePort;
import com.linkintersystems.myai.port.out.container.ManagedContainer;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

final class ServiceContainers {

    private final ContainerRuntimePort runtime;

    ServiceContainers(ContainerRuntimePort runtime) {
        this.runtime = Objects.requireNonNull(runtime, "runtime");
    }

    Optional<ManagedContainer> of(LlmServiceId service, List<ManagedContainer> containers) {
        return containers.stream().filter(container -> container.service().equals(service)).findFirst();
    }

    boolean isRunning(LlmServiceId service, List<ManagedContainer> containers) {
        return of(service, containers).filter(ManagedContainer::isRunning).isPresent();
    }

    Optional<ManagedContainer> of(LlmServiceId service) {
        return of(service, runtime.containers());
    }

    void removeIfPresent(LlmServiceId service) {
        of(service).ifPresent(container -> {
            if (container.isRunning()) {
                runtime.stop(container);
            }
            runtime.remove(container);
        });
    }
}
