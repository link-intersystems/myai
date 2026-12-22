package com.linkintersystems.myai.port.in.modelmanager;

import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.domain.service.LlmServiceName;
import java.util.Objects;

public record ModelManagerSwitchView(LlmServiceId service, LlmServiceName name, boolean on) {

    public ModelManagerSwitchView {
        Objects.requireNonNull(service, "service");
        Objects.requireNonNull(name, "name");
    }
}
