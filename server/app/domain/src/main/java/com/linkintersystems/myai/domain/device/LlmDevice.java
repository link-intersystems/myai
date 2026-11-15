package com.linkintersystems.myai.domain.device;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

public record LlmDevice(LlmDeviceId id, LlmDeviceKind kind, String name, List<String> deviceNodes, boolean nameIdentified,
        Optional<GpuNumber> gpuNumber) {

    public LlmDevice {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(name, "name");
        deviceNodes = List.copyOf(Objects.requireNonNull(deviceNodes, "deviceNodes"));
        Objects.requireNonNull(gpuNumber, "gpuNumber");
        if (id.isCpu() != (kind == LlmDeviceKind.CPU)) {
            throw new IllegalArgumentException("Device " + id + " cannot be of kind " + kind);
        }
        if (kind == LlmDeviceKind.CPU && gpuNumber.isPresent()) {
            throw new IllegalArgumentException("The CPU has no GPU number");
        }
    }

    public LlmDevice(LlmDeviceId id, LlmDeviceKind kind, String name, List<String> deviceNodes, boolean nameIdentified) {
        this(id, kind, name, deviceNodes, nameIdentified, Optional.empty());
    }

    public LlmDevice(LlmDeviceId id, LlmDeviceKind kind, String name, List<String> deviceNodes) {
        this(id, kind, name, deviceNodes, true);
    }

    public LlmDevice withGpuNumber(GpuNumber number) {
        return new LlmDevice(id, kind, name, deviceNodes, nameIdentified, Optional.of(Objects.requireNonNull(number, "number")));
    }

    public String label() {
        return gpuNumber.map(GpuNumber::label).orElse(kind == LlmDeviceKind.CPU ? "CPU" : "GPU");
    }
}
