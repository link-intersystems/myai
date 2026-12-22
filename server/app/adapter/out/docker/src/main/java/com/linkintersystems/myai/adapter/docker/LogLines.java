package com.linkintersystems.myai.adapter.docker;

import com.github.dockerjava.api.async.ResultCallback;
import com.github.dockerjava.api.model.Frame;
import com.linkintersystems.myai.port.out.container.ContainerRuntimeException;
import java.io.IOException;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;

final class LogLines extends ResultCallback.Adapter<Frame> {

    private final Predicate<String> lines;
    private final FrameLines frameLines = new FrameLines();
    private boolean unwanted;

    LogLines(Predicate<String> lines) {
        this.lines = Objects.requireNonNull(lines, "lines");
    }

    @Override
    public synchronized void onNext(Frame frame) {
        pass(frameLines.read(frame));
    }

    @Override
    public synchronized void onComplete() {
        pass(frameLines.rest());
        super.onComplete();
    }

    private void pass(List<String> read) {
        if (!unwanted && !read.stream().allMatch(lines)) {
            unwanted = true;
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
