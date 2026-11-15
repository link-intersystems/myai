package com.linkintersystems.myai.application.device;

import com.linkintersystems.myai.domain.device.GpuNumbering;
import com.linkintersystems.myai.domain.device.LlmDevice;
import com.linkintersystems.myai.port.in.device.ListLlmDevicesPort;
import com.linkintersystems.myai.port.out.device.LlmDeviceDiscoveryPort;
import java.util.List;
import java.util.Objects;

public final class ListLlmDevicesPortImplementor implements ListLlmDevicesPort {

    private final LlmDeviceDiscoveryPort discovery;

    public ListLlmDevicesPortImplementor(LlmDeviceDiscoveryPort discovery) {
        this.discovery = Objects.requireNonNull(discovery, "discovery");
    }

    @Override
    public List<LlmDevice> devices() {
        return new GpuNumbering().numbered(discovery.discover());
    }
}
