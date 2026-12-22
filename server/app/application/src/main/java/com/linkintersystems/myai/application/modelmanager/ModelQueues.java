package com.linkintersystems.myai.application.modelmanager;

import com.linkintersystems.myai.application.service.ModelManagedServices;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import java.time.Clock;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;

public final class ModelQueues {

    private final ModelManagedServices services;
    private final Executor executor;
    private final Clock clock;
    private final Map<LlmServiceId, ModelQueue> queues = new ConcurrentHashMap<>();

    public ModelQueues(ModelManagedServices services, Executor executor, Clock clock) {
        this.services = Objects.requireNonNull(services, "services");
        this.executor = Objects.requireNonNull(executor, "executor");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    ModelQueue of(LlmServiceId service) {
        return queues.computeIfAbsent(Objects.requireNonNull(service, "service"),
                id -> new ModelQueue(id, services, executor, clock));
    }

    Optional<ModelQueue> existing(LlmServiceId service) {
        return Optional.ofNullable(queues.get(Objects.requireNonNull(service, "service")));
    }

    void remove(LlmServiceId service) {
        Optional.ofNullable(queues.remove(Objects.requireNonNull(service, "service"))).ifPresent(ModelQueue::close);
    }
}
