package com.linkintersystems.myai.port.in.service;

import com.linkintersystems.myai.domain.device.LlmDeviceId;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.domain.service.LlmServiceName;
import java.util.Objects;
import java.util.Set;

public record ConflictingService(LlmServiceId id, LlmServiceName name, Set<LlmDeviceId> sharedDevices) {

    public ConflictingService {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(name, "name");
        sharedDevices = Set.copyOf(Objects.requireNonNull(sharedDevices, "sharedDevices"));
    }
}
