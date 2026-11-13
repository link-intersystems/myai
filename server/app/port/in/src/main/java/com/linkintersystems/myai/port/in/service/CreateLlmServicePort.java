package com.linkintersystems.myai.port.in.service;

import com.linkintersystems.myai.domain.service.LlmServiceId;
import com.linkintersystems.myai.domain.service.LlmServiceName;
import com.linkintersystems.myai.domain.service.LlmServiceTypeId;

public interface CreateLlmServicePort {

    LlmServiceId create(LlmServiceTypeId type, LlmServiceName name);
}
