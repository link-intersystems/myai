package com.linkintersystems.myai.plugin.api;

import java.util.Objects;

public record Html(String value) {

    public Html {
        Objects.requireNonNull(value, "value");
    }
}
