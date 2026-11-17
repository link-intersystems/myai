package com.linkintersystems.myai.application.profile;

import com.linkintersystems.myai.port.in.router.ActivateRoutingStrategyPort;
import com.linkintersystems.myai.port.in.service.ExternalLlmServiceActivationPort;
import com.linkintersystems.myai.port.in.service.LlmServiceLifecyclePort;
import java.util.Objects;

public record SwitchOperations(LlmServiceLifecyclePort lifecycle, ExternalLlmServiceActivationPort externalActivation,
        ActivateRoutingStrategyPort routing) {

    public SwitchOperations {
        Objects.requireNonNull(lifecycle, "lifecycle");
        Objects.requireNonNull(externalActivation, "externalActivation");
        Objects.requireNonNull(routing, "routing");
    }
}
