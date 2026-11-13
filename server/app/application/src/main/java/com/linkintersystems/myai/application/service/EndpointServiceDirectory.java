package com.linkintersystems.myai.application.service;

import com.linkintersystems.myai.application.plugin.ServiceDirectory;
import com.linkintersystems.myai.domain.service.LlmService;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.plugin.api.LlmServiceConfig;
import com.linkintersystems.myai.plugin.api.RoutingTarget;
import com.linkintersystems.myai.plugin.api.ServiceConnection;
import com.linkintersystems.myai.plugin.api.ServiceUnavailableException;
import com.linkintersystems.myai.port.in.device.ListLlmDevicesPort;
import com.linkintersystems.myai.port.out.http.ServiceHttpPort;
import com.linkintersystems.myai.port.out.service.LlmServiceRepositoryPort;
import com.linkintersystems.myai.port.out.service.SecretStorePort;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class EndpointServiceDirectory implements ServiceDirectory {

    private final ServiceEndpoints endpoints;
    private final LlmServiceRepositoryPort repository;
    private final LlmServiceTypes types;
    private final ListLlmDevicesPort devices;
    private final SecretStorePort secrets;
    private final ServiceHttpPort http;

    public EndpointServiceDirectory(ServiceEndpoints endpoints, LlmServiceRepositoryPort repository, LlmServiceTypes types,
            ListLlmDevicesPort devices, SecretStorePort secrets, ServiceHttpPort http) {
        this.endpoints = Objects.requireNonNull(endpoints, "endpoints");
        this.repository = Objects.requireNonNull(repository, "repository");
        this.types = Objects.requireNonNull(types, "types");
        this.devices = Objects.requireNonNull(devices, "devices");
        this.secrets = Objects.requireNonNull(secrets, "secrets");
        this.http = Objects.requireNonNull(http, "http");
    }

    @Override
    public List<RoutingTarget> services() {
        return endpoints.services().stream()
                .map(service -> new RoutingTarget(service.id(), service.name(), service.type(), service.reachable()))
                .toList();
    }

    @Override
    public Optional<ServiceConnection> connectionTo(String service) {
        return endpoints.endpointOf(service) instanceof ServiceEndpoint.Reachable reachable
                ? Optional.of(new HttpServiceConnection(reachable.address(), reachable.headers(), http))
                : Optional.empty();
    }

    @Override
    public List<String> modelsOf(String service) {
        Optional<LlmService> stored = parsed(service).flatMap(repository::find);
        Optional<ProvidedLlmServiceType> type = stored.flatMap(found -> types.find(found.type()));
        Optional<ServiceConnection> connection = connectionTo(service);
        if (stored.isEmpty() || type.isEmpty() || connection.isEmpty()) {
            return List.of();
        }
        LlmServiceConfig config = new LlmServiceConfigs(secrets).forContainer(stored.get(), devices.devices());
        try {
            return type.get().type().availableModels(config, connection.get());
        } catch (ServiceUnavailableException | IllegalStateException e) {
            return List.of();
        }
    }

    private Optional<LlmServiceId> parsed(String service) {
        try {
            return Optional.of(new LlmServiceId(service));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
