package com.linkintersystems.myai.port.in.service;

import java.util.Objects;

public record LlmServiceStatus(LlmServiceState state, boolean restartRequired) {

    public LlmServiceStatus {
        Objects.requireNonNull(state, "state");
    }

    public boolean isRunning() {
        return state == LlmServiceState.RUNNING || state == LlmServiceState.STARTING;
    }

    public boolean isManaged() {
        return state != LlmServiceState.NOT_MANAGED;
    }
}
