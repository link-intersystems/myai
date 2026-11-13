package com.linkintersystems.myai.application.service;

import com.linkintersystems.myai.domain.service.LlmService;
import com.linkintersystems.myai.plugin.api.ExternalLlmServiceType;
import com.linkintersystems.myai.plugin.api.LlmServiceConfig;
import com.linkintersystems.myai.port.out.container.ContainerRuntimePort;
import com.linkintersystems.myai.port.out.container.ManagedContainer;
import java.net.URI;
import java.util.Objects;
import java.util.Optional;

final class ServiceAddresses {

    private final ContainerRuntimePort runtime;

    ServiceAddresses(ContainerRuntimePort runtime) {
        this.runtime = Objects.requireNonNull(runtime, "runtime");
    }

    Optional<URI> addressOf(LlmService service, ProvidedLlmServiceType type, LlmServiceConfig config) {
        if (type.type() instanceof ExternalLlmServiceType external) {
            return Optional.of(external.endpoint(config));
        }
        return new ServiceContainers(runtime).of(service.id()).filter(ManagedContainer::isRunning).map(ManagedContainer::address);
    }
}
