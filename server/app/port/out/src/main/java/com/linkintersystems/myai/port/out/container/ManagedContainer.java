package com.linkintersystems.myai.port.out.container;

import com.linkintersystems.myai.domain.service.LlmServiceId;
import java.time.Duration;
import java.util.Objects;

public record ManagedContainer(String containerId, LlmServiceId service, String fingerprint, Duration stopTimeout,
        ContainerState state) {

    public ManagedContainer {
        Objects.requireNonNull(containerId, "containerId");
        Objects.requireNonNull(service, "service");
        Objects.requireNonNull(fingerprint, "fingerprint");
        Objects.requireNonNull(stopTimeout, "stopTimeout");
        Objects.requireNonNull(state, "state");
    }

    public boolean isRunning() {
        return state == ContainerState.RUNNING;
    }
}
