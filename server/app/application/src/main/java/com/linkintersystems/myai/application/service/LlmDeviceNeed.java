package com.linkintersystems.myai.application.service;

import com.linkintersystems.myai.domain.device.DeviceAssignment;
import com.linkintersystems.myai.domain.service.LlmService;
import com.linkintersystems.myai.plugin.api.LlmServiceType;
import com.linkintersystems.myai.plugin.api.ManagedLlmServiceType;
import java.util.Objects;
import java.util.Set;

final class LlmDeviceNeed {

    private final LlmServiceType type;

    LlmDeviceNeed(LlmServiceType type) {
        this.type = Objects.requireNonNull(type, "type");
    }

    boolean needsLlmDevices() {
        return type instanceof ManagedLlmServiceType managed && managed.needsLlmDevices();
    }

    DeviceAssignment assignment(DeviceAssignment requested) {
        Objects.requireNonNull(requested, "requested");
        return needsLlmDevices() ? requested : new DeviceAssignment(Set.of());
    }

    LlmService effective(LlmService service) {
        Objects.requireNonNull(service, "service");
        return service.configured(service.name(), service.settings(), assignment(service.devices()));
    }
}
