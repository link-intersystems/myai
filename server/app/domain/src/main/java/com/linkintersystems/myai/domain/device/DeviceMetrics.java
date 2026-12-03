package com.linkintersystems.myai.domain.device;

import java.util.Objects;
import java.util.Optional;

public record DeviceMetrics(LlmDeviceId device, Optional<Integer> loadPercent, Optional<Long> memoryUsed,
        Optional<Long> memoryTotal, Optional<Double> temperature, Optional<Double> power, Optional<Double> powerCap,
        Optional<Integer> clockMegahertz, Optional<Integer> maxClockMegahertz, Optional<Throttling> throttling) {

    public DeviceMetrics {
        Objects.requireNonNull(device, "device");
        Objects.requireNonNull(loadPercent, "loadPercent");
        Objects.requireNonNull(memoryUsed, "memoryUsed");
        Objects.requireNonNull(memoryTotal, "memoryTotal");
        Objects.requireNonNull(temperature, "temperature");
        Objects.requireNonNull(power, "power");
        Objects.requireNonNull(powerCap, "powerCap");
        Objects.requireNonNull(clockMegahertz, "clockMegahertz");
        Objects.requireNonNull(maxClockMegahertz, "maxClockMegahertz");
        Objects.requireNonNull(throttling, "throttling");
    }

    public DeviceMetrics(LlmDeviceId device, Optional<Integer> loadPercent, Optional<Long> memoryUsed, Optional<Long> memoryTotal,
            Optional<Double> temperature, Optional<Double> power, Optional<Double> powerCap) {
        this(device, loadPercent, memoryUsed, memoryTotal, temperature, power, powerCap, Optional.empty(), Optional.empty(), Optional.empty());
    }

    public DeviceMetrics(LlmDeviceId device, Optional<Integer> loadPercent, Optional<Long> memoryUsed, Optional<Long> memoryTotal,
            Optional<Double> temperature, Optional<Double> power) {
        this(device, loadPercent, memoryUsed, memoryTotal, temperature, power, Optional.empty());
    }

    public Optional<Integer> memoryPercent() {
        return memoryUsed.flatMap(used -> memoryTotal.filter(total -> total > 0)
                .map(total -> (int) Math.round(100.0 * used / total)));
    }
}
