package com.linkintersystems.myai.application.service;

import com.linkintersystems.myai.domain.device.AssignedDevice;
import com.linkintersystems.myai.domain.device.DeviceAssignment;
import com.linkintersystems.myai.domain.device.GpuNumber;
import com.linkintersystems.myai.domain.device.LlmDevice;
import com.linkintersystems.myai.plugin.api.LlmDeviceKind;
import java.util.Collection;
import java.util.List;

final class PluginDevices {

    List<com.linkintersystems.myai.plugin.api.LlmDevice> assigned(DeviceAssignment assignment, Collection<LlmDevice> found) {
        return assignment.resolveAgainst(found).stream().map(this::toPlugin).toList();
    }

    private com.linkintersystems.myai.plugin.api.LlmDevice toPlugin(AssignedDevice assigned) {
        return assigned.device()
                .map(device -> new com.linkintersystems.myai.plugin.api.LlmDevice(device.id().value(),
                        LlmDeviceKind.valueOf(device.kind().name()), device.name(), device.deviceNodes(), false,
                        device.gpuNumber().map(GpuNumber::value)))
                .orElseGet(() -> new com.linkintersystems.myai.plugin.api.LlmDevice(assigned.id().value(),
                        assigned.id().isCpu() ? LlmDeviceKind.CPU : LlmDeviceKind.DISCRETE_GPU, assigned.id().value(),
                        List.of(), true));
    }
}
