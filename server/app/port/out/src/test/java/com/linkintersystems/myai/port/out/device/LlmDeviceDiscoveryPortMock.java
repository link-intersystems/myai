package com.linkintersystems.myai.port.out.device;

import com.linkintersystems.myai.domain.device.LlmDevice;
import java.util.ArrayList;
import java.util.List;

public class LlmDeviceDiscoveryPortMock implements LlmDeviceDiscoveryPort {

    private final List<LlmDevice> devices = new ArrayList<>();

    @Override
    public List<LlmDevice> discover() {
        return List.copyOf(devices);
    }

    public void put(LlmDevice device) {
        devices.add(device);
    }

    public void remove(LlmDevice device) {
        devices.remove(device);
    }
}
