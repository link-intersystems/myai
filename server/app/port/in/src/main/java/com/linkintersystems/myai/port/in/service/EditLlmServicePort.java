package com.linkintersystems.myai.port.in.service;

import com.linkintersystems.myai.domain.service.LlmServiceId;

public interface EditLlmServicePort {

    LlmServiceEditor editor(LlmServiceId id);

    EditOutcome submit(LlmServiceId id, LlmServiceChanges changes);
}
