package com.linkintersystems.myai.port.in.dashboard;

import com.linkintersystems.myai.port.in.device.DeviceCard;
import com.linkintersystems.myai.port.in.service.LlmServiceSummary;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public record ServiceCard(LlmServiceSummary service, Optional<String> summary, List<DeviceCard> devices) {

    public ServiceCard {
        Objects.requireNonNull(service, "service");
        Objects.requireNonNull(summary, "summary");
        devices = List.copyOf(Objects.requireNonNull(devices, "devices"));
    }
}
