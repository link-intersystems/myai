package com.linkintersystems.myai.plugin.api;

import java.util.Objects;
import java.util.Optional;

public record InferenceRequest(RequestKind kind, String path, Optional<String> model, String routingText) {

    public InferenceRequest {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(path, "path");
        Objects.requireNonNull(model, "model");
        Objects.requireNonNull(routingText, "routingText");
    }
}
