package com.linkintersystems.myai.port.in.service;

import com.linkintersystems.myai.domain.device.DeviceAssignment;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.domain.service.LlmServiceName;
import com.linkintersystems.myai.domain.service.LlmServiceTypeId;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public record LlmServiceSummary(LlmServiceId id, LlmServiceName name, LlmServiceTypeId type,
        Optional<String> typeDisplayName, DeviceAssignment devices, boolean missingDevices, LlmServiceStatus status,
        List<WebInterfaceLink> webInterfaces, String urlSegment) {

    public LlmServiceSummary {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(typeDisplayName, "typeDisplayName");
        Objects.requireNonNull(devices, "devices");
        Objects.requireNonNull(status, "status");
        webInterfaces = List.copyOf(Objects.requireNonNull(webInterfaces, "webInterfaces"));
        Objects.requireNonNull(urlSegment, "urlSegment");
    }

    public boolean isUnknownType() {
        return typeDisplayName.isEmpty();
    }
}
