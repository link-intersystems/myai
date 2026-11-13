package com.linkintersystems.myai.port.in.service;

import com.linkintersystems.myai.domain.service.LlmServiceId;

public interface RemoveLlmServicePort {

    void remove(LlmServiceId id);
}
