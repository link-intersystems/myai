package com.linkintersystems.myai.application.service;

import com.linkintersystems.myai.domain.service.LlmService;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.plugin.api.LlmServiceConfig;
import com.linkintersystems.myai.plugin.api.WebInterface;
import com.linkintersystems.myai.port.in.device.ListLlmDevicesPort;
import com.linkintersystems.myai.port.out.container.ContainerRuntimePort;
import com.linkintersystems.myai.port.out.service.LlmServiceRepositoryPort;
import com.linkintersystems.myai.port.out.service.SecretStorePort;
import java.net.URI;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class ServiceEndpoints {

    private final LlmServiceRepositoryPort repository;
    private final LlmServiceTypes types;
    private final ListLlmDevicesPort devices;
    private final SecretStorePort secrets;
    private final ContainerRuntimePort runtime;

    public ServiceEndpoints(LlmServiceRepositoryPort repository, LlmServiceTypes types, ListLlmDevicesPort devices,
            SecretStorePort secrets, ContainerRuntimePort runtime) {
        this.repository = Objects.requireNonNull(repository, "repository");
        this.types = Objects.requireNonNull(types, "types");
        this.devices = Objects.requireNonNull(devices, "devices");
        this.secrets = Objects.requireNonNull(secrets, "secrets");
        this.runtime = Objects.requireNonNull(runtime, "runtime");
    }

    public ServiceEndpoint endpointOf(String serviceId) {
        return endpoint(serviceId, (type, config) -> Optional.of(""));
    }

    public ServiceEndpoint webInterfaceOf(String serviceId) {
        return endpoint(serviceId, (type, config) -> type.type() instanceof WebInterface web
                ? web.webInterfacePath(config)
                : Optional.empty());
    }

    private ServiceEndpoint endpoint(String serviceId, PathOf pathOf) {
        Optional<LlmService> service = parsed(serviceId).flatMap(repository::find);
        if (service.isEmpty()) {
            return new ServiceEndpoint.Unreachable("There is no LLM service " + serviceId);
        }
        Optional<ProvidedLlmServiceType> type = types.find(service.get().type());
        if (type.isEmpty()) {
            return new ServiceEndpoint.Unreachable("No plugin provides the type of " + service.get().name());
        }
        LlmServiceConfig config = new LlmServiceConfigs(secrets).forContainer(service.get(), devices.devices());
        Optional<String> path = pathOf.of(type.get(), config);
        if (path.isEmpty()) {
            return new ServiceEndpoint.Unreachable(service.get().name() + " exports no web interface");
        }
        return new ServiceAddresses(runtime).addressOf(service.get(), type.get(), config)
                .<ServiceEndpoint>map(address -> new ServiceEndpoint.Reachable(service.get().name().value(),
                        withPath(address, path.get()),
                        new ServiceCredentials().headersFor(type.get().type(), config), type.get().type().apis()))
                .orElseGet(() -> new ServiceEndpoint.Unreachable(service.get().name() + " is not running"));
    }

    public List<ReachableService> services() {
        return repository.findAll().stream()
                .map(service -> new ReachableService(service.id().value(), service.name().value(), service.type().value(),
                        endpointOf(service.id().value()) instanceof ServiceEndpoint.Reachable))
                .toList();
    }

    private URI withPath(URI address, String path) {
        String base = address.toString();
        return path.isEmpty() ? address
                : URI.create((base.endsWith("/") ? base.substring(0, base.length() - 1) : base) + (path.startsWith("/") ? path : "/" + path));
    }

    private interface PathOf {

        Optional<String> of(ProvidedLlmServiceType type, LlmServiceConfig config);
    }

    private Optional<LlmServiceId> parsed(String serviceId) {
        try {
            return Optional.of(new LlmServiceId(serviceId));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    public record ReachableService(String id, String name, String type, boolean reachable) {
    }
}
