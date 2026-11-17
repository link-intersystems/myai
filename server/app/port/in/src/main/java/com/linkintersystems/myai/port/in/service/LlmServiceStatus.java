package com.linkintersystems.myai.port.in.service;

import java.util.Objects;

public record LlmServiceStatus(LlmServiceState state, boolean restartRequired, boolean updateable) {

    public LlmServiceStatus {
        Objects.requireNonNull(state, "state");
    }

    public LlmServiceStatus(LlmServiceState state, boolean restartRequired) {
        this(state, restartRequired, false);
    }

    public boolean isRunning() {
        return state == LlmServiceState.RUNNING || state == LlmServiceState.STARTING;
    }

    public boolean isManaged() {
        return !isExternal();
    }

    public boolean isExternal() {
        return state == LlmServiceState.NOT_MANAGED || state == LlmServiceState.DEACTIVATED;
    }

    public boolean isDeactivated() {
        return state == LlmServiceState.DEACTIVATED;
    }
}
