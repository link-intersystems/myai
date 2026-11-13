package com.linkintersystems.myai.port.in.dashboard;

import com.linkintersystems.myai.domain.device.DeviceMetrics;
import com.linkintersystems.myai.domain.device.LlmDevice;
import com.linkintersystems.myai.domain.device.MetricSample;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public record DeviceCard(LlmDevice device, Optional<DeviceMetrics> metrics, List<MetricSample> history) {

    public DeviceCard {
        Objects.requireNonNull(device, "device");
        Objects.requireNonNull(metrics, "metrics");
        history = List.copyOf(Objects.requireNonNull(history, "history"));
    }
}
