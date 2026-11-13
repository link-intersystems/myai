package com.linkintersystems.myai.application.service;

import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.port.in.service.LlmServiceNotFoundException;
import com.linkintersystems.myai.port.in.service.RemoveLlmServicePort;
import com.linkintersystems.myai.port.out.service.LlmServiceRepositoryPort;
import com.linkintersystems.myai.port.out.service.SecretStorePort;
import java.util.Objects;

public final class RemoveLlmServicePortImplementor implements RemoveLlmServicePort {

    private final LlmServiceRepositoryPort repository;
    private final SecretStorePort secrets;

    public RemoveLlmServicePortImplementor(LlmServiceRepositoryPort repository, SecretStorePort secrets) {
        this.repository = Objects.requireNonNull(repository, "repository");
        this.secrets = Objects.requireNonNull(secrets, "secrets");
    }

    @Override
    public void remove(LlmServiceId id) {
        repository.find(id).orElseThrow(() -> new LlmServiceNotFoundException(id));
        repository.delete(id);
        secrets.delete(id);
    }
}
