package com.linkintersystems.myai.application.service;

import com.linkintersystems.myai.domain.service.LlmService;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.plugin.api.ManagedLlmServiceType;
import com.linkintersystems.myai.plugin.api.ModelManagement;
import com.linkintersystems.myai.port.in.device.ListLlmDevicesPort;
import com.linkintersystems.myai.port.out.container.ContainerRuntimePort;
import com.linkintersystems.myai.port.out.http.ServiceHttpPort;
import com.linkintersystems.myai.port.out.registry.RegistryCredentialStorePort;
import com.linkintersystems.myai.port.out.service.LlmServiceRepositoryPort;
import com.linkintersystems.myai.port.out.service.SecretStorePort;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class ModelManagedServices {

    private final LlmServiceRepositoryPort repository;
    private final LlmServiceTypes types;
    private final ListLlmDevicesPort devices;
    private final SecretStorePort secrets;
    private final ContainerRuntimePort runtime;
    private final ServiceHttpPort http;
    private final RegistryCredentialStorePort registryCredentials;

    public ModelManagedServices(LlmServiceRepositoryPort repository, LlmServiceTypes types, ListLlmDevicesPort devices,
            SecretStorePort secrets, ContainerRuntimePort runtime, ServiceHttpPort http,
            RegistryCredentialStorePort registryCredentials) {
        this.repository = Objects.requireNonNull(repository, "repository");
        this.types = Objects.requireNonNull(types, "types");
        this.devices = Objects.requireNonNull(devices, "devices");
        this.secrets = Objects.requireNonNull(secrets, "secrets");
        this.runtime = Objects.requireNonNull(runtime, "runtime");
        this.http = Objects.requireNonNull(http, "http");
        this.registryCredentials = Objects.requireNonNull(registryCredentials, "registryCredentials");
    }

    public List<ModelManagedService> all() {
        return repository.findAll().stream().flatMap(service -> managed(service).stream()).toList();
    }

    public Optional<ModelManagedService> find(LlmServiceId id) {
        return repository.find(Objects.requireNonNull(id, "id")).flatMap(this::managed);
    }

    private Optional<ModelManagedService> managed(LlmService service) {
        return types.find(service.type())
                .filter(type -> type.type() instanceof ManagedLlmServiceType && type.type() instanceof ModelManagement)
                .map(type -> new ModelManagedService(service, type,
                        new LlmServiceConfigs(secrets).forContainer(service, devices.devices()), runtime, http,
                        new PullCredentials(registryCredentials)));
    }
}
