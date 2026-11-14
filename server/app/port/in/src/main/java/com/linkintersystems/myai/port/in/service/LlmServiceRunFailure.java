package com.linkintersystems.myai.port.in.service;

import com.linkintersystems.myai.domain.service.LlmServiceId;
import java.util.Objects;

public record LlmServiceRunFailure(LlmServiceId service, String reason) {

    public LlmServiceRunFailure {
        Objects.requireNonNull(service, "service");
        Objects.requireNonNull(reason, "reason");
    }
}
