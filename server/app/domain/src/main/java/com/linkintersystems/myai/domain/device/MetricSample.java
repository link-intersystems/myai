package com.linkintersystems.myai.domain.device;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

public record MetricSample(Instant at, Optional<Integer> loadPercent, Optional<Double> temperature, Optional<Double> power) {

    public MetricSample {
        Objects.requireNonNull(at, "at");
        Objects.requireNonNull(loadPercent, "loadPercent");
        Objects.requireNonNull(temperature, "temperature");
        Objects.requireNonNull(power, "power");
    }
}
