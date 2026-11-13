package com.linkintersystems.myai.application.service;

import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.port.in.service.FollowLlmServiceLogsPort;
import com.linkintersystems.myai.port.in.service.LlmServiceNotFoundException;
import com.linkintersystems.myai.port.out.container.ContainerRuntimePort;
import com.linkintersystems.myai.port.out.service.LlmServiceRepositoryPort;
import java.util.Objects;
import java.util.function.Predicate;

public final class FollowLlmServiceLogsPortImplementor implements FollowLlmServiceLogsPort {

    private final LlmServiceRepositoryPort repository;
    private final ContainerRuntimePort runtime;

    public FollowLlmServiceLogsPortImplementor(LlmServiceRepositoryPort repository, ContainerRuntimePort runtime) {
        this.repository = Objects.requireNonNull(repository, "repository");
        this.runtime = Objects.requireNonNull(runtime, "runtime");
    }

    @Override
    public void follow(LlmServiceId id, int tail, Predicate<String> lines) {
        Objects.requireNonNull(lines, "lines");
        repository.find(Objects.requireNonNull(id, "id")).orElseThrow(() -> new LlmServiceNotFoundException(id));
        new ServiceContainers(runtime).of(id).ifPresent(container -> runtime.followLogs(container, tail, lines));
    }
}
