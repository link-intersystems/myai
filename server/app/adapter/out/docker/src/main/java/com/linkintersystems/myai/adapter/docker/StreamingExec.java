package com.linkintersystems.myai.adapter.docker;

import com.github.dockerjava.api.DockerClient;
import com.github.dockerjava.api.command.InspectExecResponse;
import com.linkintersystems.myai.plugin.api.TaskResult;
import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import java.util.stream.Stream;

final class StreamingExec {

    private static final List<String> REPORTING_PID = List.of("sh", "-c", "echo \"myai-exec-pid $$\"; exec \"$@\"", "sh");
    private static final Duration CANCEL_CHECK = Duration.ofMillis(500);
    private static final Duration EXIT_POLL = Duration.ofMillis(200);

    private final DockerClient docker;
    private final String containerId;

    StreamingExec(DockerClient docker, String containerId) {
        this.docker = Objects.requireNonNull(docker, "docker");
        this.containerId = Objects.requireNonNull(containerId, "containerId");
    }

    TaskResult run(List<String> command, Predicate<String> lines) throws InterruptedException {
        String exec = create(Stream.concat(REPORTING_PID.stream(), command.stream()).toList());
        boolean cancelled = !follow(exec, lines);
        return new TaskResult(exitCodeAfterExit(exec), cancelled);
    }

    private String create(List<String> command) {
        return docker.execCreateCmd(containerId).withCmd(command.toArray(String[]::new))
                .withAttachStdout(true).withAttachStderr(true).exec().getId();
    }

    private boolean follow(String exec, Predicate<String> lines) throws InterruptedException {
        try (ExecLines output = docker.execStartCmd(exec).exec(new ExecLines(lines))) {
            boolean terminated = false;
            while (!output.awaitCompletion(CANCEL_CHECK.toMillis(), TimeUnit.MILLISECONDS)) {
                if (!terminated && output.unwanted() && output.pid().isPresent()) {
                    terminate(output.pid().get());
                    terminated = true;
                }
            }
            return !output.unwanted();
        } catch (IOException e) {
            throw new IllegalStateException("Cannot close the output of exec " + exec, e);
        }
    }

    private void terminate(String pid) throws InterruptedException {
        String kill = docker.execCreateCmd(containerId).withCmd("kill", "-TERM", pid).exec().getId();
        docker.execStartCmd(kill).start().awaitCompletion();
    }

    private int exitCodeAfterExit(String exec) throws InterruptedException {
        InspectExecResponse state = docker.inspectExecCmd(exec).exec();
        while (Boolean.TRUE.equals(state.isRunning())) {
            Thread.sleep(EXIT_POLL);
            state = docker.inspectExecCmd(exec).exec();
        }
        return Math.toIntExact(Objects.requireNonNullElse(state.getExitCodeLong(), -1L));
    }
}
