package com.linkintersystems.myai.port.out.service;

import com.linkintersystems.myai.domain.service.LlmServiceId;
import java.util.LinkedHashSet;
import java.util.Set;

public class LlmServiceRunStatePortMock implements LlmServiceRunStatePort {

    private final Set<LlmServiceId> running = new LinkedHashSet<>();

    @Override
    public synchronized Set<LlmServiceId> running() {
        return Set.copyOf(running);
    }

    @Override
    public synchronized void markRunning(LlmServiceId service) {
        running.add(service);
    }

    @Override
    public synchronized void markStopped(LlmServiceId service) {
        running.remove(service);
    }
}
