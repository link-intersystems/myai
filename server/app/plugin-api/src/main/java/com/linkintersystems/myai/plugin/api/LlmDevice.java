package com.linkintersystems.myai.plugin.api;

import java.util.List;
import java.util.Objects;

public record LlmDevice(String id, LlmDeviceKind kind, String name, List<String> deviceNodes, boolean missing) {

    public LlmDevice {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(name, "name");
        deviceNodes = List.copyOf(Objects.requireNonNull(deviceNodes, "deviceNodes"));
    }
}
