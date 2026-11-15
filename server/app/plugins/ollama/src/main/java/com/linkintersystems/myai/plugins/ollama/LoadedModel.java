package com.linkintersystems.myai.plugins.ollama;

import java.util.Objects;

public record LoadedModel(String name, long size, long sizeVram, long contextLength) {

    public LoadedModel {
        Objects.requireNonNull(name, "name");
    }

    public int gpuPercent() {
        return size == 0 ? 0 : (int) Math.round(100.0 * sizeVram / size);
    }
}
