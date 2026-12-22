package com.linkintersystems.myai.adapter.docker;

import com.github.dockerjava.api.async.ResultCallback;
import com.github.dockerjava.api.model.Frame;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;

final class ExecLines extends ResultCallback.Adapter<Frame> {

    private static final String PID = "myai-exec-pid ";

    private final Predicate<String> lines;
    private final FrameLines frameLines = new FrameLines();
    private Optional<String> pid = Optional.empty();
    private boolean unwanted;

    ExecLines(Predicate<String> lines) {
        this.lines = Objects.requireNonNull(lines, "lines");
    }

    @Override
    public synchronized void onNext(Frame frame) {
        frameLines.read(frame).forEach(this::endLine);
    }

    @Override
    public synchronized void onComplete() {
        frameLines.rest().forEach(this::endLine);
        super.onComplete();
    }

    synchronized Optional<String> pid() {
        return pid;
    }

    synchronized boolean unwanted() {
        return unwanted;
    }

    private void endLine(String line) {
        if (line.isEmpty() || unwanted) {
            return;
        }
        if (pid.isEmpty() && line.startsWith(PID)) {
            pid = Optional.of(line.substring(PID.length()).trim());
        } else if (!lines.test(line)) {
            unwanted = true;
        }
    }
}
