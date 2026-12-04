package com.linkintersystems.myai.application.service;

import com.linkintersystems.myai.application.plugin.ServiceTasks;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.plugin.api.ContainerSpec;
import com.linkintersystems.myai.plugin.api.TaskResult;
import com.linkintersystems.myai.port.out.container.ContainerRuntimePort;
import java.util.Objects;
import java.util.function.Predicate;

final class ContainerServiceTasks implements ServiceTasks {

    private final LlmServiceId service;
    private final ContainerRuntimePort runtime;
    private final PullCredentials pullCredentials;

    ContainerServiceTasks(LlmServiceId service, ContainerRuntimePort runtime, PullCredentials pullCredentials) {
        this.service = Objects.requireNonNull(service, "service");
        this.runtime = Objects.requireNonNull(runtime, "runtime");
        this.pullCredentials = Objects.requireNonNull(pullCredentials, "pullCredentials");
    }

    @Override
    public TaskResult run(ContainerSpec task, Predicate<String> logLines) {
        Objects.requireNonNull(task, "task");
        Objects.requireNonNull(logLines, "logLines");
        return runtime.runTask(service, task, pullCredentials.of(task.image()), logLines);
    }
}
