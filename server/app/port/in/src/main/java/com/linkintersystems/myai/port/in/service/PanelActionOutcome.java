package com.linkintersystems.myai.port.in.service;

import java.util.Objects;

public record PanelActionOutcome(boolean success, String message) {

    public PanelActionOutcome {
        Objects.requireNonNull(message, "message");
    }
}
