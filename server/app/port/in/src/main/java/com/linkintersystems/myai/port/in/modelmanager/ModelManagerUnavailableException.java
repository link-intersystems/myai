package com.linkintersystems.myai.port.in.modelmanager;

import com.linkintersystems.myai.domain.service.LlmServiceId;

public class ModelManagerUnavailableException extends RuntimeException {

    public ModelManagerUnavailableException(LlmServiceId service) {
        super("The service " + service.value() + " has no model manager, or it is switched off");
    }
}
