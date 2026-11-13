package com.linkintersystems.myai.port.in.dashboard;

import com.linkintersystems.myai.port.in.service.LlmServiceSummary;
import java.util.Objects;
import java.util.Optional;

public record ServiceCard(LlmServiceSummary service, Optional<String> panel) {

    public ServiceCard {
        Objects.requireNonNull(service, "service");
        Objects.requireNonNull(panel, "panel");
    }
}
