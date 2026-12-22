package com.linkintersystems.myai.plugin.api;

import java.util.Objects;

public record ModelReference(String service, String model) {

    public ModelReference {
        Objects.requireNonNull(service, "service");
        Objects.requireNonNull(model, "model");
    }
}
