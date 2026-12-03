package com.linkintersystems.myai.domain.device;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

public record MetricSample(Instant at, Optional<Integer> loadPercent, Optional<Integer> memoryPercent, Optional<Double> temperature, Optional<Double> power,
        Optional<Integer> clockMegahertz) {

    public MetricSample {
        Objects.requireNonNull(at, "at");
        Objects.requireNonNull(loadPercent, "loadPercent");
        Objects.requireNonNull(memoryPercent, "memoryPercent");
        Objects.requireNonNull(temperature, "temperature");
        Objects.requireNonNull(power, "power");
        Objects.requireNonNull(clockMegahertz, "clockMegahertz");
    }
}
