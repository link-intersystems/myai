package com.linkintersystems.myai.adapter.docker;

import com.github.dockerjava.api.DockerClient;
import com.github.dockerjava.api.async.ResultCallback;
import com.github.dockerjava.api.model.Frame;
import com.github.dockerjava.api.model.StreamType;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

final class ContainerExec {

    private static final long MAX_OUTPUT_BYTES = 64L * 1024 * 1024;

    private final DockerClient docker;
    private final String containerId;

    ContainerExec(DockerClient docker, String containerId) {
        this.docker = Objects.requireNonNull(docker, "docker");
        this.containerId = Objects.requireNonNull(containerId, "containerId");
    }

    Optional<byte[]> output(List<String> command, Duration timeout) {
        Objects.requireNonNull(command, "command");
        Objects.requireNonNull(timeout, "timeout");
        try {
            String exec = docker.execCreateCmd(containerId).withCmd(command.toArray(String[]::new))
                    .withAttachStdout(true).withAttachStderr(false).exec().getId();
            Stdout stdout = docker.execStartCmd(exec).exec(new Stdout());
            boolean finished = stdout.awaitCompletion(timeout.toMillis(), TimeUnit.MILLISECONDS);
            stdout.close();
            Long exitCode = docker.inspectExecCmd(exec).exec().getExitCodeLong();
            return finished && !stdout.overflowed() && Long.valueOf(0).equals(exitCode) ? Optional.of(stdout.bytes()) : Optional.empty();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Optional.empty();
        } catch (RuntimeException | IOException e) {
            return Optional.empty();
        }
    }

    private static final class Stdout extends ResultCallback.Adapter<Frame> {

        private final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        private boolean overflowed;

        @Override
        public synchronized void onNext(Frame frame) {
            if (frame.getStreamType() != StreamType.STDOUT && frame.getStreamType() != StreamType.RAW) {
                return;
            }
            if (bytes.size() + frame.getPayload().length > MAX_OUTPUT_BYTES) {
                overflowed = true;
                return;
            }
            bytes.writeBytes(frame.getPayload());
        }

        synchronized boolean overflowed() {
            return overflowed;
        }

        synchronized byte[] bytes() {
            return bytes.toByteArray();
        }
    }
}
