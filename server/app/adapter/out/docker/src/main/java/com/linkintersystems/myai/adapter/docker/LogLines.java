package com.linkintersystems.myai.adapter.docker;

import com.github.dockerjava.api.async.ResultCallback;
import com.github.dockerjava.api.model.Frame;
import com.linkintersystems.myai.port.out.container.ContainerRuntimeException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.function.Predicate;

final class LogLines extends ResultCallback.Adapter<Frame> {

    private final Predicate<String> lines;

    LogLines(Predicate<String> lines) {
        this.lines = Objects.requireNonNull(lines, "lines");
    }

    @Override
    public void onNext(Frame frame) {
        String payload = new String(frame.getPayload(), StandardCharsets.UTF_8);
        if (!payload.lines().allMatch(lines)) {
            closeStream();
        }
    }

    private void closeStream() {
        try {
            close();
        } catch (IOException e) {
            throw new ContainerRuntimeException("Cannot close the log stream", e);
        }
    }
}
