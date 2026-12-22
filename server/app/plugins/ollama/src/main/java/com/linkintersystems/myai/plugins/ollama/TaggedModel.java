package com.linkintersystems.myai.plugins.ollama;

import java.util.Objects;

public record TaggedModel(String name, long size) {

    public TaggedModel {
        Objects.requireNonNull(name, "name");
    }
}
