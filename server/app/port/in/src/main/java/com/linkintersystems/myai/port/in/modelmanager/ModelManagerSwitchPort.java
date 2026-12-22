package com.linkintersystems.myai.port.in.modelmanager;

import com.linkintersystems.myai.domain.service.LlmServiceId;
import java.util.List;

public interface ModelManagerSwitchPort {

    List<ModelManagerSwitchView> switches();

    boolean supports(LlmServiceId service);

    boolean isOn(LlmServiceId service);

    void switchOn(LlmServiceId service);

    void switchOff(LlmServiceId service);
}
