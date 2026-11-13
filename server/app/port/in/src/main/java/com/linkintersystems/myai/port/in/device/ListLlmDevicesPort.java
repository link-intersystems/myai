package com.linkintersystems.myai.port.in.device;

import com.linkintersystems.myai.domain.device.LlmDevice;
import java.util.List;

public interface ListLlmDevicesPort {

    List<LlmDevice> devices();
}
