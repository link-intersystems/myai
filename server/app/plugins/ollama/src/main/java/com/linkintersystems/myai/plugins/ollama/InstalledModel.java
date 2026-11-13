package com.linkintersystems.myai.plugins.ollama;

import java.util.Objects;

public record InstalledModel(String name, long size) {

    public InstalledModel {
        Objects.requireNonNull(name, "name");
    }
}
