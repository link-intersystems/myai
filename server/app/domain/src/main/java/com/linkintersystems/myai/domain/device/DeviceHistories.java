package com.linkintersystems.myai.domain.device;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class DeviceHistories {

    private final Duration span;
    private final Map<LlmDeviceId, Deque<MetricSample>> samples = new HashMap<>();

    public DeviceHistories(Duration span) {
        this.span = Objects.requireNonNull(span, "span");
        if (span.isNegative() || span.isZero()) {
            throw new IllegalArgumentException("A history needs a positive span");
        }
    }

    public synchronized void record(Instant at, Collection<DeviceMetrics> metrics) {
        Objects.requireNonNull(at, "at");
        metrics.forEach(device -> samples.computeIfAbsent(device.device(), id -> new ArrayDeque<>())
                .addLast(new MetricSample(at, device.loadPercent(), device.memoryPercent(), device.temperature(), device.power(),
                        device.clockMegahertz())));
        samples.values().forEach(history -> dropOlderThan(history, at.minus(span)));
        samples.values().removeIf(Deque::isEmpty);
    }

    public synchronized List<MetricSample> of(LlmDeviceId device) {
        return List.copyOf(samples.getOrDefault(Objects.requireNonNull(device, "device"), new ArrayDeque<>()));
    }

    private void dropOlderThan(Deque<MetricSample> history, Instant oldest) {
        while (!history.isEmpty() && history.peekFirst().at().isBefore(oldest)) {
            history.removeFirst();
        }
    }
}
