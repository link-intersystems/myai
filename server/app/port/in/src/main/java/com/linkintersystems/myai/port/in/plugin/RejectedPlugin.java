package com.linkintersystems.myai.port.in.plugin;

import java.util.Objects;

public record RejectedPlugin(String plugin, String reason) {

    public RejectedPlugin {
        Objects.requireNonNull(plugin, "plugin");
        Objects.requireNonNull(reason, "reason");
    }
}
