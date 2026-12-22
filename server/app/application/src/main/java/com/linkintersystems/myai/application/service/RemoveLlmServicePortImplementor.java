package com.linkintersystems.myai.application.service;

import com.linkintersystems.myai.domain.service.LlmService;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.port.in.service.LlmServiceNotFoundException;
import com.linkintersystems.myai.port.in.service.RemoveLlmServicePort;
import com.linkintersystems.myai.port.out.container.ContainerRuntimePort;
import com.linkintersystems.myai.port.out.image.ImageUpdateCheckRepositoryPort;
import com.linkintersystems.myai.port.out.profile.LlmProfileRepositoryPort;
import com.linkintersystems.myai.port.out.service.ExternalServiceActivationRepositoryPort;
import com.linkintersystems.myai.port.out.service.LlmServiceRepositoryPort;
import com.linkintersystems.myai.port.out.service.LlmServiceRunStatePort;
import com.linkintersystems.myai.port.out.service.SecretStorePort;
import java.util.Objects;

public final class RemoveLlmServicePortImplementor implements RemoveLlmServicePort {

    private final LlmServiceRepositoryPort repository;
    private final SecretStorePort secrets;
    private final ContainerRuntimePort runtime;
    private final LlmServiceRunStatePort runState;
    private final ImageUpdateCheckRepositoryPort imageUpdateChecks;
    private final ExternalServiceActivationRepositoryPort activations;
    private final LlmProfileRepositoryPort profiles;
    private final ServiceEvents events;
    private final ServiceStateChanges stateChanges;

    public RemoveLlmServicePortImplementor(LlmServiceRepositoryPort repository, SecretStorePort secrets,
            ContainerRuntimePort runtime, LlmServiceRunStatePort runState,
            ImageUpdateCheckRepositoryPort imageUpdateChecks, ExternalServiceActivationRepositoryPort activations,
            LlmProfileRepositoryPort profiles, ServiceEvents events) {
        this(repository, secrets, runtime, runState, imageUpdateChecks, activations, profiles, events,
                ServiceStateChanges.NONE);
    }

    public RemoveLlmServicePortImplementor(LlmServiceRepositoryPort repository, SecretStorePort secrets,
            ContainerRuntimePort runtime, LlmServiceRunStatePort runState,
            ImageUpdateCheckRepositoryPort imageUpdateChecks, ExternalServiceActivationRepositoryPort activations,
            LlmProfileRepositoryPort profiles, ServiceEvents events, ServiceStateChanges stateChanges) {
        this.repository = Objects.requireNonNull(repository, "repository");
        this.secrets = Objects.requireNonNull(secrets, "secrets");
        this.runtime = Objects.requireNonNull(runtime, "runtime");
        this.runState = Objects.requireNonNull(runState, "runState");
        this.imageUpdateChecks = Objects.requireNonNull(imageUpdateChecks, "imageUpdateChecks");
        this.activations = Objects.requireNonNull(activations, "activations");
        this.profiles = Objects.requireNonNull(profiles, "profiles");
        this.events = Objects.requireNonNull(events, "events");
        this.stateChanges = Objects.requireNonNull(stateChanges, "stateChanges");
    }

    @Override
    public void remove(LlmServiceId id) {
        LlmService removed = repository.find(id).orElseThrow(() -> new LlmServiceNotFoundException(id));
        stateChanges.removing(id);
        new ServiceContainers(runtime).removeIfPresent(id);
        runState.markStopped(id);
        repository.delete(id);
        events.removed(removed);
        secrets.delete(id);
        imageUpdateChecks.delete(id);
        activations.save(activations.load().activated(id));
        profiles.save(profiles.load().withoutService(id));
    }
}
