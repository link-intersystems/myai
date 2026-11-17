package com.linkintersystems.myai.port.in.profile;

import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.domain.service.LlmServiceName;
import java.util.List;
import java.util.Objects;

public record LlmProfileServiceOption(LlmServiceId id, LlmServiceName name, boolean external, List<String> devices) {

    public LlmProfileServiceOption {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(name, "name");
        devices = List.copyOf(Objects.requireNonNull(devices, "devices"));
    }

    public String placement() {
        if (external) {
            return "external";
        }
        return devices.isEmpty() ? "no LLM device" : String.join(", ", devices);
    }
}
