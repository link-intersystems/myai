package com.linkintersystems.myai.plugin.api;

import java.util.List;
import java.util.Objects;

public record LlmServiceConfig(String id, String name, Settings settings, List<LlmDevice> devices) {

    public LlmServiceConfig {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(settings, "settings");
        devices = List.copyOf(Objects.requireNonNull(devices, "devices"));
    }
}
