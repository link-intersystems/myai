package com.linkintersystems.myai.port.in.service;

import com.linkintersystems.myai.domain.service.LlmServiceName;

public class LlmServiceNameTakenException extends RuntimeException {

    public LlmServiceNameTakenException(LlmServiceName name) {
        super("Another LLM service is already named " + name);
    }
}
