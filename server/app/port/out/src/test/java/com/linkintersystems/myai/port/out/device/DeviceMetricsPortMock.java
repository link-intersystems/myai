package com.linkintersystems.myai.port.out.device;

import com.linkintersystems.myai.domain.device.DeviceMetrics;
import java.util.ArrayList;
import java.util.List;

public class DeviceMetricsPortMock implements DeviceMetricsPort {

    private final List<DeviceMetrics> metrics = new ArrayList<>();

    @Override
    public synchronized List<DeviceMetrics> read() {
        return List.copyOf(metrics);
    }

    public synchronized void put(DeviceMetrics device) {
        metrics.removeIf(existing -> existing.device().equals(device.device()));
        metrics.add(device);
    }
}
