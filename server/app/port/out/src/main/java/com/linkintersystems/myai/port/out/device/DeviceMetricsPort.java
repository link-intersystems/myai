package com.linkintersystems.myai.port.out.device;

import com.linkintersystems.myai.domain.device.DeviceMetrics;
import java.util.List;

public interface DeviceMetricsPort {

    List<DeviceMetrics> read();
}
