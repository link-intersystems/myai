package com.linkintersystems.myai.adapter.docker;

import com.github.dockerjava.api.DockerClient;
import com.github.dockerjava.api.command.CreateContainerCmd;
import com.github.dockerjava.api.command.InspectContainerResponse;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.plugin.api.ContainerSpec;
import com.linkintersystems.myai.plugin.api.TaskResult;
import java.io.IOException;
import java.time.Duration;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Predicate;

final class TaskContainer {

    static final String TASK = "com.linkintersystems.myai.task";
    private static final String NO_NETWORK = "none";
    private static final Duration EXIT_POLL = Duration.ofMillis(200);

    private final DockerClient docker;
    private final ContainerHostConfig hostConfig;

    TaskContainer(DockerClient docker, ContainerHostConfig hostConfig) {
        this.docker = Objects.requireNonNull(docker, "docker");
        this.hostConfig = Objects.requireNonNull(hostConfig, "hostConfig");
    }

    TaskResult run(LlmServiceId service, ContainerSpec task, Predicate<String> lines) throws InterruptedException {
        String id = createCommand(service, task).exec().getId();
        try {
            docker.startContainerCmd(id).exec();
            boolean cancelled = !followUntilExit(id, lines);
            if (cancelled) {
                docker.stopContainerCmd(id).withTimeout(Math.toIntExact(task.stopTimeout().toSeconds())).exec();
            }
            return new TaskResult(exitCodeAfterExit(id), cancelled);
        } finally {
            docker.removeContainerCmd(id).withForce(true).exec();
        }
    }

    private boolean followUntilExit(String id, Predicate<String> lines) throws InterruptedException {
        AtomicBoolean wanted = new AtomicBoolean(true);
        try (LogLines callback = new LogLines(line -> rememberIfUnwanted(lines.test(line), wanted))) {
            docker.logContainerCmd(id).withStdOut(true).withStdErr(true).withFollowStream(true)
                    .exec(callback).awaitCompletion();
        } catch (IOException e) {
            throw new IllegalStateException("Cannot close the log stream of task " + id, e);
        }
        return wanted.get();
    }

    private boolean rememberIfUnwanted(boolean wanted, AtomicBoolean allWanted) {
        if (!wanted) {
            allWanted.set(false);
        }
        return wanted;
    }

    private int exitCodeAfterExit(String id) throws InterruptedException {
        InspectContainerResponse.ContainerState state = docker.inspectContainerCmd(id).exec().getState();
        while (Boolean.TRUE.equals(state.getRunning())) {
            Thread.sleep(EXIT_POLL);
            state = docker.inspectContainerCmd(id).exec().getState();
        }
        return Math.toIntExact(Objects.requireNonNullElse(state.getExitCodeLong(), -1L));
    }

    private CreateContainerCmd createCommand(LlmServiceId service, ContainerSpec task) {
        CreateContainerCmd command = docker.createContainerCmd(task.image())
                .withName("myai-" + service.value() + "-task-" + UUID.randomUUID().toString().substring(0, 8))
                .withLabels(Map.of(TASK, service.value()))
                .withEnv(task.environment().entrySet().stream().map(variable -> variable.getKey() + "=" + variable.getValue()).toList())
                .withHostConfig(hostConfig.of(service, task, NO_NETWORK));
        if (!task.entrypoint().isEmpty()) {
            command.withEntrypoint(task.entrypoint());
        }
        if (!task.command().isEmpty()) {
            command.withCmd(task.command());
        }
        return command;
    }
}
