package com.linkintersystems.myai.port.in.service;

import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.domain.service.LlmServiceTypeId;

public class LlmServiceNotEditableException extends RuntimeException {

    public LlmServiceNotEditableException(LlmServiceId id, LlmServiceTypeId type) {
        super("LLM service " + id + " cannot be edited: no plugin provides its type " + type);
    }
}
