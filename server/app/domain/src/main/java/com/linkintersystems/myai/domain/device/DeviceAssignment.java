package com.linkintersystems.myai.domain.device;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

public record DeviceAssignment(Set<LlmDeviceId> devices) {

    public DeviceAssignment {
        devices = Set.copyOf(Objects.requireNonNull(devices, "devices"));
    }

    public boolean includes(LlmDeviceId device) {
        return devices.contains(Objects.requireNonNull(device, "device"));
    }

    public List<AssignedDevice> resolveAgainst(Collection<LlmDevice> found) {
        Objects.requireNonNull(found, "found");
        return new TreeSet<>(devices).stream()
                .map(id -> new AssignedDevice(id, found.stream().filter(device -> device.id().equals(id)).findFirst()))
                .toList();
    }

    public Set<LlmDeviceId> sharedWith(DeviceAssignment other) {
        Objects.requireNonNull(other, "other");
        Set<LlmDeviceId> shared = new TreeSet<>(devices);
        shared.retainAll(other.devices);
        return shared;
    }

    public boolean hasMissingDevices(Collection<LlmDevice> found) {
        return resolveAgainst(found).stream().anyMatch(AssignedDevice::isMissing);
    }
}
