package com.linkintersystems.myai.port.in.service;

import com.linkintersystems.myai.domain.device.LlmDeviceId;
import com.linkintersystems.myai.domain.service.LlmServiceName;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

public record LlmServiceChanges(LlmServiceName name, Set<LlmDeviceId> devices, Map<String, List<String>> form,
        Optional<String> pickedImage) {

    public LlmServiceChanges {
        Objects.requireNonNull(name, "name");
        devices = Set.copyOf(Objects.requireNonNull(devices, "devices"));
        form = Map.copyOf(Objects.requireNonNull(form, "form"));
        Objects.requireNonNull(pickedImage, "pickedImage");
    }

    public LlmServiceChanges(LlmServiceName name, Set<LlmDeviceId> devices, Map<String, List<String>> form) {
        this(name, devices, form, Optional.empty());
    }
}
