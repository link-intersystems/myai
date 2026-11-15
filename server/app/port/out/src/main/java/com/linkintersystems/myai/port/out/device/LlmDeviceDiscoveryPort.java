package com.linkintersystems.myai.port.out.device;

import com.linkintersystems.myai.domain.device.LlmDevice;
import java.util.List;

public interface LlmDeviceDiscoveryPort {

    List<LlmDevice> discover();
}
