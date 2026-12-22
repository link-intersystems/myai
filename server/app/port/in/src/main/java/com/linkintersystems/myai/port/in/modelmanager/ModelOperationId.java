package com.linkintersystems.myai.port.in.modelmanager;

import java.util.Objects;

public record ModelOperationId(String value) {

    public ModelOperationId {
        Objects.requireNonNull(value, "value");
        if (value.isBlank()) {
            throw new IllegalArgumentException("Blank model operation id");
        }
    }
}
