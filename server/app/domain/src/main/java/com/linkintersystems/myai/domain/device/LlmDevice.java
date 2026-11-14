package com.linkintersystems.myai.domain.device;

import java.util.List;
import java.util.Objects;

public record LlmDevice(LlmDeviceId id, LlmDeviceKind kind, String name, List<String> deviceNodes, boolean nameIdentified) {

    public LlmDevice {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(name, "name");
        deviceNodes = List.copyOf(Objects.requireNonNull(deviceNodes, "deviceNodes"));
        if (id.isCpu() != (kind == LlmDeviceKind.CPU)) {
            throw new IllegalArgumentException("Device " + id + " cannot be of kind " + kind);
        }
    }

    public LlmDevice(LlmDeviceId id, LlmDeviceKind kind, String name, List<String> deviceNodes) {
        this(id, kind, name, deviceNodes, true);
    }
}
