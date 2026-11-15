package com.linkintersystems.myai.port.in.device;

import com.linkintersystems.myai.domain.device.DeviceMetrics;
import com.linkintersystems.myai.domain.device.LlmDevice;
import com.linkintersystems.myai.domain.device.MetricSample;
import com.linkintersystems.myai.port.in.service.LlmServiceSummary;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public record DeviceCard(LlmDevice device, Optional<DeviceMetrics> metrics, List<MetricSample> history,
        List<LlmServiceSummary> assignedServices) {

    public DeviceCard {
        Objects.requireNonNull(device, "device");
        Objects.requireNonNull(metrics, "metrics");
        history = List.copyOf(Objects.requireNonNull(history, "history"));
        assignedServices = List.copyOf(Objects.requireNonNull(assignedServices, "assignedServices"));
    }
}
