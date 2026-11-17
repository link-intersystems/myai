package com.linkintersystems.myai.domain.device;

import java.util.Objects;
import java.util.Optional;

public record AssignedDevice(LlmDeviceId id, Optional<LlmDevice> device) {

    public AssignedDevice {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(device, "device");
    }

    public boolean isMissing() {
        return device.isEmpty();
    }

    public String label() {
        return device.map(LlmDevice::label).orElse(id.value());
    }
}
