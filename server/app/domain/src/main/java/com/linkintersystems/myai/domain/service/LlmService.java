package com.linkintersystems.myai.domain.service;

import com.linkintersystems.myai.domain.device.DeviceAssignment;
import java.util.Map;
import java.util.Objects;

public record LlmService(LlmServiceId id, LlmServiceName name, LlmServiceTypeId type, Map<String, String> settings,
        DeviceAssignment devices, WebInterfaceSelection webInterfaces) {

    public LlmService {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(type, "type");
        settings = Map.copyOf(Objects.requireNonNull(settings, "settings"));
        Objects.requireNonNull(devices, "devices");
        Objects.requireNonNull(webInterfaces, "webInterfaces");
    }

    public LlmService(LlmServiceId id, LlmServiceName name, LlmServiceTypeId type, Map<String, String> settings,
            DeviceAssignment devices) {
        this(id, name, type, settings, devices, WebInterfaceSelection.DEFAULTS);
    }

    public LlmService configured(LlmServiceName name, Map<String, String> settings, DeviceAssignment devices) {
        return new LlmService(id, name, type, settings, devices, webInterfaces);
    }

    public LlmService exporting(WebInterfaceSelection selection) {
        return new LlmService(id, name, type, settings, devices, selection);
    }
}
