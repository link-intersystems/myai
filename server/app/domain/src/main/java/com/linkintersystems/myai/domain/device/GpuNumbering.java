package com.linkintersystems.myai.domain.device;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

public final class GpuNumbering {

    public List<LlmDevice> numbered(Collection<LlmDevice> found) {
        Objects.requireNonNull(found, "found");
        List<LlmDevice> numbered = new ArrayList<>();
        int nextNumber = 0;
        for (LlmDevice device : found.stream().sorted(Comparator.comparing(LlmDevice::id)).toList()) {
            if (device.kind() == LlmDeviceKind.CPU) {
                numbered.add(device);
            } else {
                numbered.add(device.withGpuNumber(new GpuNumber(nextNumber++)));
            }
        }
        return List.copyOf(numbered);
    }
}
