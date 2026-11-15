package com.linkintersystems.myai.port.in.service;

import com.linkintersystems.myai.domain.device.LlmDeviceId;
import com.linkintersystems.myai.domain.device.LlmDeviceKind;
import java.util.Objects;

public record DeviceChoice(LlmDeviceId id, String label, String name, LlmDeviceKind kind, boolean assigned, boolean missing) {

    public DeviceChoice {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(label, "label");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(kind, "kind");
    }
}
