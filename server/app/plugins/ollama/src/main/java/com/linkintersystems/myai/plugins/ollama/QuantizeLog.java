package com.linkintersystems.myai.plugins.ollama;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class QuantizeLog {

    private static final Pattern TENSOR = Pattern.compile("^\\[\\s*(\\d+)/\\s*(\\d+)]");
    private static final int KEPT_LINES = 5;

    private final JobStatus status;
    private final String quantization;
    private final Deque<String> lastLines = new ArrayDeque<>();
    private String digest = "";

    QuantizeLog(JobStatus status, String quantization) {
        this.status = Objects.requireNonNull(status, "status");
        this.quantization = Objects.requireNonNull(quantization, "quantization");
    }

    boolean read(String line) {
        keep(line);
        Matcher tensor = TENSOR.matcher(line);
        if (tensor.find()) {
            status.report(new JobProgress("quantizing to " + quantization, Long.parseLong(tensor.group(1)),
                    Long.parseLong(tensor.group(2)), false, ProgressUnit.TENSORS));
        } else if (line.equals(QuantizeTask.HASHING)) {
            status.report(new JobProgress("hashing the quantized model"));
        } else if (line.startsWith(QuantizeTask.QUANTIZED)) {
            digest = line.substring(QuantizeTask.QUANTIZED.length()).strip();
        }
        return !status.cancelled();
    }

    Optional<String> digest() {
        return Optional.of(digest).filter(value -> value.matches("sha256:[0-9a-f]{64}"));
    }

    String lastLines() {
        return String.join(" | ", lastLines);
    }

    private void keep(String line) {
        if (line.isBlank()) {
            return;
        }
        lastLines.addLast(line.strip());
        if (lastLines.size() > KEPT_LINES) {
            lastLines.removeFirst();
        }
    }
}
