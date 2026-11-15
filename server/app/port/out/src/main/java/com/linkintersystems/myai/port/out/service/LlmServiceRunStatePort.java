package com.linkintersystems.myai.port.out.service;

import com.linkintersystems.myai.domain.service.LlmServiceId;
import java.util.Set;

public interface LlmServiceRunStatePort {

    Set<LlmServiceId> running();

    void markRunning(LlmServiceId service);

    void markStopped(LlmServiceId service);
}
