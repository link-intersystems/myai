package com.linkintersystems.myai.application.service;

import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.domain.service.LlmServiceName;
import com.linkintersystems.myai.port.in.service.LlmServiceNameTakenException;
import com.linkintersystems.myai.port.out.service.LlmServiceRepositoryPort;
import java.util.Objects;
import java.util.Optional;

final class LlmServiceNames {

    private final LlmServiceRepositoryPort repository;

    LlmServiceNames(LlmServiceRepositoryPort repository) {
        this.repository = Objects.requireNonNull(repository, "repository");
    }

    void requireUnique(LlmServiceName name, Optional<LlmServiceId> renamed) {
        boolean taken = repository.findAll().stream()
                .filter(service -> renamed.filter(service.id()::equals).isEmpty())
                .anyMatch(service -> service.name().sameAs(name));
        if (taken) {
            throw new LlmServiceNameTakenException(name);
        }
    }
}
