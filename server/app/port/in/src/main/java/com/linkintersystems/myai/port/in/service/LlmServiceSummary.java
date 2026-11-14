package com.linkintersystems.myai.port.in.service;

import com.linkintersystems.myai.domain.device.DeviceAssignment;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.domain.service.LlmServiceName;
import com.linkintersystems.myai.domain.service.LlmServiceTypeId;
import java.util.Objects;
import java.util.Optional;

public record LlmServiceSummary(LlmServiceId id, LlmServiceName name, LlmServiceTypeId type,
        Optional<String> typeDisplayName, DeviceAssignment devices, boolean missingDevices, LlmServiceStatus status,
        boolean webInterface) {

    public LlmServiceSummary {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(typeDisplayName, "typeDisplayName");
        Objects.requireNonNull(devices, "devices");
        Objects.requireNonNull(status, "status");
    }

    public boolean isUnknownType() {
        return typeDisplayName.isEmpty();
    }
}
