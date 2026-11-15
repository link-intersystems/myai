package com.linkintersystems.myai.domain.service;

import com.linkintersystems.myai.domain.device.DeviceAssignment;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public record LlmService(LlmServiceId id, LlmServiceName name, LlmServiceTypeId type, Map<String, String> settings,
        DeviceAssignment devices, WebInterfaceSelection webInterfaces, Optional<LlmServiceUrlName> urlName) {

    public LlmService {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(type, "type");
        settings = Map.copyOf(Objects.requireNonNull(settings, "settings"));
        Objects.requireNonNull(devices, "devices");
        Objects.requireNonNull(webInterfaces, "webInterfaces");
        Objects.requireNonNull(urlName, "urlName");
    }

    public LlmService(LlmServiceId id, LlmServiceName name, LlmServiceTypeId type, Map<String, String> settings,
            DeviceAssignment devices, WebInterfaceSelection webInterfaces) {
        this(id, name, type, settings, devices, webInterfaces, Optional.empty());
    }

    public LlmService(LlmServiceId id, LlmServiceName name, LlmServiceTypeId type, Map<String, String> settings,
            DeviceAssignment devices) {
        this(id, name, type, settings, devices, WebInterfaceSelection.DEFAULTS);
    }

    public LlmService configured(LlmServiceName name, Map<String, String> settings, DeviceAssignment devices) {
        return new LlmService(id, name, type, settings, devices, webInterfaces, urlName);
    }

    public LlmService exporting(WebInterfaceSelection selection) {
        return new LlmService(id, name, type, settings, devices, selection, urlName);
    }

    public LlmService reachableAs(Optional<LlmServiceUrlName> urlName) {
        return new LlmService(id, name, type, settings, devices, webInterfaces, urlName);
    }

    public String urlSegment() {
        return urlName.map(LlmServiceUrlName::value).orElse(id.value());
    }

    public boolean sharesUrlNameWith(LlmService other) {
        return !id.equals(other.id) && urlName.isPresent() && urlName.equals(other.urlName);
    }
}
