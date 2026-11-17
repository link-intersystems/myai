package com.linkintersystems.myai.application.service;

import com.linkintersystems.myai.domain.device.LlmDevice;
import com.linkintersystems.myai.domain.service.LlmService;
import com.linkintersystems.myai.plugin.api.LlmServiceConfig;
import com.linkintersystems.myai.port.in.device.ListLlmDevicesPort;
import com.linkintersystems.myai.port.in.service.ListLlmServicesPort;
import com.linkintersystems.myai.port.in.service.LlmServiceSummary;
import com.linkintersystems.myai.port.in.service.WebInterfaceLink;
import com.linkintersystems.myai.port.out.container.ContainerRuntimePort;
import com.linkintersystems.myai.port.out.container.ManagedContainer;
import com.linkintersystems.myai.port.out.http.ServiceReadinessPort;
import com.linkintersystems.myai.port.out.service.ExternalServiceActivationRepositoryPort;
import com.linkintersystems.myai.port.out.service.LlmServiceRepositoryPort;
import com.linkintersystems.myai.port.out.service.SecretStorePort;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

public final class ListLlmServicesPortImplementor implements ListLlmServicesPort {

    private final LlmServiceRepositoryPort repository;
    private final LlmServiceTypes types;
    private final ListLlmDevicesPort devices;
    private final SecretStorePort secrets;
    private final ContainerRuntimePort runtime;
    private final RouterClients routerClients;
    private final ServiceReadinessPort readiness;
    private final ImageUpdates imageUpdates;
    private final ExternalServiceActivationRepositoryPort activations;
    private final ServiceEndpoints endpoints;

    public ListLlmServicesPortImplementor(LlmServiceRepositoryPort repository, LlmServiceTypes types,
            ListLlmDevicesPort devices, SecretStorePort secrets, ContainerRuntimePort runtime,
            RouterClients routerClients, ServiceReadinessPort readiness,
            ImageUpdates imageUpdates, ExternalServiceActivationRepositoryPort activations) {
        this.repository = Objects.requireNonNull(repository, "repository");
        this.types = Objects.requireNonNull(types, "types");
        this.devices = Objects.requireNonNull(devices, "devices");
        this.secrets = Objects.requireNonNull(secrets, "secrets");
        this.runtime = Objects.requireNonNull(runtime, "runtime");
        this.routerClients = Objects.requireNonNull(routerClients, "routerClients");
        this.readiness = Objects.requireNonNull(readiness, "readiness");
        this.imageUpdates = Objects.requireNonNull(imageUpdates, "imageUpdates");
        this.activations = Objects.requireNonNull(activations, "activations");
        this.endpoints = new ServiceEndpoints(repository, types, devices, secrets, runtime, activations);
    }

    @Override
    public List<LlmServiceSummary> services() {
        List<LlmDevice> found = devices.devices();
        List<ManagedContainer> containers = runtime.containers();
        return repository.findAll().stream()
                .map(service -> summary(service, found, containers))
                .sorted(Comparator.comparing(summary -> summary.name().value().toLowerCase()))
                .toList();
    }

    private LlmServiceSummary summary(LlmService service, List<LlmDevice> found, List<ManagedContainer> containers) {
        LlmServiceStatuses statuses = new LlmServiceStatuses(types, new LlmServiceConfigs(secrets), routerClients,
                readiness, imageUpdates, activations.load());
        return new LlmServiceSummary(service.id(), service.name(), service.type(),
                types.find(service.type()).map(type -> type.type().displayName()),
                service.devices(),
                service.devices().hasMissingDevices(found),
                statuses.statusOf(service, new ServiceContainers(runtime).of(service.id(), containers), found),
                webInterfaceLinks(service), service.urlSegment());
    }

    private List<WebInterfaceLink> webInterfaceLinks(LlmService service) {
        if (!(endpoints.endpointOf(service.id().value()) instanceof ServiceEndpoint.Reachable)) {
            return List.of();
        }
        LlmServiceConfig config = new LlmServiceConfigs(secrets).forPage(service, devices.devices());
        return types.find(service.type()).map(type -> new WebInterfaceDefinitions(type.type(), config).exportedBy(service))
                .orElse(List.of())
                .stream().map(definition -> new WebInterfaceLink(definition.name(), definition.title())).toList();
    }
}
