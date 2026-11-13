package com.linkintersystems.myai.plugin.api;

import java.util.Objects;

public record ActionResult(boolean success, String message) {

    public ActionResult {
        Objects.requireNonNull(message, "message");
    }
}
