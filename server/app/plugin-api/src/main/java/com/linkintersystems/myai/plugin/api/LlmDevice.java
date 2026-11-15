package com.linkintersystems.myai.plugin.api;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

public record LlmDevice(String id, LlmDeviceKind kind, String name, List<String> deviceNodes, boolean missing,
        Optional<Integer> gpuNumber) {

    public LlmDevice {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(name, "name");
        deviceNodes = List.copyOf(Objects.requireNonNull(deviceNodes, "deviceNodes"));
        Objects.requireNonNull(gpuNumber, "gpuNumber");
    }

    public LlmDevice(String id, LlmDeviceKind kind, String name, List<String> deviceNodes, boolean missing) {
        this(id, kind, name, deviceNodes, missing, Optional.empty());
    }

    public String label() {
        return gpuNumber.map(number -> "GPU " + number).orElse(kind == LlmDeviceKind.CPU ? "CPU" : id);
    }
}
