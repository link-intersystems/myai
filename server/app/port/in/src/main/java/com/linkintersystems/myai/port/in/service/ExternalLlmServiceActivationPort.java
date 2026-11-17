package com.linkintersystems.myai.port.in.service;

import com.linkintersystems.myai.domain.service.LlmServiceId;

public interface ExternalLlmServiceActivationPort {

    void activate(LlmServiceId id);

    void deactivate(LlmServiceId id);
}
