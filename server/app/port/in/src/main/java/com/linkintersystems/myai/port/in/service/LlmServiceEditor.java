package com.linkintersystems.myai.port.in.service;

import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.domain.service.LlmServiceName;
import com.linkintersystems.myai.domain.service.LlmServiceUrlName;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public record LlmServiceEditor(LlmServiceId id, LlmServiceName name, String typeDisplayName, List<DeviceChoice> devices,
        String settingsHtml, LlmServiceStatus status, boolean imageVersions, Optional<String> imageField,
        boolean needsLlmDevices, List<WebInterfaceChoice> webInterfaces, Optional<LlmServiceUrlName> urlName) {

    public LlmServiceEditor {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(typeDisplayName, "typeDisplayName");
        devices = List.copyOf(Objects.requireNonNull(devices, "devices"));
        Objects.requireNonNull(settingsHtml, "settingsHtml");
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(imageField, "imageField");
        webInterfaces = List.copyOf(Objects.requireNonNull(webInterfaces, "webInterfaces"));
        Objects.requireNonNull(urlName, "urlName");
    }

    public String urlSegment() {
        return urlName.map(LlmServiceUrlName::value).orElse(id.value());
    }
}
