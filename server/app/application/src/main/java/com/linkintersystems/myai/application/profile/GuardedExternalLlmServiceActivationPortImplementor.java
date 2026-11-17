package com.linkintersystems.myai.application.profile;

import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.port.in.service.ExternalLlmServiceActivationPort;
import java.util.Objects;

public final class GuardedExternalLlmServiceActivationPortImplementor implements ExternalLlmServiceActivationPort {

    private final ExternalLlmServiceActivationPort activation;
    private final ActiveLlmProfileGuard guard;

    public GuardedExternalLlmServiceActivationPortImplementor(ExternalLlmServiceActivationPort activation,
            ActiveLlmProfileGuard guard) {
        this.activation = Objects.requireNonNull(activation, "activation");
        this.guard = Objects.requireNonNull(guard, "guard");
    }

    @Override
    public void activate(LlmServiceId id) {
        guard.manualChange(() -> activation.activate(id));
    }

    @Override
    public void deactivate(LlmServiceId id) {
        guard.manualChange(() -> activation.deactivate(id));
    }
}
