package com.linkintersystems.myai.port.in.service;

import com.linkintersystems.myai.domain.service.LlmServiceId;

public interface LlmServiceLifecyclePort {

    StartOutcome start(LlmServiceId id, ConflictResolution resolution);

    void stop(LlmServiceId id);

    void restart(LlmServiceId id);
}
