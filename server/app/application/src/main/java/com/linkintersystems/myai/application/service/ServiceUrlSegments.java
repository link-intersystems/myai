package com.linkintersystems.myai.application.service;

import com.linkintersystems.myai.domain.service.LlmService;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.port.out.container.ContainerRuntimePort;
import com.linkintersystems.myai.port.out.container.ManagedContainer;
import com.linkintersystems.myai.port.out.service.LlmServiceRepositoryPort;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

final class ServiceUrlSegments {

    private final LlmServiceRepositoryPort repository;
    private final ContainerRuntimePort runtime;

    ServiceUrlSegments(LlmServiceRepositoryPort repository, ContainerRuntimePort runtime) {
        this.repository = Objects.requireNonNull(repository, "repository");
        this.runtime = Objects.requireNonNull(runtime, "runtime");
    }

    Optional<LlmService> serviceAt(String segment) {
        Objects.requireNonNull(segment, "segment");
        Optional<LlmService> byId = parsed(segment).flatMap(repository::find);
        return byId.isPresent() ? byId : activeOf(sharing(segment));
    }

    List<LlmService> activeServices() {
        List<LlmService> all = repository.findAll();
        return all.stream().map(LlmService::urlSegment).distinct()
                .flatMap(segment -> activeOf(all.stream().filter(service -> service.urlSegment().equals(segment)).toList()).stream())
                .toList();
    }

    private List<LlmService> sharing(String segment) {
        return repository.findAll().stream().filter(service -> service.urlName().isPresent())
                .filter(service -> service.urlSegment().equals(segment)).toList();
    }

    private Optional<LlmService> activeOf(List<LlmService> candidates) {
        List<ManagedContainer> containers = runtime.containers();
        ServiceContainers running = new ServiceContainers(runtime);
        return candidates.stream().min(Comparator.comparing(service -> !running.isRunning(service.id(), containers)));
    }

    private Optional<LlmServiceId> parsed(String segment) {
        try {
            return Optional.of(new LlmServiceId(segment));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
