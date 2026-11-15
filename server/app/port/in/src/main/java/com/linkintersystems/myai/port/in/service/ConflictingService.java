package com.linkintersystems.myai.port.in.service;

import com.linkintersystems.myai.domain.device.LlmDevice;
import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.domain.service.LlmServiceName;
import java.util.List;
import java.util.Objects;

public record ConflictingService(LlmServiceId id, LlmServiceName name, List<LlmDevice> sharedDevices) {

    public ConflictingService {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(name, "name");
        sharedDevices = List.copyOf(Objects.requireNonNull(sharedDevices, "sharedDevices"));
    }
}
