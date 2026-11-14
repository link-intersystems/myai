package com.linkintersystems.myai.port.in.dashboard;

import com.linkintersystems.myai.port.in.service.LlmServiceSummary;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public record ServiceCard(LlmServiceSummary service, Optional<String> panel, List<DeviceCard> devices) {

    public ServiceCard {
        Objects.requireNonNull(service, "service");
        Objects.requireNonNull(panel, "panel");
        devices = List.copyOf(Objects.requireNonNull(devices, "devices"));
    }
}
