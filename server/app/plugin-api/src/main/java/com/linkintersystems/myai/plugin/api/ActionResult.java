package com.linkintersystems.myai.plugin.api;

import java.util.Map;
import java.util.Objects;

public record ActionResult(boolean success, String message, Map<String, String> changedSettings) {

    public ActionResult {
        Objects.requireNonNull(message, "message");
        changedSettings = Map.copyOf(Objects.requireNonNull(changedSettings, "changedSettings"));
    }

    public ActionResult(boolean success, String message) {
        this(success, message, Map.of());
    }
}
