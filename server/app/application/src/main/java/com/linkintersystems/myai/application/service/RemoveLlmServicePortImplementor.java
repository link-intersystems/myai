package com.linkintersystems.myai.application.service;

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

    public RemoveLlmServicePortImplementor(LlmServiceRepositoryPort repository, SecretStorePort secrets,
            ContainerRuntimePort runtime, LlmServiceRunStatePort runState,
            ImageUpdateCheckRepositoryPort imageUpdateChecks, ExternalServiceActivationRepositoryPort activations,
            LlmProfileRepositoryPort profiles) {
        this.repository = Objects.requireNonNull(repository, "repository");
        this.secrets = Objects.requireNonNull(secrets, "secrets");
        this.runtime = Objects.requireNonNull(runtime, "runtime");
        this.runState = Objects.requireNonNull(runState, "runState");
        this.imageUpdateChecks = Objects.requireNonNull(imageUpdateChecks, "imageUpdateChecks");
        this.activations = Objects.requireNonNull(activations, "activations");
        this.profiles = Objects.requireNonNull(profiles, "profiles");
    }

    @Override
    public void remove(LlmServiceId id) {
        repository.find(id).orElseThrow(() -> new LlmServiceNotFoundException(id));
        new ServiceContainers(runtime).removeIfPresent(id);
        runState.markStopped(id);
        repository.delete(id);
        secrets.delete(id);
        imageUpdateChecks.delete(id);
        activations.save(activations.load().activated(id));
        profiles.save(profiles.load().withoutService(id));
    }
}
