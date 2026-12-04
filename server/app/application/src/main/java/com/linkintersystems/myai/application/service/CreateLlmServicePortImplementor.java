package com.linkintersystems.myai.application.service;

import com.linkintersystems.myai.domain.device.DeviceAssignment;
import com.linkintersystems.myai.domain.service.LlmService;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.domain.service.LlmServiceName;
import com.linkintersystems.myai.domain.service.LlmServiceTypeId;
import com.linkintersystems.myai.plugin.api.Settings;
import com.linkintersystems.myai.port.in.service.CreateLlmServicePort;
import com.linkintersystems.myai.port.out.service.LlmServiceRepositoryPort;
import com.linkintersystems.myai.port.out.service.SecretStorePort;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public final class CreateLlmServicePortImplementor implements CreateLlmServicePort {

    private final LlmServiceRepositoryPort repository;
    private final SecretStorePort secrets;
    private final LlmServiceTypes types;
    private final ServiceEvents events;

    public CreateLlmServicePortImplementor(LlmServiceRepositoryPort repository, SecretStorePort secrets,
            LlmServiceTypes types, ServiceEvents events) {
        this.repository = Objects.requireNonNull(repository, "repository");
        this.secrets = Objects.requireNonNull(secrets, "secrets");
        this.types = Objects.requireNonNull(types, "types");
        this.events = Objects.requireNonNull(events, "events");
    }

    @Override
    public LlmServiceId create(LlmServiceTypeId type, LlmServiceName name) {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(name, "name");
        Settings defaults = types.find(type)
                .orElseThrow(() -> new IllegalArgumentException("No plugin provides the service type " + type))
                .type().defaultSettings();
        new LlmServiceNames(repository).requireUnique(name, Optional.empty());
        LlmService service = new LlmService(new LlmServiceId(UUID.randomUUID().toString()), name, type,
                defaults.values(), new DeviceAssignment(Set.of()));
        repository.save(service);
        secrets.replace(service.id(), new ServiceSecrets().revealed(defaults.secrets()));
        events.created(service);
        return service.id();
    }
}
