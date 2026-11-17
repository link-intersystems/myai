package com.linkintersystems.myai.application.service;

import com.linkintersystems.myai.domain.service.LlmService;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.plugin.api.ExternalLlmServiceType;
import com.linkintersystems.myai.port.in.service.ExternalLlmServiceActivationPort;
import com.linkintersystems.myai.port.in.service.LlmServiceNotExternalException;
import com.linkintersystems.myai.port.in.service.LlmServiceNotFoundException;
import com.linkintersystems.myai.port.out.service.ExternalServiceActivationRepositoryPort;
import com.linkintersystems.myai.port.out.service.LlmServiceRepositoryPort;
import java.util.Objects;

public final class ExternalLlmServiceActivationPortImplementor implements ExternalLlmServiceActivationPort {

    private final LlmServiceRepositoryPort repository;
    private final LlmServiceTypes types;
    private final ExternalServiceActivationRepositoryPort activations;

    public ExternalLlmServiceActivationPortImplementor(LlmServiceRepositoryPort repository, LlmServiceTypes types,
            ExternalServiceActivationRepositoryPort activations) {
        this.repository = Objects.requireNonNull(repository, "repository");
        this.types = Objects.requireNonNull(types, "types");
        this.activations = Objects.requireNonNull(activations, "activations");
    }

    @Override
    public synchronized void activate(LlmServiceId id) {
        LlmServiceId external = externalService(id);
        activations.save(activations.load().activated(external));
    }

    @Override
    public synchronized void deactivate(LlmServiceId id) {
        LlmServiceId external = externalService(id);
        activations.save(activations.load().deactivated(external));
    }

    private LlmServiceId externalService(LlmServiceId id) {
        Objects.requireNonNull(id, "id");
        LlmService service = repository.find(id).orElseThrow(() -> new LlmServiceNotFoundException(id));
        boolean external = types.find(service.type()).filter(type -> type.type() instanceof ExternalLlmServiceType).isPresent();
        if (!external) {
            throw new LlmServiceNotExternalException(service.name() + " is no external LLM service");
        }
        return service.id();
    }
}
