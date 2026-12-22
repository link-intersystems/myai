package com.linkintersystems.myai.port.in.modelmanager;

import com.linkintersystems.myai.domain.service.LlmServiceId;

public interface ModelManagerSwitchPort {

    boolean supports(LlmServiceId service);

    boolean isOn(LlmServiceId service);

    void switchOn(LlmServiceId service);

    void switchOff(LlmServiceId service);
}
