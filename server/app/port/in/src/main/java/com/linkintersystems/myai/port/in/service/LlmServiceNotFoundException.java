package com.linkintersystems.myai.port.in.service;

import com.linkintersystems.myai.domain.service.LlmServiceId;

public class LlmServiceNotFoundException extends RuntimeException {

    public LlmServiceNotFoundException(LlmServiceId id) {
        super("No LLM service " + id);
    }
}
