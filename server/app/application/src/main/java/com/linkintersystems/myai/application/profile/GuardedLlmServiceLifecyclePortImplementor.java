package com.linkintersystems.myai.application.profile;

import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.port.in.service.ConflictResolution;
import com.linkintersystems.myai.port.in.service.LlmServiceLifecyclePort;
import com.linkintersystems.myai.port.in.service.StartOutcome;
import java.util.Objects;

public final class GuardedLlmServiceLifecyclePortImplementor implements LlmServiceLifecyclePort {

    private final LlmServiceLifecyclePort lifecycle;
    private final ActiveLlmProfileGuard guard;

    public GuardedLlmServiceLifecyclePortImplementor(LlmServiceLifecyclePort lifecycle, ActiveLlmProfileGuard guard) {
        this.lifecycle = Objects.requireNonNull(lifecycle, "lifecycle");
        this.guard = Objects.requireNonNull(guard, "guard");
    }

    @Override
    public StartOutcome start(LlmServiceId id, ConflictResolution resolution) {
        return guard.manualChange(() -> lifecycle.start(id, resolution), StartOutcome.Started.class::isInstance);
    }

    @Override
    public void stop(LlmServiceId id) {
        guard.manualChange(() -> lifecycle.stop(id));
    }

    @Override
    public void restart(LlmServiceId id) {
        guard.manualChange(() -> lifecycle.restart(id));
    }
}
