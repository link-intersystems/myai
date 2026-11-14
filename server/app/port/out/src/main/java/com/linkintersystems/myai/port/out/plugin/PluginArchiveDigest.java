package com.linkintersystems.myai.port.out.plugin;

import java.util.Objects;

public record PluginArchiveDigest(String value) {

    public PluginArchiveDigest {
        Objects.requireNonNull(value, "value");
    }
}
