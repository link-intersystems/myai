package com.linkintersystems.myai.adapter.docker;

import com.github.dockerjava.api.async.ResultCallback;
import com.github.dockerjava.api.model.Frame;
import com.github.dockerjava.api.model.StreamType;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;

final class ExecLines extends ResultCallback.Adapter<Frame> {

    private static final String PID = "myai-exec-pid ";

    private final Predicate<String> lines;
    private final Map<StreamType, StringBuilder> partials = new EnumMap<>(StreamType.class);
    private Optional<String> pid = Optional.empty();
    private boolean unwanted;

    ExecLines(Predicate<String> lines) {
        this.lines = Objects.requireNonNull(lines, "lines");
    }

    @Override
    public synchronized void onNext(Frame frame) {
        StringBuilder partial = partials.computeIfAbsent(frame.getStreamType(), ignored -> new StringBuilder());
        for (char character : new String(frame.getPayload(), StandardCharsets.UTF_8).toCharArray()) {
            if (character == '\n' || character == '\r') {
                endLine(partial);
            } else {
                partial.append(character);
            }
        }
    }

    @Override
    public synchronized void onComplete() {
        partials.values().forEach(this::endLine);
        super.onComplete();
    }

    synchronized Optional<String> pid() {
        return pid;
    }

    synchronized boolean unwanted() {
        return unwanted;
    }

    private void endLine(StringBuilder partial) {
        String line = partial.toString();
        partial.setLength(0);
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
